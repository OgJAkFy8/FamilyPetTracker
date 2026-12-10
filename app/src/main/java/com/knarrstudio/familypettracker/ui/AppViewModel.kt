package com.knarrstudio.familypettracker.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.knarrstudio.familypettracker.PetTrackerApp
import com.knarrstudio.familypettracker.data.AppDatabase
import com.knarrstudio.familypettracker.data.Food
import com.knarrstudio.familypettracker.data.HealthEvent
import com.knarrstudio.familypettracker.data.Meal
import com.knarrstudio.familypettracker.data.Member
import com.knarrstudio.familypettracker.data.Pet
import com.knarrstudio.familypettracker.data.PresenceEvent
import com.knarrstudio.familypettracker.data.FoodType
import com.knarrstudio.familypettracker.data.newId
import com.knarrstudio.familypettracker.data.Reminder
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
    private suspend fun put(r: Reminder) = if (sync.isSyncing) sync.set(Collections.REMINDERS, r.id, r.toMap()) else dao.upsertReminder(r)

    private fun <T> Flow<List<T>>.state(): StateFlow<List<T>> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val pets = dao.observePets().state()
    val members = dao.observeMembers().state()
    val foods = dao.observeFoods().state()
    val reminders = dao.observeReminders().state()
    val lastMeals = dao.observeLastMeals().state()
    val lastPresence = dao.observeLastPresence().state()
    val currentMemberId: StateFlow<String?> = prefs.currentMemberId

    fun setCurrentMember(id: String?) = prefs.setCurrentMember(id)

    // Pets
    fun savePet(pet: Pet) = viewModelScope.launch { put(pet) }

    fun deletePet(pet: Pet) = viewModelScope.launch {
        val reminders = dao.remindersForPet(pet.id)
        reminders.forEach { ReminderScheduler.cancel(context, it.id) }
        if (sync.isSyncing) {
            dao.mealIdsForPet(pet.id).forEach { sync.delete(Collections.MEALS, it) }
            dao.healthIdsForPet(pet.id).forEach { sync.delete(Collections.HEALTH, it) }
            dao.presenceIdsForPet(pet.id).forEach { sync.delete(Collections.PRESENCE, it) }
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
    ) = viewModelScope.launch {
        lastMealResults.forEach { (id, r) ->
            if (sync.isSyncing) {
                dao.mealById(id)?.let { put(it.copy(quartersEaten = r.first, liked = r.second)) }
            } else {
                dao.updateMealResult(id, r.first, r.second)
            }
        }
        val feedingId = newId()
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

    fun logHealthEvents(events: List<HealthEvent>) = viewModelScope.launch {
        events.forEach { put(it) }
    }

    // Arrivals and departures
    fun logPresence(event: PresenceEvent) = viewModelScope.launch { put(event) }

    fun deletePresence(event: PresenceEvent) = viewModelScope.launch {
        if (sync.isSyncing) sync.delete(Collections.PRESENCE, event.id) else dao.deletePresence(event)
    }

    // Reminders
    fun saveReminder(reminder: Reminder) = viewModelScope.launch {
        put(reminder)
        ReminderScheduler.schedule(context, reminder)
    }

    fun deleteReminder(reminder: Reminder) = viewModelScope.launch {
        ReminderScheduler.cancel(context, reminder.id)
        if (sync.isSyncing) sync.delete(Collections.REMINDERS, reminder.id) else dao.deleteReminder(reminder)
    }
}
