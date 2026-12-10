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
import java.io.File

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val context get() = getApplication<Application>()
    val dao = AppDatabase.get(app).dao()
    private val prefs = (app as PetTrackerApp).prefs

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
    fun savePet(pet: Pet) = viewModelScope.launch { dao.upsertPet(pet) }

    fun deletePet(pet: Pet) = viewModelScope.launch {
        dao.remindersForPet(pet.id).forEach { ReminderScheduler.cancel(context, it.id) }
        dao.deletePetCascade(pet)
    }

    // Family
    fun addMember(name: String) = viewModelScope.launch {
        val member = Member(name = name)
        dao.upsertMember(member)
        if (currentMemberId.value == null) prefs.setCurrentMember(member.id)
    }

    fun deleteMember(member: Member) = viewModelScope.launch {
        dao.deleteMember(member)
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
        lastMealResults.forEach { (id, r) -> dao.updateMealResult(id, r.first, r.second) }
        val feedingId = newId()
        servings.forEach { s ->
            val foodId = resolveFood(s.selectedFoodId, s.foodName, s.brand, s.barcode)
            dao.upsertMeal(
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
                dao.upsertFood(existing.copy(barcode = barcode))
            }
            return selectedFoodId
        }
        val match = barcode?.let { dao.foodByBarcode(it) } ?: dao.foodByName(name, brand)
        return match?.id ?: Food(name = name, brand = brand, barcode = barcode).also { dao.upsertFood(it) }.id
    }

    fun deleteMeal(meal: Meal) = viewModelScope.launch {
        dao.deleteMeal(meal)
        meal.photoPath?.let { File(it).delete() }
    }

    // Health
    fun logHealth(event: HealthEvent) = viewModelScope.launch { dao.upsertHealth(event) }

    fun deleteHealth(event: HealthEvent) = viewModelScope.launch {
        dao.deleteHealth(event)
        event.photoPath?.let { File(it).delete() }
    }

    fun logHealthEvents(events: List<HealthEvent>) = viewModelScope.launch {
        events.forEach { dao.upsertHealth(it) }
    }

    // Arrivals and departures
    fun logPresence(event: PresenceEvent) = viewModelScope.launch { dao.upsertPresence(event) }

    fun deletePresence(event: PresenceEvent) = viewModelScope.launch { dao.deletePresence(event) }

    // Reminders
    fun saveReminder(reminder: Reminder) = viewModelScope.launch {
        dao.upsertReminder(reminder)
        ReminderScheduler.schedule(context, reminder)
    }

    fun deleteReminder(reminder: Reminder) = viewModelScope.launch {
        ReminderScheduler.cancel(context, reminder.id)
        dao.deleteReminder(reminder)
    }
}
