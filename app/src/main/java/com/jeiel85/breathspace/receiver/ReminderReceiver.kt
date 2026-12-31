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
import com.jeiel85.breathspace.R
import com.jeiel85.breathspace.data.Options
import java.util.Calendar
import java.util.TimeZone

/** Posts the reminder and arms the next one. The class name is kept from 1.x so alarms it armed still arrive. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        try {
            post(context)
        } catch (e: SecurityException) {
            Log.w("ReminderReceiver", "Notifications are not allowed", e)
        } finally {
            // Re-arm even when posting failed; otherwise a single failure would stop every future reminder.
            // The test notification never touches the schedule.
            if (!intent.getBooleanExtra(ReminderScheduler.EXTRA_IS_TEST, false)) rearm(context, intent)
        }
    }

    private fun post(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.notif_channel_name), NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = context.getString(R.string.notif_channel_description) },
            )
        }
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        manager.notify(
            101,
            NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_notify).setColor(0xFF3C7FC4.toInt())
                .setContentTitle(context.getString(R.string.notif_title)).setContentText(context.getString(R.string.notif_text))
                .setContentIntent(open).setAutoCancel(true).build(),
        )
    }

    private fun rearm(context: Context, intent: Intent) {
        val options = Options(context)
        if (options.adopted) { ReminderScheduler.sync(context); return }
        // An alarm armed by 1.x that fires before the app was opened once: carry on with the schedule it holds.
        if (intent.hasExtra(ReminderScheduler.EXTRA_FREQ)) ReminderScheduler.scheduleAlarms(
            context, true, intent.getIntExtra(ReminderScheduler.EXTRA_HOUR, 20), intent.getIntExtra(ReminderScheduler.EXTRA_MIN, 0), intent.getIntExtra(ReminderScheduler.EXTRA_FREQ, 1),
        )
    }

    private companion object { const val CHANNEL = "breath_space_reminders" }
}

object ReminderScheduler {
    const val EXTRA_FREQ = "FREQ"
    const val EXTRA_HOUR = "HOUR"
    const val EXTRA_MIN = "MIN"
    const val EXTRA_ALARM_IDX = "ALARM_IDX"
    const val EXTRA_IS_TEST = "IS_TEST"

    /** Minutes of day of the slots 1.x derived from a first time and a daily count: 2 = +12h, 3 = +8h and +16h. */
    fun slots(hour: Int, minute: Int, frequency: Int): List<Int> {
        val count = if (frequency in 1..3) frequency else 1
        return (0 until count).map { (hour + it * 24 / count) % 24 * 60 + minute }
    }

    /** The earliest occurrence of [minuteOfDay] strictly after [nowMillis], as wall-clock time in [timeZone]. */
    fun next(nowMillis: Long, minuteOfDay: Int, timeZone: TimeZone = TimeZone.getDefault()): Long = Calendar.getInstance(timeZone).apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, minuteOfDay / 60); set(Calendar.MINUTE, minuteOfDay % 60); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        while (timeInMillis <= nowMillis) add(Calendar.DAY_OF_YEAR, 1)
    }.timeInMillis

    fun computeTriggerTimes(nowMillis: Long, hour: Int, minute: Int, frequency: Int, timeZone: TimeZone = TimeZone.getDefault()): List<Long> =
        slots(hour, minute, frequency).map { next(nowMillis, it, timeZone) }

    /** Arms exactly what the settings say. */
    fun sync(context: Context) { val c = Options(context).choice.value; arm(context, if (c.remind) c.times else emptyList()) { this } }

    /** The 1.x form of the schedule; keeps its extras so the next alarm can continue it. */
    fun scheduleAlarms(context: Context, enabled: Boolean, hour: Int, minute: Int, frequency: Int) =
        arm(context, if (enabled) slots(hour, minute, frequency) else emptyList()) { putExtra(EXTRA_FREQ, frequency).putExtra(EXTRA_HOUR, hour).putExtra(EXTRA_MIN, minute) }

    private fun arm(context: Context, times: List<Int>, more: Intent.() -> Intent) {
        cancelAlarms(context)
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = System.currentTimeMillis()
        times.forEachIndexed { i, minute ->
            val pending = PendingIntent.getBroadcast(
                context, 1000 + i, Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_ALARM_IDX, i).more(), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next(now, minute), pending)
        }
    }

    fun cancelAlarms(context: Context) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        for (i in 0..2) PendingIntent.getBroadcast(context, 1000 + i, Intent(context, ReminderReceiver::class.java), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)?.let { manager.cancel(it); it.cancel() }
    }

    fun triggerTestNotification(context: Context) = context.sendBroadcast(Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_IS_TEST, true))
}
