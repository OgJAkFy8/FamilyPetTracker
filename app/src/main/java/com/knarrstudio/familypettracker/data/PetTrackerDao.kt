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

    @Query("DELETE FROM station_visits WHERE petId = :petId")
    abstract suspend fun deleteStationVisitsForPet(petId: String)

    @Query("SELECT id FROM station_visits WHERE petId = :petId")
    abstract suspend fun stationVisitIdsForPet(petId: String): List<String>

    @Transaction
    open suspend fun deletePetCascade(pet: Pet) {
        deleteMedsForPet(pet.id)
        deleteStationVisitsForPet(pet.id)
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

    @Query("SELECT * FROM meals WHERE id = :id")
    abstract suspend fun mealById(id: String): Meal?

    // Everything, for uploading to a shared household
    @Query("SELECT * FROM pets") abstract suspend fun allPets(): List<Pet>
    @Query("SELECT * FROM members") abstract suspend fun allMembers(): List<Member>
    @Query("SELECT * FROM foods") abstract suspend fun allFoods(): List<Food>
    @Query("SELECT * FROM meals") abstract suspend fun allMeals(): List<Meal>
    @Query("SELECT * FROM health_events") abstract suspend fun allHealth(): List<HealthEvent>
    @Query("SELECT * FROM presence_events") abstract suspend fun allPresence(): List<PresenceEvent>
    @Query("SELECT id FROM meals WHERE petId = :petId") abstract suspend fun mealIdsForPet(petId: String): List<String>
    @Query("SELECT id FROM health_events WHERE petId = :petId") abstract suspend fun healthIdsForPet(petId: String): List<String>
    @Query("SELECT id FROM presence_events WHERE petId = :petId") abstract suspend fun presenceIdsForPet(petId: String): List<String>

    // Replacing a whole table with what the shared household holds
    @Query("DELETE FROM pets") abstract suspend fun clearPets()
    @Query("DELETE FROM members") abstract suspend fun clearMembers()
    @Query("DELETE FROM foods") abstract suspend fun clearFoods()
    @Query("DELETE FROM meals") abstract suspend fun clearMeals()
    @Query("DELETE FROM health_events") abstract suspend fun clearHealth()
    @Query("DELETE FROM presence_events") abstract suspend fun clearPresence()
    @Query("DELETE FROM reminders") abstract suspend fun clearReminders()
    @Upsert abstract suspend fun upsertPets(rows: List<Pet>)
    @Upsert abstract suspend fun upsertMembers(rows: List<Member>)
    @Upsert abstract suspend fun upsertFoods(rows: List<Food>)
    @Upsert abstract suspend fun upsertMeals(rows: List<Meal>)
    @Upsert abstract suspend fun upsertHealthEvents(rows: List<HealthEvent>)
    @Upsert abstract suspend fun upsertPresenceEvents(rows: List<PresenceEvent>)
    @Upsert abstract suspend fun upsertReminders(rows: List<Reminder>)

    @Transaction open suspend fun replacePets(rows: List<Pet>) { clearPets(); upsertPets(rows) }
    @Transaction open suspend fun replaceMembers(rows: List<Member>) { clearMembers(); upsertMembers(rows) }
    @Transaction open suspend fun replaceFoods(rows: List<Food>) { clearFoods(); upsertFoods(rows) }
    @Transaction open suspend fun replaceMeals(rows: List<Meal>) { clearMeals(); upsertMeals(rows) }
    @Transaction open suspend fun replaceHealth(rows: List<HealthEvent>) { clearHealth(); upsertHealthEvents(rows) }
    @Transaction open suspend fun replacePresence(rows: List<PresenceEvent>) { clearPresence(); upsertPresenceEvents(rows) }
    @Transaction open suspend fun replaceReminders(rows: List<Reminder>) { clearReminders(); upsertReminders(rows) }

    // Feeding stations
    @Query("SELECT * FROM stations ORDER BY name COLLATE NOCASE")
    abstract fun observeStations(): Flow<List<Station>>

    @Query("SELECT * FROM stations WHERE id = :id")
    abstract fun observeStation(id: String): Flow<Station?>

    @Query("SELECT * FROM stations WHERE id = :id")
    abstract suspend fun stationById(id: String): Station?

    @Query("SELECT * FROM stations") abstract suspend fun allStations(): List<Station>
    @Query("SELECT * FROM station_feedings") abstract suspend fun allStationFeedings(): List<StationFeeding>
    @Query("SELECT * FROM station_visits") abstract suspend fun allStationVisits(): List<StationVisit>
    @Query("SELECT * FROM station_feedings WHERE id = :id") abstract suspend fun stationFeedingById(id: String): StationFeeding?
    @Query("SELECT id FROM station_feedings WHERE stationId = :stationId") abstract suspend fun feedingIdsForStation(stationId: String): List<String>
    @Query("SELECT id FROM station_visits WHERE stationId = :stationId") abstract suspend fun visitIdsForStation(stationId: String): List<String>

    @Upsert abstract suspend fun upsertStation(station: Station)
    @Upsert abstract suspend fun upsertStationFeeding(feeding: StationFeeding)
    @Upsert abstract suspend fun upsertStationVisit(visit: StationVisit)
    @Delete abstract suspend fun deleteStationVisit(visit: StationVisit)
    @Delete abstract suspend fun deleteStationFeeding(feeding: StationFeeding)

    @Query("DELETE FROM station_feedings WHERE stationId = :stationId") abstract suspend fun deleteFeedingsForStation(stationId: String)
    @Query("DELETE FROM station_visits WHERE stationId = :stationId") abstract suspend fun deleteVisitsForStation(stationId: String)
    @Query("DELETE FROM stations WHERE id = :stationId") abstract suspend fun deleteStationRow(stationId: String)

    @Transaction
    open suspend fun deleteStationCascade(stationId: String) {
        deleteVisitsForStation(stationId)
        deleteFeedingsForStation(stationId)
        deleteStationRow(stationId)
    }

    @Query(
        """
        SELECT station_feedings.*, foods.name AS foodName, foods.brand AS foodBrand, members.name AS memberName
        FROM station_feedings
        LEFT JOIN foods ON station_feedings.foodId = foods.id
        LEFT JOIN members ON station_feedings.memberId = members.id
        WHERE station_feedings.stationId = :stationId
        ORDER BY station_feedings.timestamp DESC
        """
    )
    abstract fun observeStationFeedings(stationId: String): Flow<List<StationFeedingWithDetails>>

    /** Every serving of the station's latest fill at or before [before]. */
    @Query(
        """
        SELECT station_feedings.*, foods.name AS foodName, foods.brand AS foodBrand, members.name AS memberName
        FROM station_feedings
        LEFT JOIN foods ON station_feedings.foodId = foods.id
        LEFT JOIN members ON station_feedings.memberId = members.id
        WHERE station_feedings.stationId = :stationId
          AND station_feedings.timestamp = (SELECT MAX(s2.timestamp) FROM station_feedings s2 WHERE s2.stationId = :stationId AND s2.timestamp <= :before)
        """
    )
    abstract suspend fun lastStationFill(stationId: String, before: Long): List<StationFeedingWithDetails>

    /** The latest fill of every station, for the dashboard. */
    @Query(
        """
        SELECT station_feedings.*, foods.name AS foodName, foods.brand AS foodBrand, members.name AS memberName
        FROM station_feedings
        LEFT JOIN foods ON station_feedings.foodId = foods.id
        LEFT JOIN members ON station_feedings.memberId = members.id
        WHERE station_feedings.timestamp = (SELECT MAX(s2.timestamp) FROM station_feedings s2 WHERE s2.stationId = station_feedings.stationId)
        """
    )
    abstract fun observeLastStationFills(): Flow<List<StationFeedingWithDetails>>

    @Query(
        """
        SELECT station_visits.*, pets.name AS petName, members.name AS memberName
        FROM station_visits
        LEFT JOIN pets ON station_visits.petId = pets.id
        LEFT JOIN members ON station_visits.memberId = members.id
        WHERE station_visits.stationId = :stationId
        ORDER BY station_visits.timestamp DESC
        """
    )
    abstract fun observeStationVisits(stationId: String): Flow<List<StationVisitWithDetails>>

    @Query(
        """
        SELECT station_visits.*, pets.name AS petName, members.name AS memberName
        FROM station_visits
        LEFT JOIN pets ON station_visits.petId = pets.id
        LEFT JOIN members ON station_visits.memberId = members.id
        WHERE station_visits.timestamp >= :since
        ORDER BY station_visits.timestamp DESC
        """
    )
    abstract fun observeStationVisitsSince(since: Long): Flow<List<StationVisitWithDetails>>

    /** One row per food a pet could have eaten at a station visit. */
    @Query(
        """
        SELECT v.id AS visitId, s.name AS stationName, v.timestamp AS timestamp, v.liked AS liked,
               v.feedingId AS feedingId, f.foodId AS foodId, foods.name AS foodName, foods.brand AS foodBrand,
               foods.barcode AS barcode, f.quartersEaten AS quartersEaten,
               (SELECT COUNT(DISTINCT v2.petId) FROM station_visits v2
                 WHERE v2.feedingId = v.feedingId AND v2.petId IS NOT NULL) AS petsSharing
        FROM station_visits v
        JOIN stations s ON s.id = v.stationId
        LEFT JOIN station_feedings f ON f.feedingId = v.feedingId
        LEFT JOIN foods ON foods.id = f.foodId
        WHERE v.petId = :petId
        ORDER BY v.timestamp DESC
        """
    )
    abstract fun observePetStationMeals(petId: String): Flow<List<PetStationMeal>>

    @Query("DELETE FROM stations") abstract suspend fun clearStations()
    @Query("DELETE FROM station_feedings") abstract suspend fun clearStationFeedings()
    @Query("DELETE FROM station_visits") abstract suspend fun clearStationVisits()
    @Upsert abstract suspend fun upsertStations(rows: List<Station>)
    @Upsert abstract suspend fun upsertStationFeedings(rows: List<StationFeeding>)
    @Upsert abstract suspend fun upsertStationVisits(rows: List<StationVisit>)
    @Transaction open suspend fun replaceStations(rows: List<Station>) { clearStations(); upsertStations(rows) }
    @Transaction open suspend fun replaceStationFeedings(rows: List<StationFeeding>) { clearStationFeedings(); upsertStationFeedings(rows) }
    @Transaction open suspend fun replaceStationVisits(rows: List<StationVisit>) { clearStationVisits(); upsertStationVisits(rows) }

    // Meds
    @Upsert abstract suspend fun upsertMedDose(dose: MedDose)
    @Delete abstract suspend fun deleteMedDose(dose: MedDose)
    @Query("SELECT * FROM med_doses") abstract suspend fun allMedDoses(): List<MedDose>
    @Query("SELECT id FROM med_doses WHERE petId = :petId") abstract suspend fun medIdsForPet(petId: String): List<String>
    @Query("DELETE FROM med_doses WHERE petId = :petId") abstract suspend fun deleteMedsForPet(petId: String)
    @Query("DELETE FROM med_doses") abstract suspend fun clearMedDoses()
    @Upsert abstract suspend fun upsertMedDoses(rows: List<MedDose>)
    @Transaction open suspend fun replaceMedDoses(rows: List<MedDose>) { clearMedDoses(); upsertMedDoses(rows) }

    @Query(
        """
        SELECT med_doses.*, members.name AS memberName
        FROM med_doses
        LEFT JOIN members ON med_doses.memberId = members.id
        WHERE med_doses.petId = :petId
        ORDER BY med_doses.timestamp DESC
        """
    )
    abstract fun observeMedsForPet(petId: String): Flow<List<MedDoseWithMember>>

    @Query(
        """
        SELECT med_doses.*, members.name AS memberName
        FROM med_doses
        LEFT JOIN members ON med_doses.memberId = members.id
        WHERE med_doses.timestamp >= :since
        ORDER BY med_doses.timestamp DESC
        """
    )
    abstract fun observeMedsSince(since: Long): Flow<List<MedDoseWithMember>>

    /** Medicines given before, most recent first, to pick from instead of typing. */
    @Query("SELECT name FROM med_doses GROUP BY name ORDER BY MAX(timestamp) DESC")
    abstract fun observeMedNames(): Flow<List<String>>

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
