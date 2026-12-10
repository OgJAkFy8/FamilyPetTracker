package com.knarrstudio.familypettracker.sync

import com.google.firebase.firestore.DocumentSnapshot
import com.knarrstudio.familypettracker.data.Food
import com.knarrstudio.familypettracker.data.HealthEvent
import com.knarrstudio.familypettracker.data.Meal
import com.knarrstudio.familypettracker.data.MedDose
import com.knarrstudio.familypettracker.data.Member
import com.knarrstudio.familypettracker.data.Pet
import com.knarrstudio.familypettracker.data.PresenceEvent
import com.knarrstudio.familypettracker.data.Reminder
import com.knarrstudio.familypettracker.data.Station
import com.knarrstudio.familypettracker.data.StationFeeding
import com.knarrstudio.familypettracker.data.StationVisit

/** Converts each record to and from the shape it's stored in on Firebase. */
object Collections {
    const val PETS = "pets"
    const val MEMBERS = "members"
    const val FOODS = "foods"
    const val MEALS = "meals"
    const val HEALTH = "health_events"
    const val PRESENCE = "presence_events"
    const val REMINDERS = "reminders"
    const val STATIONS = "stations"
    const val STATION_FEEDINGS = "station_feedings"
    const val STATION_VISITS = "station_visits"
    const val MEDS = "med_doses"
}

private fun DocumentSnapshot.long(key: String): Long? = getLong(key)
private fun DocumentSnapshot.int(key: String): Int? = getLong(key)?.toInt()
private fun DocumentSnapshot.bool(key: String): Boolean? = getBoolean(key)

fun Pet.toMap(): Map<String, Any?> = mapOf(
    "name" to name, "species" to species, "photoPath" to photoPath, "notes" to notes,
    "createdAt" to createdAt, "outdoor" to outdoor,
)

fun DocumentSnapshot.toPet(): Pet? {
    return Pet(
    id = id,
    name = getString("name") ?: return null,
    species = getString("species") ?: "Other",
    photoPath = getString("photoPath"),
    notes = getString("notes") ?: "",
    createdAt = long("createdAt") ?: 0L,
    outdoor = bool("outdoor") ?: false,
    )
}

fun Member.toMap(): Map<String, Any?> = mapOf("name" to name)

fun DocumentSnapshot.toMember(): Member? {
    val name = getString("name") ?: return null
    return Member(id = id, name = name)
}

fun Food.toMap(): Map<String, Any?> = mapOf("name" to name, "brand" to brand, "barcode" to barcode)

fun DocumentSnapshot.toFood(): Food? {
    return Food(
    id = id,
    name = getString("name") ?: return null,
    brand = getString("brand") ?: "",
    barcode = getString("barcode"),
    )
}

fun Meal.toMap(): Map<String, Any?> = mapOf(
    "petId" to petId, "foodId" to foodId, "quartersEaten" to quartersEaten, "liked" to liked,
    "photoPath" to photoPath, "memberId" to memberId, "notes" to notes, "timestamp" to timestamp,
    "foodType" to foodType, "feedingId" to feedingId,
)

fun DocumentSnapshot.toMeal(): Meal? {
    return Meal(
    id = id,
    petId = getString("petId") ?: return null,
    foodId = getString("foodId"),
    quartersEaten = int("quartersEaten") ?: -1,
    liked = bool("liked") ?: false,
    photoPath = getString("photoPath"),
    memberId = getString("memberId"),
    notes = getString("notes") ?: "",
    timestamp = long("timestamp") ?: 0L,
    foodType = getString("foodType") ?: "DRY",
    feedingId = getString("feedingId"),
    )
}

fun HealthEvent.toMap(): Map<String, Any?> = mapOf(
    "petId" to petId, "type" to type, "notes" to notes, "photoPath" to photoPath,
    "memberId" to memberId, "timestamp" to timestamp, "count" to count,
)

fun DocumentSnapshot.toHealth(): HealthEvent? {
    return HealthEvent(
    id = id,
    petId = getString("petId") ?: return null,
    type = getString("type") ?: "OTHER",
    notes = getString("notes") ?: "",
    photoPath = getString("photoPath"),
    memberId = getString("memberId"),
    timestamp = long("timestamp") ?: 0L,
    count = int("count") ?: 1,
    )
}

