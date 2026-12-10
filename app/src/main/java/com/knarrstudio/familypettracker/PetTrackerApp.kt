package com.knarrstudio.familypettracker

import android.app.Application
import com.knarrstudio.familypettracker.data.Prefs
import com.knarrstudio.familypettracker.reminders.ReminderScheduler
import com.knarrstudio.familypettracker.sync.SyncManager
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PetTrackerApp : Application() {
    lateinit var prefs: Prefs
        private set
    lateinit var sync: SyncManager
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        sync = SyncManager(this, prefs)
        try {
            sync.start()
        } catch (e: Exception) {
            Log.w("PetTrackerApp", "Sync couldn't start", e)
        }
        ReminderScheduler.createChannel(this)
        appScope.launch { ReminderScheduler.rescheduleAll(this@PetTrackerApp) }
    }
}
