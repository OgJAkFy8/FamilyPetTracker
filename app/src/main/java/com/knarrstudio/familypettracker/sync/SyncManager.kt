package com.knarrstudio.familypettracker.sync

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.knarrstudio.familypettracker.R
import com.knarrstudio.familypettracker.data.AppDatabase
import com.knarrstudio.familypettracker.data.Prefs
import com.knarrstudio.familypettracker.data.newId
import com.knarrstudio.familypettracker.reminders.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

/**
 * Shares one household between phones through Firebase.
 *
 * While a household is connected, every change is written to Firebase, which also keeps
 * an offline copy on the phone. Firebase then tells every phone (this one included) about
 * the change, and the phone copies it into its own database, which the screens read from.
 * When no household is connected, everything stays in this phone's database only.
 */
class SyncManager(private val context: Context, private val prefs: Prefs) {
    private val dao = AppDatabase.get(context).dao()
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val firestore by lazy { FirebaseFirestore.getInstance() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val applyLock = Mutex()
    private val listeners = mutableListOf<ListenerRegistration>()

    private val _user = MutableStateFlow<FirebaseUser?>(null)
    val user: StateFlow<FirebaseUser?> = _user.asStateFlow()
    val householdId: StateFlow<String?> = prefs.householdId

    private val _lastError = MutableStateFlow<String?>(null)
    /** A problem syncing, such as the database rules not being set up yet. */
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    val isSyncing: Boolean get() = householdId.value != null && _user.value != null

    fun start() {
        _user.value = auth.currentUser
        auth.addAuthStateListener { _user.value = it.currentUser }
        val hid = householdId.value
        if (hid != null && auth.currentUser != null) attach(hid)
    }

    // Signing in

    suspend fun signInWithGoogle(activity: Activity) {
        val option = GetSignInWithGoogleOption.Builder(activity.getString(R.string.default_web_client_id)).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = CredentialManager.create(activity).getCredential(activity, request).credential
        if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
            auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        } else {
            error("Google sign-in didn't return an account")
        }
    }

    fun signOut() {
        leaveHousehold()
        auth.signOut()
    }

    // The household

    private fun households() = firestore.collection("households")

    /** A household this account already belongs to, e.g. after reinstalling the app. */
    suspend fun findMyHousehold(): String? {
        val uid = auth.currentUser?.uid ?: return null
        return households().whereArrayContains("memberUids", uid).limit(1).get().await().documents.firstOrNull()?.id
    }

    suspend fun createHousehold(name: String): String {
        val uid = requireNotNull(auth.currentUser?.uid) { "Sign in first" }
        val hid = newId()
        val code = newInviteCode()
        households().document(hid).set(
            mapOf(
                "name" to name,
                "ownerUid" to uid,
                "memberUids" to listOf(uid),
                "inviteCode" to code,
                "createdAt" to System.currentTimeMillis(),
            )
        ).await()
        firestore.collection("invites").document(code).set(mapOf("householdId" to hid)).await()
        connect(hid)
        return hid
    }

    suspend fun joinHousehold(code: String) {
        val uid = requireNotNull(auth.currentUser?.uid) { "Sign in first" }
        val clean = code.trim().uppercase()
        val invite = firestore.collection("invites").document(clean).get().await()
        val hid = invite.getString("householdId") ?: error("That code wasn't found. Check it and try again.")
        // The security rules check the code again before letting this account in.
        households().document(hid).update(
            mapOf(
                "memberUids" to FieldValue.arrayUnion(uid),
                "memberNames.$uid" to (auth.currentUser?.displayName ?: "Phone").take(60),
                "joinCode" to clean,
            )
        ).await()
        connect(hid)
    }

    /** Uses an existing household (one this account is already in). */
    suspend fun reconnect(hid: String) = connect(hid)

    suspend fun householdInfo(hid: String): Pair<String, String>? {
        val doc = households().document(hid).get().await()
        return (doc.getString("name") ?: "Household") to (doc.getString("inviteCode") ?: return null)
    }

    /** Stops syncing on this phone. The data stays on the phone, and in the household for everyone else. */
    fun leaveHousehold() {
        detach()
        prefs.setHousehold(null)
    }

    private suspend fun connect(hid: String) {
        uploadLocalData(hid)
        prefs.setHousehold(hid)
        attach(hid)
    }

