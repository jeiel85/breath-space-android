package com.jeiel85.breathspace.receiver

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ReminderReceiverTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val alarmManager: AlarmManager
        get() = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val notificationManager: NotificationManager
        get() = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    @Before
    fun grantNotificationPermission() {
        shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @Test
    fun testNotification_isShown_withoutTouchingTheSchedule() {
        ReminderScheduler.triggerTestNotification(context)
        val broadcast = shadowOf(context as Application).broadcastIntents.single()

        ReminderReceiver().onReceive(context, broadcast)

        assertEquals(1, shadowOf(notificationManager).allNotifications.size)
        // It used to re-arm a hard-coded daily 20:00 reminder, overwriting the user's schedule
        // (or enabling reminders the user had turned off).
        assertEquals(0, shadowOf(alarmManager).scheduledAlarms.size)
    }

    @Test
    fun scheduledAlarm_reArmsEverySlotOfTheSavedSchedule() {
        val fired = Intent(context, ReminderReceiver::class.java)
            .putExtra(ReminderScheduler.EXTRA_FREQ, 3)
            .putExtra(ReminderScheduler.EXTRA_HOUR, 7)
            .putExtra(ReminderScheduler.EXTRA_MIN, 30)
            .putExtra(ReminderScheduler.EXTRA_ALARM_IDX, 0)

        ReminderReceiver().onReceive(context, fired)

        assertEquals(1, shadowOf(notificationManager).allNotifications.size)
        assertEquals(3, shadowOf(alarmManager).scheduledAlarms.size)
    }
}