fun PresenceEvent.toMap(): Map<String, Any?> = mapOf(
    "petId" to petId, "arrived" to arrived, "notes" to notes, "memberId" to memberId, "timestamp" to timestamp,
)

fun DocumentSnapshot.toPresence(): PresenceEvent? {
    return PresenceEvent(
    id = id,
    petId = getString("petId") ?: return null,
    arrived = bool("arrived") ?: true,
    notes = getString("notes") ?: "",
    memberId = getString("memberId"),
    timestamp = long("timestamp") ?: 0L,
    )
}

fun Reminder.toMap(): Map<String, Any?> = mapOf(
    "petId" to petId, "title" to title, "kind" to kind, "timeMillis" to timeMillis, "repeat" to repeat,
    "assignedMemberId" to assignedMemberId, "notes" to notes, "active" to active, "doneThrough" to doneThrough,
)

fun DocumentSnapshot.toReminder(): Reminder? {
    return Reminder(
    id = id,
    petId = getString("petId"),
    title = getString("title") ?: return null,
    kind = getString("kind") ?: "OTHER",
    timeMillis = long("timeMillis") ?: return null,
    repeat = getString("repeat") ?: "NONE",
    assignedMemberId = getString("assignedMemberId"),
    notes = getString("notes") ?: "",
    active = bool("active") ?: true,
    doneThrough = long("doneThrough") ?: 0L,
    )
}

fun Station.toMap(): Map<String, Any?> = mapOf(
    "name" to name, "petIds" to petIds, "notes" to notes, "createdAt" to createdAt,
)

fun DocumentSnapshot.toStation(): Station? {
    val name = getString("name") ?: return null
    return Station(
        id = id,
        name = name,
        petIds = getString("petIds") ?: "",
        notes = getString("notes") ?: "",
        createdAt = long("createdAt") ?: 0L,
    )
}

fun StationFeeding.toMap(): Map<String, Any?> = mapOf(
    "stationId" to stationId, "feedingId" to feedingId, "foodId" to foodId, "foodType" to foodType,
    "quartersEaten" to quartersEaten, "photoPath" to photoPath, "memberId" to memberId, "notes" to notes,
    "timestamp" to timestamp,
)

fun DocumentSnapshot.toStationFeeding(): StationFeeding? {
    val stationId = getString("stationId") ?: return null
    return StationFeeding(
        id = id,
        stationId = stationId,
        feedingId = getString("feedingId") ?: id,
        foodId = getString("foodId"),
        foodType = getString("foodType") ?: "DRY",
        quartersEaten = int("quartersEaten") ?: -1,
        photoPath = getString("photoPath"),
        memberId = getString("memberId"),
        notes = getString("notes") ?: "",
        timestamp = long("timestamp") ?: 0L,
    )
}

fun StationVisit.toMap(): Map<String, Any?> = mapOf(
    "stationId" to stationId, "feedingId" to feedingId, "visitor" to visitor, "petId" to petId,
    "liked" to liked, "memberId" to memberId, "notes" to notes, "timestamp" to timestamp,
)

fun DocumentSnapshot.toStationVisit(): StationVisit? {
    val stationId = getString("stationId") ?: return null
    return StationVisit(
        id = id,
        stationId = stationId,
        feedingId = getString("feedingId"),
        visitor = getString("visitor") ?: "UNKNOWN",
        petId = getString("petId"),
        liked = bool("liked") ?: false,
        memberId = getString("memberId"),
        notes = getString("notes") ?: "",
        timestamp = long("timestamp") ?: 0L,
    )
}

fun MedDose.toMap(): Map<String, Any?> = mapOf(
    "petId" to petId, "name" to name, "dose" to dose, "method" to method, "outcome" to outcome,
    "feedingId" to feedingId, "memberId" to memberId, "notes" to notes, "timestamp" to timestamp,
)

fun DocumentSnapshot.toMedDose(): MedDose? {
    val petId = getString("petId") ?: return null
    val name = getString("name") ?: return null
    return MedDose(
        id = id,
        petId = petId,
        name = name,
        dose = getString("dose") ?: "",
        method = getString("method") ?: "OTHER",
        outcome = getString("outcome") ?: "GIVEN",
        feedingId = getString("feedingId"),
        memberId = getString("memberId"),
        notes = getString("notes") ?: "",
        timestamp = long("timestamp") ?: 0L,
    )
}