    /** Copies what's on this phone into the household, so nothing logged so far is lost. */
    private suspend fun uploadLocalData(hid: String) {
        val rows: List<Pair<String, Pair<String, Map<String, Any?>>>> =
            dao.allPets().map { Collections.PETS to (it.id to it.toMap()) } +
                dao.allMembers().map { Collections.MEMBERS to (it.id to it.toMap()) } +
                dao.allFoods().map { Collections.FOODS to (it.id to it.toMap()) } +
                dao.allMeals().map { Collections.MEALS to (it.id to it.toMap()) } +
                dao.allHealth().map { Collections.HEALTH to (it.id to it.toMap()) } +
                dao.allPresence().map { Collections.PRESENCE to (it.id to it.toMap()) } +
                dao.allReminders().map { Collections.REMINDERS to (it.id to it.toMap()) } +
                dao.allStations().map { Collections.STATIONS to (it.id to it.toMap()) } +
                dao.allStationFeedings().map { Collections.STATION_FEEDINGS to (it.id to it.toMap()) } +
                dao.allStationVisits().map { Collections.STATION_VISITS to (it.id to it.toMap()) } +
                dao.allMedDoses().map { Collections.MEDS to (it.id to it.toMap()) }
        // Firebase allows 500 writes per batch.
        rows.chunked(400).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { (collection, row) -> batch.set(col(hid, collection).document(row.first), row.second) }
            batch.commit().await()
        }
    }

    private fun col(hid: String, name: String): CollectionReference = households().document(hid).collection(name)

    private fun attach(hid: String) {
        detach()
        listen(hid, Collections.PETS, { it.toPet() }) { dao.replacePets(it) }
        listen(hid, Collections.MEMBERS, { it.toMember() }) { dao.replaceMembers(it) }
        listen(hid, Collections.FOODS, { it.toFood() }) { dao.replaceFoods(it) }
        listen(hid, Collections.MEALS, { it.toMeal() }) { dao.replaceMeals(it) }
        listen(hid, Collections.HEALTH, { it.toHealth() }) { dao.replaceHealth(it) }
        listen(hid, Collections.PRESENCE, { it.toPresence() }) { dao.replacePresence(it) }
        listen(hid, Collections.STATIONS, { it.toStation() }) { dao.replaceStations(it) }
        listen(hid, Collections.STATION_FEEDINGS, { it.toStationFeeding() }) { dao.replaceStationFeedings(it) }
        listen(hid, Collections.STATION_VISITS, { it.toStationVisit() }) { dao.replaceStationVisits(it) }
        listen(hid, Collections.MEDS, { it.toMedDose() }) { dao.replaceMedDoses(it) }
        listen(hid, Collections.REMINDERS, { it.toReminder() }) { rows ->
            val before = dao.allReminders().map { it.id }.toSet()
            dao.replaceReminders(rows)
            (before - rows.map { it.id }.toSet()).forEach { ReminderScheduler.cancel(context, it) }
            rows.forEach { ReminderScheduler.schedule(context, it) }
        }
    }

    private fun <T> listen(hid: String, collection: String, parse: (DocumentSnapshot) -> T?, apply: suspend (List<T>) -> Unit) {
        listeners += col(hid, collection).addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "Sync of $collection failed", error)
                _lastError.value = error.message
                return@addSnapshotListener
            }
            if (snapshot == null) return@addSnapshotListener
            _lastError.value = null
            val rows = snapshot.documents.mapNotNull(parse)
            scope.launch { applyLock.withLock { apply(rows) } }
        }
    }

    private fun detach() {
        listeners.forEach { it.remove() }
        listeners.clear()
    }

    // Writing

    /** Saves a reminder to the household, or to this phone when not sharing. */
    suspend fun saveReminder(r: com.knarrstudio.familypettracker.data.Reminder) {
        if (isSyncing) set(Collections.REMINDERS, r.id, r.toMap()) else dao.upsertReminder(r)
    }

    fun set(collection: String, id: String, data: Map<String, Any?>) {
        val hid = householdId.value ?: return
        col(hid, collection).document(id).set(data)
            .addOnFailureListener { Log.w(TAG, "Saving to $collection failed", it); _lastError.value = it.message }
    }

    fun delete(collection: String, id: String) {
        val hid = householdId.value ?: return
        col(hid, collection).document(id).delete()
            .addOnFailureListener { Log.w(TAG, "Deleting from $collection failed", it); _lastError.value = it.message }
    }

    private fun newInviteCode(): String {
        val letters = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // no 0/O or 1/I mix-ups
        return (1..8).map { letters.random() }.joinToString("")
    }

    private companion object {
        const val TAG = "SyncManager"
    }
}
