package com.jeiel85.breathspace.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.jeiel85.breathspace.data.database.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Re-arms the reminder alarms from the saved preferences when the system drops or invalidates them:
 * AlarmManager forgets every alarm on reboot, and the absolute trigger times go stale when the
 * clock or time zone changes.
 */
class ReminderRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in RESTORE_ACTIONS) return

        val appContext = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = AppDatabase.getDatabase(appContext).userPreferencesDao().getUserPreferences()
                if (prefs != null) {
                    ReminderScheduler.scheduleAlarms(
                        appContext,
                        prefs.isNotificationEnabled,
                        prefs.notificationHour,
                        prefs.notificationMinute,
                        prefs.notificationFrequency
                    )
                }
            } catch (e: Exception) {
                Log.e("ReminderRestoreReceiver", "Failed to restore reminders after ${intent.action}", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        val RESTORE_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED
        )
    }
}
