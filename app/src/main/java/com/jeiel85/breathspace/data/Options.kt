package com.jeiel85.breathspace.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.jeiel85.breathspace.data.database.UserPreferencesEntity
import com.jeiel85.breathspace.receiver.ReminderScheduler
import com.jeiel85.breathspace.session.Mood
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** 고른 것들. [times]는 알림을 보낼 때로, 자정부터의 분. */
data class Choice(
    val mood: Mood = Mood.CALM, val sound: Boolean = false, val touch: Boolean = true,
    val remind: Boolean = false, val times: List<Int> = listOf(20 * 60),
)

/** 1.x가 쓰던 기록과 설정(Room)은 그대로 두고, 2.0에서 새로 생긴 설정만 여기에 둔다. */
class Options(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences("breath_space_options", Context.MODE_PRIVATE)
    private val flow = MutableStateFlow(read())
    val choice: StateFlow<Choice> = flow

    private fun read(): Choice {
        val d = Choice()
        return Choice(
            Mood.fromStored(prefs.getString("mood", null))?.takeIf { it in Mood.pages } ?: d.mood, prefs.getBoolean("sound", d.sound), prefs.getBoolean("touch", d.touch), prefs.getBoolean("remind", d.remind),
            prefs.getString("times", null)?.split(',')?.mapNotNull { it.toIntOrNull()?.takeIf { m -> m in 0 until DAY } }?.distinct()?.sorted()?.take(MOST)?.ifEmpty { null } ?: d.times,
        )
    }

    @Synchronized
    fun change(edit: (Choice) -> Choice) {
        val c = edit(flow.value); if (c == flow.value) return
        prefs.edit { putString("mood", c.mood.key); putBoolean("sound", c.sound); putBoolean("touch", c.touch); putBoolean("remind", c.remind); putString("times", c.times.joinToString(",")) }
        flow.value = c
    }

    /** 1.x의 알림(첫 시각과 하루 횟수)을 한 번만 이어받는다. 울리던 때를 바꾸지 않는다. */
    @Synchronized
    fun adopt(old: UserPreferencesEntity?) {
        if (prefs.contains(ADOPTED)) return
        prefs.edit { putBoolean(ADOPTED, true) }
        if (old != null) change { it.copy(remind = old.isNotificationEnabled, times = ReminderScheduler.slots(old.notificationHour, old.notificationMinute, old.notificationFrequency).distinct().sorted()) }
    }

    val adopted get() = prefs.contains(ADOPTED)

    companion object { const val DAY = 24 * 60; const val MOST = 3; private const val ADOPTED = "adopted" }
}
