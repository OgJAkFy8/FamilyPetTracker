package com.knarrstudio.familypettracker.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/** Random ids (instead of 1, 2, 3...) so records from several phones can be merged later. */
fun newId(): String = UUID.randomUUID().toString()

@Entity(tableName = "pets")
data class Pet(
    @PrimaryKey val id: String = newId(),
    val name: String,
    val species: String,
    val photoPath: String? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    /** Comes and goes (outdoor or feral), so arrivals and departures are tracked. */
    @ColumnInfo(defaultValue = "0") val outdoor: Boolean = false,
)

/** A person in the household who feeds or looks after the pets. */
@Entity(tableName = "members")
data class Member(
    @PrimaryKey val id: String = newId(),
    val name: String,
)

@Entity(tableName = "foods", indices = [Index(value = ["barcode"])])
data class Food(
    @PrimaryKey val id: String = newId(),
    val name: String,
    val brand: String = "",
    val barcode: String? = null,
)

enum class FoodType(val label: String) {
    DRY("Dry"),
    WET("Wet"),
    TREAT("Treat");

    companion object {
        fun from(name: String): FoodType = entries.firstOrNull { it.name == name } ?: DRY
    }
}

/** Marks a serving whose bowl hasn't been checked yet. */
const val NOT_CHECKED = -1

/**
 * One serving of one food. [quartersEaten] is 0 (none) to 4 (all of it), or [NOT_CHECKED].
 * Dry and wet food served together share a [feedingId] and a timestamp.
 */
@Entity(tableName = "meals", indices = [Index("petId"), Index("foodId")])
data class Meal(
    @PrimaryKey val id: String = newId(),
    val petId: String,
    val foodId: String?,
    val quartersEaten: Int,
    val liked: Boolean,
    val photoPath: String? = null,
    val memberId: String? = null,
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "DRY") val foodType: String = FoodType.DRY.name,
    val feedingId: String? = null,
)

enum class HealthType(val label: String, val emoji: String) {
    VOMIT("Vomit", "🤢"),
    POOP("Poop", "💩"),
    DIARRHEA("Diarrhea", "⚠️"),
    PEE("Pee", "💧"),
    HAIRBALL("Hairball", "🧶"),
    OTHER("Other", "📝");

    companion object {
        fun from(name: String): HealthType = entries.firstOrNull { it.name == name } ?: OTHER
    }
}

@Entity(tableName = "health_events", indices = [Index("petId")])
data class HealthEvent(
    @PrimaryKey val id: String = newId(),
    val petId: String,
    val type: String,
    val notes: String = "",
    val photoPath: String? = null,
    val memberId: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    /** How many times it happened, e.g. 2 pees found at once. */
    @ColumnInfo(defaultValue = "1") val count: Int = 1,
)

/** An outdoor pet showing up ([arrived] = true) or leaving. */
@Entity(tableName = "presence_events", indices = [Index("petId")])
data class PresenceEvent(
    @PrimaryKey val id: String = newId(),
    val petId: String,
    val arrived: Boolean,
    val notes: String = "",
    val memberId: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
)

data class PresenceWithMember(
    @Embedded val event: PresenceEvent,
    val memberName: String?,
)

enum class ReminderKind(val label: String, val emoji: String) {
    MEDICATION("Medication", "💊"),
    APPOINTMENT("Appointment", "🩺"),
    FEEDING("Feeding", "🍽️"),
    OTHER("Other", "🔔");

    companion object {
        fun from(name: String): ReminderKind = entries.firstOrNull { it.name == name } ?: OTHER
    }
}

enum class Repeat(val label: String) {
    NONE("Once"),
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly");

    companion object {
        fun from(name: String): Repeat = entries.firstOrNull { it.name == name } ?: NONE
    }
}

@Entity(tableName = "reminders")
data class Reminder(
    @PrimaryKey val id: String = newId(),
    val petId: String? = null,
    val title: String,
    val kind: String,
    /** First occurrence; repeats are counted forward from here. */
    val timeMillis: Long,
    val repeat: String = Repeat.NONE.name,
    val assignedMemberId: String? = null,
    val notes: String = "",
    val active: Boolean = true,
    /** Every occurrence up to this time has been marked done. */
    @ColumnInfo(defaultValue = "0") val doneThrough: Long = 0L,
)

data class MealWithDetails(
    @Embedded val meal: Meal,
    val foodName: String?,
    val foodBrand: String?,
    val memberName: String?,
)

data class HealthWithMember(
    @Embedded val event: HealthEvent,
    val memberName: String?,
)

