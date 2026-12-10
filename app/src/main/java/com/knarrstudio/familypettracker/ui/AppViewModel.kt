package com.knarrstudio.familypettracker.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.knarrstudio.familypettracker.PetTrackerApp
import com.knarrstudio.familypettracker.data.AppDatabase
import com.knarrstudio.familypettracker.data.Food
import com.knarrstudio.familypettracker.data.HealthEvent
import com.knarrstudio.familypettracker.data.Meal
import com.knarrstudio.familypettracker.data.MedDose
import com.knarrstudio.familypettracker.data.Member
import com.knarrstudio.familypettracker.data.Pet
import com.knarrstudio.familypettracker.data.PresenceEvent
import com.knarrstudio.familypettracker.data.FoodType
import com.knarrstudio.familypettracker.data.newId
import com.knarrstudio.familypettracker.data.Reminder
import com.knarrstudio.familypettracker.data.Station
import com.knarrstudio.familypettracker.data.StationFeeding
import com.knarrstudio.familypettracker.data.StationVisit
import com.knarrstudio.familypettracker.reminders.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.knarrstudio.familypettracker.sync.Collections
import com.knarrstudio.familypettracker.sync.toMap
import java.io.File

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val context get() = getApplication<Application>()
    val dao = AppDatabase.get(app).dao()
    private val prefs = (app as PetTrackerApp).prefs
    val sync = (app as PetTrackerApp).sync

    // Each change goes to the shared household when there is one, or straight to this phone otherwise.
    private suspend fun put(pet: Pet) = if (sync.isSyncing) sync.set(Collections.PETS, pet.id, pet.toMap()) else dao.upsertPet(pet)
    private suspend fun put(m: Member) = if (sync.isSyncing) sync.set(Collections.MEMBERS, m.id, m.toMap()) else dao.upsertMember(m)
    private suspend fun put(f: Food) = if (sync.isSyncing) sync.set(Collections.FOODS, f.id, f.toMap()) else dao.upsertFood(f)
    private suspend fun put(m: Meal) = if (sync.isSyncing) sync.set(Collections.MEALS, m.id, m.toMap()) else dao.upsertMeal(m)
    private suspend fun put(h: HealthEvent) = if (sync.isSyncing) sync.set(Collections.HEALTH, h.id, h.toMap()) else dao.upsertHealth(h)
    private suspend fun put(p: PresenceEvent) = if (sync.isSyncing) sync.set(Collections.PRESENCE, p.id, p.toMap()) else dao.upsertPresence(p)
    private suspend fun put(s: Station) = if (sync.isSyncing) sync.set(Collections.STATIONS, s.id, s.toMap()) else dao.upsertStation(s)
    private suspend fun put(f: StationFeeding) = if (sync.isSyncing) sync.set(Collections.STATION_FEEDINGS, f.id, f.toMap()) else dao.upsertStationFeeding(f)
    private suspend fun put(v: StationVisit) = if (sync.isSyncing) sync.set(Collections.STATION_VISITS, v.id, v.toMap()) else dao.upsertStationVisit(v)
    private suspend fun put(d: MedDose) = if (sync.isSyncing) sync.set(Collections.MEDS, d.id, d.toMap()) else dao.upsertMedDose(d)
    private suspend fun put(r: Reminder) = if (sync.isSyncing) sync.set(Collections.REMINDERS, r.id, r.toMap()) else dao.upsertReminder(r)

    private fun <T> Flow<List<T>>.state(): StateFlow<List<T>> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val pets = dao.observePets().state()
    val members = dao.observeMembers().state()
    val foods = dao.observeFoods().state()
    val reminders = dao.observeReminders().state()
    val lastMeals = dao.observeLastMeals().state()
    val lastPresence = dao.observeLastPresence().state()
    val stations = dao.observeStations().state()
    val medNames = dao.observeMedNames().state()
    val lastStationFills = dao.observeLastStationFills().state()
    val currentMemberId: StateFlow<String?> = prefs.currentMemberId

    fun setCurrentMember(id: String?) = prefs.setCurrentMember(id)

    val fedWindowHours: StateFlow<Int> = prefs.fedWindowHours
    fun setFedWindowHours(hours: Int) = prefs.setFedWindowHours(hours)

    // Pets
    fun savePet(pet: Pet) = viewModelScope.launch { put(pet) }

    fun deletePet(pet: Pet) = viewModelScope.launch {
        val reminders = dao.remindersForPet(pet.id)
        reminders.forEach { ReminderScheduler.cancel(context, it.id) }
        if (sync.isSyncing) {
            dao.mealIdsForPet(pet.id).forEach { sync.delete(Collections.MEALS, it) }
            dao.healthIdsForPet(pet.id).forEach { sync.delete(Collections.HEALTH, it) }
            dao.presenceIdsForPet(pet.id).forEach { sync.delete(Collections.PRESENCE, it) }
            dao.stationVisitIdsForPet(pet.id).forEach { sync.delete(Collections.STATION_VISITS, it) }
            dao.medIdsForPet(pet.id).forEach { sync.delete(Collections.MEDS, it) }
            reminders.forEach { sync.delete(Collections.REMINDERS, it.id) }
            sync.delete(Collections.PETS, pet.id)
        } else {
            dao.deletePetCascade(pet)
        }
    }

    // Family
    fun addMember(name: String) = viewModelScope.launch {
        val member = Member(name = name)
        put(member)
        if (currentMemberId.value == null) prefs.setCurrentMember(member.id)
    }

    fun deleteMember(member: Member) = viewModelScope.launch {
        if (sync.isSyncing) sync.delete(Collections.MEMBERS, member.id) else dao.deleteMember(member)
        if (currentMemberId.value == member.id) prefs.setCurrentMember(null)
    }

    // Food and meals
    suspend fun findFoodByBarcode(code: String): Food? = dao.foodByBarcode(code)

    /** One food served in a feeding. */
    data class Serving(
        val type: FoodType,
        val selectedFoodId: String?,
        val foodName: String,
        val brand: String,
        val barcode: String?,
        val quarters: Int,
        val liked: Boolean,
        val photoPath: String?,
    )

    /**
     * Saves how much of the last meal was eaten ([lastMealResults]: meal id to quarters and liked)
     * and the servings put down now, all at [timestamp].
     */
    fun logFeeding(
        petId: String,
        lastMealResults: Map<String, Pair<Int, Boolean>>,
        servings: List<Serving>,
        memberId: String?,
        notes: String,
        timestamp: Long,
        meds: List<MedDose> = emptyList(),
    ) = viewModelScope.launch {
        lastMealResults.forEach { (id, r) ->
            if (sync.isSyncing) {
                dao.mealById(id)?.let { put(it.copy(quartersEaten = r.first, liked = r.second)) }
            } else {
                dao.updateMealResult(id, r.first, r.second)
            }
        }
        val feedingId = newId()
        meds.forEach { put(it.copy(petId = petId, feedingId = feedingId, memberId = memberId, timestamp = timestamp)) }
        servings.forEach { s ->
            val foodId = resolveFood(s.selectedFoodId, s.foodName, s.brand, s.barcode)
            put(
                Meal(
                    petId = petId,
                    foodId = foodId,
                    quartersEaten = s.quarters,
                    liked = s.liked,
                    photoPath = s.photoPath,
                    memberId = memberId,
                    notes = notes,
                    timestamp = timestamp,
                    foodType = s.type.name,
                    feedingId = feedingId,
                )
            )
        }
    }

    private suspend fun resolveFood(selectedFoodId: String?, name: String, brand: String, barcode: String?): String {
        if (selectedFoodId != null) {
            val existing = dao.foodById(selectedFoodId)
            if (existing != null && existing.barcode == null && barcode != null) {
                put(existing.copy(barcode = barcode))
            }
            return selectedFoodId
        }
        val match = barcode?.let { dao.foodByBarcode(it) } ?: dao.foodByName(name, brand)
        return match?.id ?: Food(name = name, brand = brand, barcode = barcode).also { put(it) }.id
    }

    fun deleteMeal(meal: Meal) = viewModelScope.launch {
        if (sync.isSyncing) sync.delete(Collections.MEALS, meal.id) else dao.deleteMeal(meal)
        meal.photoPath?.let { File(it).delete() }
    }

    // Health
    fun logHealth(event: HealthEvent) = viewModelScope.launch { put(event) }

    fun deleteHealth(event: HealthEvent) = viewModelScope.launch {
        if (sync.isSyncing) sync.delete(Collections.HEALTH, event.id) else dao.deleteHealth(event)
        event.photoPath?.let { File(it).delete() }
    }

    fun logHealthEvents(events: List<HealthEvent>, meds: List<MedDose> = emptyList()) = viewModelScope.launch {
        events.forEach { put(it) }
        meds.forEach { put(it) }
    }

    fun deleteMedDose(dose: MedDose) = viewModelScope.launch {
        if (sync.isSyncing) sync.delete(Collections.MEDS, dose.id) else dao.deleteMedDose(dose)
    }

    // Arrivals and departures
    fun logPresence(event: PresenceEvent) = viewModelScope.launch { put(event) }

    fun deletePresence(event: PresenceEvent) = viewModelScope.launch {
        if (sync.isSyncing) sync.delete(Collections.PRESENCE, event.id) else dao.deletePresence(event)
    }

    // Feeding stations
    fun saveStation(station: Station) = viewModelScope.launch { put(station) }

    fun deleteStation(station: Station) = viewModelScope.launch {
        if (sync.isSyncing) {
            dao.visitIdsForStation(station.id).forEach { sync.delete(Collections.STATION_VISITS, it) }
            dao.feedingIdsForStation(station.id).forEach { sync.delete(Collections.STATION_FEEDINGS, it) }
            sync.delete(Collections.STATIONS, station.id)
        } else {
            dao.deleteStationCascade(station.id)
        }
    }

    /** Records how much of the last fill is gone, and what was put in the bowl now. */
    fun fillStation(
        stationId: String,
        lastFillResults: Map<String, Int>,
        servings: List<Serving>,
        memberId: String?,
        notes: String,
        timestamp: Long,
    ) = viewModelScope.launch {
        lastFillResults.forEach { (id, quarters) ->
            dao.stationFeedingById(id)?.let { put(it.copy(quartersEaten = quarters)) }
        }
        val feedingId = newId()
        servings.forEach { s ->
            put(
                StationFeeding(
                    stationId = stationId,
                    feedingId = feedingId,
                    foodId = resolveFood(s.selectedFoodId, s.foodName, s.brand, s.barcode),
                    foodType = s.type.name,
                    quartersEaten = s.quarters,
                    photoPath = s.photoPath,
                    memberId = memberId,
                    notes = notes,
                    timestamp = timestamp,
                )
            )
        }
    }

    /** Records who ate at a station, linked to the fill that was in the bowl at that time. */
    fun logStationVisits(stationId: String, visits: List<StationVisit>) = viewModelScope.launch {
        visits.forEach { v ->
            val fill = dao.lastStationFill(stationId, v.timestamp).firstOrNull()?.feeding?.feedingId
            put(v.copy(stationId = stationId, feedingId = fill))
        }
    }

    fun deleteStationVisit(visit: StationVisit) = viewModelScope.launch {
        if (sync.isSyncing) sync.delete(Collections.STATION_VISITS, visit.id) else dao.deleteStationVisit(visit)
    }

    fun deleteStationFeeding(feeding: StationFeeding) = viewModelScope.launch {
        if (sync.isSyncing) sync.delete(Collections.STATION_FEEDINGS, feeding.id) else dao.deleteStationFeeding(feeding)
        feeding.photoPath?.let { File(it).delete() }
    }

    // Reminders
    fun saveReminder(reminder: Reminder) = viewModelScope.launch {
        put(reminder)
        ReminderScheduler.schedule(context, reminder)
    }

    /** Marks the occurrence at [at] done, or not done again. */
    fun setReminderDone(reminder: Reminder, at: Long, done: Boolean) = viewModelScope.launch {
        val doneThrough = if (done) maxOf(reminder.doneThrough, at) else minOf(reminder.doneThrough, at - 1)
        put(reminder.copy(doneThrough = doneThrough))
    }

    fun deleteReminder(reminder: Reminder) = viewModelScope.launch {
        ReminderScheduler.cancel(context, reminder.id)
        if (sync.isSyncing) sync.delete(Collections.REMINDERS, reminder.id) else dao.deleteReminder(reminder)
    }
}
