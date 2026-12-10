package com.knarrstudio.familypettracker.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knarrstudio.familypettracker.sync.SyncManager
import com.knarrstudio.familypettracker.ui.components.SectionLabel
import kotlinx.coroutines.launch

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun friendlyError(e: Throwable): String {
    val msg = e.message.orEmpty()
    return when {
        "PERMISSION_DENIED" in msg || "permission" in msg.lowercase() ->
            "Firebase refused the request. The database rules may not be set up yet."
        "UNAVAILABLE" in msg || "offline" in msg.lowercase() ->
            "Couldn't reach Firebase. Check the internet connection and try again."
        e is androidx.credentials.exceptions.GetCredentialCancellationException -> "Sign-in was cancelled."
        msg.isBlank() -> "Something went wrong (${e::class.simpleName})."
        else -> msg
    }
}

/** Sign in, then create or join a household so several phones share the same pets and logs. */
@Composable
fun HouseholdCard(sync: SyncManager) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val user by sync.user.collectAsStateWithLifecycle()
    val householdId by sync.householdId.collectAsStateWithLifecycle()
    val syncError by sync.lastError.collectAsStateWithLifecycle()

    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var householdName by rememberSaveable { mutableStateOf("Our pets") }
    var joinCode by rememberSaveable { mutableStateOf("") }
    var existing by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<Pair<String, String>?>(null) }

    fun run(block: suspend () -> Unit) {
        busy = true
        error = null
        scope.launch {
            try {
                block()
            } catch (e: Exception) {
                error = friendlyError(e)
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(user?.uid, householdId) {
        info = null
        existing = null
        try {
            val hid = householdId
            if (user != null && hid != null) info = sync.householdInfo(hid)
            if (user != null && hid == null) existing = sync.findMyHousehold()
        } catch (e: Exception) {
            error = friendlyError(e)
        }
    }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("Share with other phones")
            val u = user
            val hid = householdId
            when {
                u == null -> {
                    Text("Sign in so everyone in the family sees the same pets, meals, and reminders on their own phone.")
                    Button(enabled = !busy, onClick = {
                        val activity = context.findActivity() ?: return@Button
                        run { sync.signInWithGoogle(activity) }
                    }) { Text("Sign in with Google") }
                }

                hid == null -> {
                    Text("Signed in as ${u.email ?: u.displayName ?: "you"}", style = MaterialTheme.typography.bodySmall)
                    existing?.let { found ->
                        Button(enabled = !busy, onClick = { run { sync.reconnect(found) } }, modifier = Modifier.fillMaxWidth()) {
                            Text("Reconnect to your household")
                        }
                        HorizontalDivider()
                    }
                    Text("Start a household on this phone. What you've logged so far is copied into it.")
                    OutlinedTextField(
                        value = householdName,
                        onValueChange = { householdName = it },
                        label = { Text("Household name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(enabled = !busy && householdName.isNotBlank(), onClick = { run { sync.createHousehold(householdName.trim()) } }) {
                        Text("Create household")
                    }
                    HorizontalDivider()
                    Text("Or join one that's already set up on another phone:")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = joinCode,
                            onValueChange = { joinCode = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(8) },
                            label = { Text("Invite code") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(enabled = !busy && joinCode.length == 8, onClick = { run { sync.joinHousehold(joinCode) } }) { Text("Join") }
                    }
                    TextButton(onClick = { sync.signOut() }) { Text("Sign out") }
                }

                else -> {
                    val (name, code) = info ?: ("Household" to "")
                    Text("✅ Sharing \"$name\" with your family", fontWeight = FontWeight.SemiBold)
                    if (code.isNotBlank()) {
                        Text("Invite code for another phone:")
                        Text(code, style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Monospace)
                        Text(
                            "On the other phone: install the app, open Settings, sign in with Google, and enter this code.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedButton(onClick = {
                            val text = "Join our pet tracker household: open Family Pet Tracker, go to Settings, sign in, and enter code $code"
                            context.startActivity(
                                Intent.createChooser(
                                    Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
                                    "Share invite code",
                                )
                            )
                        }) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Send code")
                        }
                    }
                    Text("Photos stay on the phone that took them for now.", style = MaterialTheme.typography.bodySmall)
                    syncError?.let { Text("Sync problem: $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    TextButton(onClick = { sync.leaveHousehold() }) { Text("Stop sharing on this phone") }
                }
            }
            if (busy) CircularProgressIndicator()
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}