/** How much a pet likes one food, from every meal logged with it. */
data class FoodScore(
    val foodId: String,
    val name: String,
    val brand: String,
    val barcode: String?,
    val timesServed: Int,
    val timesLiked: Int,
    /** Average of the servings whose bowl was checked; null if none were. */
    val avgQuarters: Double?,
) {
    val likedRatio: Double get() = if (timesServed == 0) 0.0 else timesLiked.toDouble() / timesServed
    /** 0..1: thumbs-ups count a bit more than how much was eaten. */
    val score: Double get() = likedRatio * 0.6 + ((avgQuarters ?: 2.0) / 4.0) * 0.4
}

/** A bowl shared by several animals, such as an outdoor feeding spot. */
@Entity(tableName = "stations")
data class Station(
    @PrimaryKey val id: String = newId(),
    val name: String,
    /** The pets who usually eat here, as comma-separated ids. */
    val petIds: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
) {
    val petIdList: List<String> get() = petIds.split(',').filter { it.isNotBlank() }
}

/**
 * One food put in a station's bowl. Dry and wet put down together share a [feedingId]
 * and a timestamp. [quartersEaten] is filled in at the next refill, or [NOT_CHECKED].
 */
@Entity(tableName = "station_feedings", indices = [Index("stationId"), Index("feedingId")])
data class StationFeeding(
    @PrimaryKey val id: String = newId(),
    val stationId: String,
    val feedingId: String,
    val foodId: String?,
    val foodType: String = FoodType.DRY.name,
    val quartersEaten: Int = NOT_CHECKED,
    val photoPath: String? = null,
    val memberId: String? = null,
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis(),
)

enum class Visitor(val label: String, val emoji: String) {
    PET("Pet", "🐱"),
    RACCOON("Raccoon", "🦝"),
    POSSUM("Possum", "🐀"),
    NEIGHBOR_CAT("Neighbor cat", "🐈"),
    UNKNOWN("Unknown", "❓");

    companion object {
        fun from(name: String): Visitor = entries.firstOrNull { it.name == name } ?: UNKNOWN
    }
}

/** Someone seen eating at a station: one of the pets ([petId]) or another [visitor]. */
@Entity(tableName = "station_visits", indices = [Index("stationId"), Index("petId"), Index("feedingId")])
data class StationVisit(
    @PrimaryKey val id: String = newId(),
    val stationId: String,
    /** The fill they ate from, or null if the bowl hadn't been filled. */
    val feedingId: String?,
    val visitor: String = Visitor.PET.name,
    val petId: String? = null,
    val liked: Boolean = false,
    val memberId: String? = null,
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis(),
)

data class StationFeedingWithDetails(
    @Embedded val feeding: StationFeeding,
    val foodName: String?,
    val foodBrand: String?,
    val memberName: String?,
)

data class StationVisitWithDetails(
    @Embedded val visit: StationVisit,
    val petName: String?,
    val memberName: String?,
)

/** A pet's visit with one food it could have eaten, for its history and favorite foods. */
data class PetStationMeal(
    val visitId: String,
    val stationName: String,
    val timestamp: Long,
    val liked: Boolean,
    val feedingId: String?,
    val foodId: String?,
    val foodName: String?,
    val foodBrand: String?,
    val barcode: String?,
    val quartersEaten: Int?,
    /** How many different pets ate from the same fill. */
    val petsSharing: Int,
)

enum class MedMethod(val label: String, val emoji: String) {
    IN_FOOD("In food", "🍽️"),
    PILL("Pill", "💊"),
    INJECTION("Injection", "💉"),
    LIQUID("Liquid", "🧪"),
    TOPICAL("Cream / drops", "🧴"),
    OTHER("Other", "📝");

    companion object {
        fun from(name: String): MedMethod = entries.firstOrNull { it.name == name } ?: OTHER
    }
}

enum class MedOutcome(val label: String) {
    GIVEN("Took it"),
    PARTIAL("Some of it"),
    REFUSED("Refused / spit out");

    companion object {
        fun from(name: String): MedOutcome = entries.firstOrNull { it.name == name } ?: GIVEN
    }
}

/** One dose of a medicine. Mixed into a meal, it shares that meal's [feedingId]. */
@Entity(tableName = "med_doses", indices = [Index("petId")])
data class MedDose(
    @PrimaryKey val id: String = newId(),
    val petId: String,
    val name: String,
    val dose: String = "",
    val method: String = MedMethod.PILL.name,
    val outcome: String = MedOutcome.GIVEN.name,
    val feedingId: String? = null,
    val memberId: String? = null,
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis(),
)

data class MedDoseWithMember(
    @Embedded val dose: MedDose,
    val memberName: String?,
)
