package com.knarrstudio.familypettracker.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
abstract class PetTrackerDao {

    // Pets
    @Query("SELECT * FROM pets ORDER BY name COLLATE NOCASE")
    abstract fun observePets(): Flow<List<Pet>>

    @Query("SELECT * FROM pets WHERE id = :id")
    abstract fun observePet(id: String): Flow<Pet?>

    @Query("SELECT * FROM pets WHERE id = :id")
    abstract suspend fun petById(id: String): Pet?

    @Upsert
    abstract suspend fun upsertPet(pet: Pet)

    @Delete
    abstract suspend fun deletePet(pet: Pet)

    @Query("DELETE FROM meals WHERE petId = :petId")
    abstract suspend fun deleteMealsForPet(petId: String)

    @Query("DELETE FROM health_events WHERE petId = :petId")
    abstract suspend fun deleteHealthForPet(petId: String)

    @Query("DELETE FROM reminders WHERE petId = :petId")
    abstract suspend fun deleteRemindersForPet(petId: String)

    @Query("DELETE FROM presence_events WHERE petId = :petId")
    abstract suspend fun deletePresenceForPet(petId: String)

    @Transaction
    open suspend fun deletePetCascade(pet: Pet) {
        deletePresenceForPet(pet.id)
        deleteMealsForPet(pet.id)
        deleteHealthForPet(pet.id)
        deleteRemindersForPet(pet.id)
        deletePet(pet)
    }

    // Members
    @Query("SELECT * FROM members ORDER BY name COLLATE NOCASE")
    abstract fun observeMembers(): Flow<List<Member>>

    @Upsert
    abstract suspend fun upsertMember(member: Member)

    @Delete
    abstract suspend fun deleteMember(member: Member)

    // Foods
    @Query("SELECT * FROM foods ORDER BY name COLLATE NOCASE")
    abstract fun observeFoods(): Flow<List<Food>>

    @Query("SELECT * FROM foods WHERE id = :id")
    abstract suspend fun foodById(id: String): Food?

    @Query("SELECT * FROM foods WHERE barcode = :barcode LIMIT 1")
    abstract suspend fun foodByBarcode(barcode: String): Food?

    @Query("SELECT * FROM foods WHERE name = :name COLLATE NOCASE AND brand = :brand COLLATE NOCASE LIMIT 1")
    abstract suspend fun foodByName(name: String, brand: String): Food?

    @Upsert
    abstract suspend fun upsertFood(food: Food)

    // Meals
    @Upsert
    abstract suspend fun upsertMeal(meal: Meal)

    @Delete
    abstract suspend fun deleteMeal(meal: Meal)

    @Query(
        """
        SELECT meals.*, foods.name AS foodName, foods.brand AS foodBrand, members.name AS memberName
        FROM meals
        LEFT JOIN foods ON meals.foodId = foods.id
        LEFT JOIN members ON meals.memberId = members.id
        WHERE meals.petId = :petId
        ORDER BY meals.timestamp DESC
        """
    )
    abstract fun observeMealsForPet(petId: String): Flow<List<MealWithDetails>>

    /** The most recent meal of every pet, for "fed 20 min ago by Sam". */
    @Query(
        """
        SELECT meals.*, foods.name AS foodName, foods.brand AS foodBrand, members.name AS memberName
        FROM meals
        LEFT JOIN foods ON meals.foodId = foods.id
        LEFT JOIN members ON meals.memberId = members.id
        WHERE meals.timestamp = (SELECT MAX(m2.timestamp) FROM meals m2 WHERE m2.petId = meals.petId)
        """
    )
    abstract fun observeLastMeals(): Flow<List<MealWithDetails>>

    /** Every serving of the pet's most recent feeding (dry and wet share a timestamp). */
    @Query(
        """
        SELECT meals.*, foods.name AS foodName, foods.brand AS foodBrand, members.name AS memberName
        FROM meals
        LEFT JOIN foods ON meals.foodId = foods.id
        LEFT JOIN members ON meals.memberId = members.id
        WHERE meals.petId = :petId
          AND meals.timestamp = (SELECT MAX(m2.timestamp) FROM meals m2 WHERE m2.petId = :petId AND m2.timestamp <= :before)
        """
    )
    abstract suspend fun lastFeeding(petId: String, before: Long): List<MealWithDetails>

