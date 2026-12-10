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

    fun logMeal(
        petId: String,
        selectedFoodId: String?,
        foodName: String,
        brand: String,
        barcode: String?,
        quarters: Int,
        liked: Boolean,
        photoPath: String?,
        memberId: String?,
        notes: String,
    ) = viewModelScope.launch {
        val foodId = if (selectedFoodId != null) {
            val existing = dao.foodById(selectedFoodId)
            if (existing != null && existing.barcode == null && barcode != null) {
                dao.upsertFood(existing.copy(barcode = barcode))
            }
            selectedFoodId
        } else {
            val match = barcode?.let { dao.foodByBarcode(it) } ?: dao.foodByName(foodName, brand)
            match?.id ?: Food(name = foodName, brand = brand, barcode = barcode).also { dao.upsertFood(it) }.id
        }
        dao.upsertMeal(
            Meal(
                petId = petId,
                foodId = foodId,
                quartersEaten = quarters,
                liked = liked,
                photoPath = photoPath,
                memberId = memberId,
                notes = notes,
            )
        )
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
