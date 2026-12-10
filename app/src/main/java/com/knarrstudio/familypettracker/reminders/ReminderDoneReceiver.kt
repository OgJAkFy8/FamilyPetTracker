package com.knarrstudio.familypettracker.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.knarrstudio.familypettracker.PetTrackerApp
import com.knarrstudio.familypettracker.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** The "Done" button on a reminder notification. */
class ReminderDoneReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(ReminderScheduler.EXTRA_ID) ?: return
        val at = intent.getLongExtra(ReminderScheduler.EXTRA_AT, System.currentTimeMillis())
        NotificationManagerCompat.from(context).cancel(id.hashCode())
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val r = AppDatabase.get(context).dao().reminderById(id) ?: return@launch
                val app = context.applicationContext as PetTrackerApp
                app.sync.saveReminder(r.copy(doneThrough = maxOf(r.doneThrough, at)))
            } finally {
                pending.finish()
            }
        }
    }
}
