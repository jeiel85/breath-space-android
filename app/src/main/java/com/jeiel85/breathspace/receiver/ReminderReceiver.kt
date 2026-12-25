package com.jeiel85.breathspace.receiver

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.jeiel85.breathspace.MainActivity
import java.util.Calendar
import java.util.TimeZone

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null) return

        try {
            val channelId = "breath_space_reminders"
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    channelId,
                    context.getString(com.jeiel85.breathspace.R.string.notif_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = context.getString(com.jeiel85.breathspace.R.string.notif_channel_description)
                }
                notificationManager.createNotificationChannel(channel)
            }

            val titlesArray = context.resources.getStringArray(com.jeiel85.breathspace.R.array.notification_titles)
            val messagesArray = context.resources.getStringArray(com.jeiel85.breathspace.R.array.notification_messages)
            
            val title = titlesArray.randomOrNull() ?: context.getString(com.jeiel85.breathspace.R.string.app_name)
            val message = messagesArray.randomOrNull() ?: context.getString(com.jeiel85.breathspace.R.string.app_description)

            val clickIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                putExtra("DEEP_LINK_TO_MOOD_CHECK", true)
            }
            
            val pendingIntent = PendingIntent.getActivity(
                context,
                System.currentTimeMillis().toInt(),
                clickIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(com.jeiel85.breathspace.R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText(message)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()

            notificationManager.notify(101, notification)
        } catch (e: Exception) {
            Log.e("ReminderReceiver", "Error delivering notification", e)
        } finally {
            // Re-arm the next occurrence even when posting the notification failed; otherwise a single
            // failure would stop every future reminder. The test notification never touches the schedule.
            intent?.let { rescheduleIfScheduledAlarm(context, it) }
        }
    }

    private fun rescheduleIfScheduledAlarm(context: Context, intent: Intent) {
        if (intent.getBooleanExtra(ReminderScheduler.EXTRA_IS_TEST, false)) return
        if (!intent.hasExtra(ReminderScheduler.EXTRA_FREQ)) return
        try {
            ReminderScheduler.scheduleAlarms(
                context,
                true,
                intent.getIntExtra(ReminderScheduler.EXTRA_HOUR, 20),
                intent.getIntExtra(ReminderScheduler.EXTRA_MIN, 0),
                intent.getIntExtra(ReminderScheduler.EXTRA_FREQ, 1)
            )
        } catch (e: Exception) {
            Log.e("ReminderReceiver", "Error re-scheduling reminders", e)
        }
    }
}

object ReminderScheduler {
    const val EXTRA_FREQ = "FREQ"
    const val EXTRA_HOUR = "HOUR"
    const val EXTRA_MIN = "MIN"
    const val EXTRA_ALARM_IDX = "ALARM_IDX"
    const val EXTRA_IS_TEST = "IS_TEST"

    /**
     * Returns the next trigger time (epoch millis) of each daily reminder slot, each the earliest occurrence
     * strictly after [nowMillis]. frequency 1 = base time, 2 = base and +12h, 3 = base, +8h and +16h;
     * anything else is treated as 1. Slots are resolved as wall-clock times of day, so a slot that wraps past
     * midnight (e.g. 20:00 + 16h = 12:00) still fires today when 12:00 is still ahead.
     */
    fun computeTriggerTimes(
        nowMillis: Long,
        hour: Int,
        minute: Int,
        frequency: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<Long> {
        val hourInterval = when (frequency) {
            2 -> 12
            3 -> 8
            else -> 24
        }
        val maxAlarms = if (frequency in 1..3) frequency else 1

        return (0 until maxAlarms).map { i ->
            val slotHour = (hour + i * hourInterval) % 24
            val alarmCalendar = Calendar.getInstance(timeZone).apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, slotHour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                while (timeInMillis <= nowMillis) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            alarmCalendar.timeInMillis
        }
    }

    fun cancelAlarms(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ReminderReceiver::class.java)
        
        // Cancel base alarm and any multi-frequency ones
        for (i in 0..2) {
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                1000 + i,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
        Log.d("ReminderScheduler", "Alarms cancelled")
    }

    fun scheduleAlarms(context: Context, enabled: Boolean, hour: Int, minute: Int, frequency: Int) {
        // Always cancel previous alarms first
        cancelAlarms(context)

        if (!enabled) return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerTimes = computeTriggerTimes(System.currentTimeMillis(), hour, minute, frequency)

        triggerTimes.forEachIndexed { i, triggerAtMillis ->
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                putExtra(EXTRA_FREQ, frequency)
                putExtra(EXTRA_HOUR, hour)
                putExtra(EXTRA_MIN, minute)
                putExtra(EXTRA_ALARM_IDX, i)
            }

            val pendingIntent = PendingIntent.getBroadcast(
                context,
                1000 + i,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.set(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
            Log.d("ReminderScheduler", "Alarm $i scheduled at: ${java.util.Date(triggerAtMillis)}")
        }
    }

    fun triggerTestNotification(context: Context) {
        // Marked as a test so the receiver only posts the notification and leaves the user's schedule alone.
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_IS_TEST, true)
        }
        context.sendBroadcast(intent)
    }
}