    @Query("UPDATE meals SET quartersEaten = :quarters, liked = :liked WHERE id = :id")
    abstract suspend fun updateMealResult(id: String, quarters: Int, liked: Boolean)

    @Query(
        """
        SELECT meals.*, foods.name AS foodName, foods.brand AS foodBrand, members.name AS memberName
        FROM meals
        LEFT JOIN foods ON meals.foodId = foods.id
        LEFT JOIN members ON meals.memberId = members.id
        WHERE meals.timestamp >= :since
        ORDER BY meals.timestamp DESC
        """
    )
    abstract fun observeMealsSince(since: Long): Flow<List<MealWithDetails>>

    @Query(
        """
        SELECT foods.id AS foodId, foods.name AS name, foods.brand AS brand, foods.barcode AS barcode,
               COUNT(meals.id) AS timesServed,
               SUM(CASE WHEN meals.liked THEN 1 ELSE 0 END) AS timesLiked,
               AVG(CASE WHEN meals.quartersEaten >= 0 THEN meals.quartersEaten END) AS avgQuarters
        FROM meals
        JOIN foods ON meals.foodId = foods.id
        WHERE meals.petId = :petId
        GROUP BY foods.id
        """
    )
    abstract fun observeFoodScores(petId: String): Flow<List<FoodScore>>

    // Health
    @Upsert
    abstract suspend fun upsertHealth(event: HealthEvent)

    @Delete
    abstract suspend fun deleteHealth(event: HealthEvent)

    @Query(
        """
        SELECT health_events.*, members.name AS memberName
        FROM health_events
        LEFT JOIN members ON health_events.memberId = members.id
        WHERE health_events.petId = :petId
        ORDER BY health_events.timestamp DESC
        """
    )
    abstract fun observeHealthForPet(petId: String): Flow<List<HealthWithMember>>

    @Query(
        """
        SELECT health_events.*, members.name AS memberName
        FROM health_events
        LEFT JOIN members ON health_events.memberId = members.id
        WHERE health_events.timestamp >= :since
        ORDER BY health_events.timestamp DESC
        """
    )
    abstract fun observeHealthSince(since: Long): Flow<List<HealthWithMember>>

    // Arrivals and departures
    @Upsert
    abstract suspend fun upsertPresence(event: PresenceEvent)

    @Delete
    abstract suspend fun deletePresence(event: PresenceEvent)

    @Query(
        """
        SELECT presence_events.*, members.name AS memberName
        FROM presence_events
        LEFT JOIN members ON presence_events.memberId = members.id
        WHERE presence_events.petId = :petId
        ORDER BY presence_events.timestamp DESC
        """
    )
    abstract fun observePresenceForPet(petId: String): Flow<List<PresenceWithMember>>

    /** The latest arrival or departure of every pet. */
    @Query(
        """
        SELECT presence_events.*, members.name AS memberName
        FROM presence_events
        LEFT JOIN members ON presence_events.memberId = members.id
        WHERE presence_events.timestamp = (SELECT MAX(p2.timestamp) FROM presence_events p2 WHERE p2.petId = presence_events.petId)
        """
    )
    abstract fun observeLastPresence(): Flow<List<PresenceWithMember>>

    @Query(
        """
        SELECT presence_events.*, members.name AS memberName
        FROM presence_events
        LEFT JOIN members ON presence_events.memberId = members.id
        WHERE presence_events.timestamp >= :since
        ORDER BY presence_events.timestamp DESC
        """
    )
    abstract fun observePresenceSince(since: Long): Flow<List<PresenceWithMember>>

    // Reminders
    @Query("SELECT * FROM reminders ORDER BY timeMillis")
    abstract fun observeReminders(): Flow<List<Reminder>>

    @Query("SELECT * FROM reminders")
    abstract suspend fun allReminders(): List<Reminder>

    @Query("SELECT * FROM reminders WHERE petId = :petId")
    abstract suspend fun remindersForPet(petId: String): List<Reminder>

    @Query("SELECT * FROM reminders WHERE id = :id")
    abstract suspend fun reminderById(id: String): Reminder?

    @Upsert
    abstract suspend fun upsertReminder(reminder: Reminder)

    @Delete
    abstract suspend fun deleteReminder(reminder: Reminder)
}
