package com.knarrstudio.familypettracker.reminders

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.knarrstudio.familypettracker.MainActivity
import com.knarrstudio.familypettracker.PetTrackerApp
import com.knarrstudio.familypettracker.R
import com.knarrstudio.familypettracker.data.AppDatabase
import com.knarrstudio.familypettracker.data.ReminderKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(ReminderScheduler.EXTRA_ID) ?: return
        val at = intent.getLongExtra(ReminderScheduler.EXTRA_AT, System.currentTimeMillis())
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = AppDatabase.get(context).dao()
                val reminder = dao.reminderById(id) ?: return@launch
                if (!reminder.active) return@launch
                val pet = reminder.petId?.let { dao.petById(it) }
                val kind = ReminderKind.from(reminder.kind)
                val details = buildList {
                    pet?.let { add(it.name) }
                    if (reminder.notes.isNotBlank()) add(reminder.notes)
                }.joinToString(" · ")

                val open = PendingIntent.getActivity(
                    context,
                    0,
                    Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                    PendingIntent.FLAG_IMMUTABLE,
                )
                val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_launcher_foreground)
                    .setContentTitle("${kind.emoji} ${reminder.title}")
                    .setContentText(details.ifBlank { kind.label })
                    .setStyle(NotificationCompat.BigTextStyle().bigText(details.ifBlank { kind.label }))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setContentIntent(open)
                    .addAction(
                        0,
                        "Done",
                        PendingIntent.getBroadcast(
                            context,
                            id.hashCode(),
                            Intent(context, ReminderDoneReceiver::class.java)
                                .setAction(ReminderScheduler.ACTION_DONE + "." + id)
                                .putExtra(ReminderScheduler.EXTRA_ID, id)
                                .putExtra(ReminderScheduler.EXTRA_AT, at),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                        ),
                    )
                    .setAutoCancel(true)
                    .build()

                // A reminder assigned to someone only rings on that person's phone.
                val me = (context.applicationContext as? PetTrackerApp)?.prefs?.currentMemberId?.value
                val forSomeoneElse = reminder.assignedMemberId != null && me != null && me != reminder.assignedMemberId
                val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                val allowed = !forSomeoneElse && canNotify
                if (allowed) {
                    NotificationManagerCompat.from(context).notify(id.hashCode(), notification)
                }
                // Set up the next time, if it repeats.
                ReminderScheduler.schedule(context, reminder)
            } finally {
                pending.finish()
            }
        }
    }
}
