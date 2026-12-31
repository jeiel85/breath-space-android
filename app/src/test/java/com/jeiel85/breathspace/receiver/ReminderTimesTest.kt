package com.jeiel85.breathspace.receiver

import android.app.AlarmManager
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jeiel85.breathspace.data.Options
import com.jeiel85.breathspace.data.database.UserPreferencesEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ReminderTimesTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val armed get() = shadowOf(app.getSystemService(Context.ALARM_SERVICE) as AlarmManager).scheduledAlarms.map { a -> Calendar.getInstance().apply { timeInMillis = a.triggerAtMs }.let { it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE) } }.sorted()

    @Test fun `옛 버전의 알림 시각을 그대로 이어받는다`() {
        Options(app).adopt(UserPreferencesEntity(isNotificationEnabled = true, notificationHour = 21, notificationMinute = 30, notificationFrequency = 2))
        val c = Options(app).choice.value; assertTrue(c.remind); assertEquals(listOf(9 * 60 + 30, 21 * 60 + 30), c.times)
        ReminderScheduler.sync(app); assertEquals(listOf(9 * 60 + 30, 21 * 60 + 30), armed)
    }

    @Test fun `이어받기는 한 번뿐이다`() {
        val o = Options(app); o.adopt(UserPreferencesEntity(isNotificationEnabled = true)); o.change { it.copy(remind = false, times = listOf(600)) }
        Options(app).adopt(UserPreferencesEntity(isNotificationEnabled = true, notificationHour = 7)); assertFalse(Options(app).choice.value.remind); assertEquals(listOf(600), Options(app).choice.value.times)
    }

    @Test fun `처음 쓰는 사람은 알림이 꺼져 있다`() { Options(app).adopt(null); ReminderScheduler.sync(app); assertTrue(armed.isEmpty()) }

    @Test fun `울린 뒤에는 고른 시각으로 다시 건다`() {
        val o = Options(app); o.adopt(null); o.change { it.copy(remind = true, times = listOf(480, 780)) }
        // 옛 버전이 걸어 둔 알람이 뒤늦게 와도 새로 고른 시각이 이긴다.
        ReminderReceiver().onReceive(app, Intent(app, ReminderReceiver::class.java).putExtra(ReminderScheduler.EXTRA_FREQ, 3).putExtra(ReminderScheduler.EXTRA_HOUR, 7))
        assertEquals(listOf(480, 780), armed)
    }

    @Test fun `끄면 걸어 둔 것이 모두 풀린다`() {
        val o = Options(app); o.adopt(null); o.change { it.copy(remind = true, times = listOf(480, 780, 1200)) }; ReminderScheduler.sync(app); assertEquals(3, armed.size)
        o.change { it.copy(remind = false) }; ReminderScheduler.sync(app); assertTrue(armed.isEmpty())
    }
}
