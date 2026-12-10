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
