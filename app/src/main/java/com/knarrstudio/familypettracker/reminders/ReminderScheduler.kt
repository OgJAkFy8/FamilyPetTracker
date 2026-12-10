package com.knarrstudio.familypettracker.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.knarrstudio.familypettracker.data.AppDatabase
import com.knarrstudio.familypettracker.data.Reminder
import com.knarrstudio.familypettracker.data.Repeat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

object ReminderScheduler {
    const val CHANNEL_ID = "reminders"
    const val EXTRA_ID = "reminder_id"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Meds, appointments and feeding",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply { description = "Reminders you set in the calendar" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** The next time this reminder should ring after [now], or null if it never will again. */
    fun nextTrigger(r: Reminder, now: Long = System.currentTimeMillis()): Long? {
        if (!r.active) return null
        if (r.timeMillis > now) return r.timeMillis
        val zone = ZoneId.systemDefault()
        val start = Instant.ofEpochMilli(r.timeMillis).atZone(zone)
        val step: ChronoUnit = when (Repeat.from(r.repeat)) {
            Repeat.NONE -> return null
            Repeat.DAILY -> ChronoUnit.DAYS
            Repeat.WEEKLY -> ChronoUnit.WEEKS
            Repeat.MONTHLY -> ChronoUnit.MONTHS
        }
        // Jump close to now, then step forward. Counting from the start keeps
        // monthly reminders on the same day of the month.
        val nowZoned = Instant.ofEpochMilli(now).atZone(zone)
        var n = maxOf(0L, step.between(start, nowZoned) - 1)
        while (true) {
            val t = start.plus(n, step).toInstant().toEpochMilli()
            if (t > now) return t
            n++
        }
    }

    /** Whether a reminder falls on [date], used by the calendar. */
    fun occursOn(r: Reminder, date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        val first = Instant.ofEpochMilli(r.timeMillis).atZone(zone).toLocalDate()
        if (date.isBefore(first)) return false
        return when (Repeat.from(r.repeat)) {
            Repeat.NONE -> date == first
            Repeat.DAILY -> true
            Repeat.WEEKLY -> ChronoUnit.DAYS.between(first, date) % 7 == 0L
            Repeat.MONTHLY -> first.plusMonths(ChronoUnit.MONTHS.between(first, date)) == date
        }
    }

    fun schedule(context: Context, r: Reminder) {
        val next = nextTrigger(r)
        if (next == null) {
            cancel(context, r.id)
            return
        }
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = pendingIntent(context, r.id)
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        if (canExact) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi)
        }
    }

    fun cancel(context: Context, id: String) {
        context.getSystemService(AlarmManager::class.java).cancel(pendingIntent(context, id))
    }

    suspend fun rescheduleAll(context: Context) {
        AppDatabase.get(context).dao().allReminders().forEach { schedule(context, it) }
    }

    private fun pendingIntent(context: Context, id: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction("com.knarrstudio.familypettracker.REMINDER.$id")
            .putExtra(EXTRA_ID, id)
        return PendingIntent.getBroadcast(
            context,
            id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
