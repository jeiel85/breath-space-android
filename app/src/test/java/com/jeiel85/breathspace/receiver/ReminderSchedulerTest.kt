package com.jeiel85.breathspace.receiver

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderSchedulerTest {
    private val seoul: TimeZone = TimeZone.getTimeZone("Asia/Seoul")

    private fun at(day: Int, hour: Int, minute: Int = 0): Long =
        Calendar.getInstance(seoul).apply {
            clear()
            set(2026, Calendar.DECEMBER, day, hour, minute, 0)
        }.timeInMillis

    private fun triggers(now: Long, hour: Int, minute: Int, frequency: Int) =
        ReminderScheduler.computeTriggerTimes(now, hour, minute, frequency, seoul)

    @Test
    fun onceDaily_laterToday_firesToday() {
        assertEquals(listOf(at(3, 20)), triggers(at(3, 10), 20, 0, 1))
    }

    @Test
    fun onceDaily_alreadyPassed_firesTomorrow() {
        assertEquals(listOf(at(4, 20)), triggers(at(3, 21), 20, 0, 1))
    }

    @Test
    fun onceDaily_exactlyNow_movesToTomorrow() {
        // The receiver re-arms right at the trigger time, so "now" must not be scheduled again.
        assertEquals(listOf(at(4, 20)), triggers(at(3, 20), 20, 0, 1))
    }

    @Test
    fun keepsMinuteOfTheSlot() {
        assertEquals(listOf(at(3, 7, 35)), triggers(at(3, 6), 7, 35, 1))
    }

    @Test
    fun threeTimesDaily_slotPastMidnightStillFiresToday() {
        // Base 20:00 -> slots 20:00, 04:00, 12:00. At 04:30 the 12:00 slot is still ahead today;
        // it used to be pushed to tomorrow because the slot was computed as "today 20:00 + 16h".
        assertEquals(
            listOf(at(3, 20), at(4, 4), at(3, 12)),
            triggers(at(3, 4, 30), 20, 0, 3)
        )
    }

    @Test
    fun twiceDaily_earlyMorning_morningSlotFiresToday() {
        // Base 20:00 -> slots 20:00 and 08:00. At 01:00 today's 08:00 must not be skipped.
        assertEquals(listOf(at(3, 20), at(3, 8)), triggers(at(3, 1), 20, 0, 2))
    }

    @Test
    fun everySlotIsWithinTheNextDay() {
        val now = at(3, 13, 17)
        for (frequency in 1..3) {
            for (hour in 0..23) {
                triggers(now, hour, 5, frequency).forEach { trigger ->
                    assertTrue(
                        "frequency=$frequency hour=$hour trigger=$trigger now=$now",
                        trigger > now && trigger - now <= 24L * 60 * 60 * 1000
                    )
                }
            }
        }
    }

    @Test
    fun outOfRangeFrequency_fallsBackToOnce() {
        assertEquals(listOf(at(3, 20)), triggers(at(3, 10), 20, 0, 0))
        assertEquals(listOf(at(3, 20)), triggers(at(3, 10), 20, 0, 5))
    }
}
