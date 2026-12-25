package com.jeiel85.breathspace.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.jeiel85.breathspace.data.database.AppDatabase
import com.jeiel85.breathspace.data.database.BreathingSessionEntity
import com.jeiel85.breathspace.data.database.UserPreferencesEntity
import com.jeiel85.breathspace.data.repository.BreathRepository
import com.jeiel85.breathspace.receiver.ReminderScheduler
import com.jeiel85.breathspace.session.Mood
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BreathViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle
) : AndroidViewModel(application) {
    private val database = AppDatabase.getDatabase(application)
    private val repository = BreathRepository(
        database.userPreferencesDao(),
        database.breathingSessionDao()
    )

    // null until the stored row has been read. A default object here would be indistinguishable from
    // "onboarding not completed", so the first screen would be chosen before the real value arrived.
    val userPreferences: StateFlow<UserPreferencesEntity?> = repository.userPreferencesFlow
        .map<UserPreferencesEntity, UserPreferencesEntity?> { it }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val allSessions: StateFlow<List<BreathingSessionEntity>> = repository.allSessionsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val todaySessions: StateFlow<List<BreathingSessionEntity>> = repository.todaySessionsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val totalSessionsCount: StateFlow<Int> = repository.totalCompletedSessionsCountFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    val totalBreathingDuration: StateFlow<Int> = repository.totalBreathingDurationFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    // Bridge states for current session. Kept in SavedStateHandle so that when the process is killed in the
    // background mid-session, the restored session keeps its original length and mood instead of falling back to
    // 60 s (which, together with the restored elapsed time, would end the session early and record the wrong length).
    // Holds a Mood key (see Mood.key), not the label on screen, so the record does not depend on the language.
    var sessionMoodBefore: String
        get() = savedStateHandle[KEY_SESSION_MOOD_BEFORE] ?: Mood.UNSURE.key
        set(value) { savedStateHandle[KEY_SESSION_MOOD_BEFORE] = value }

    var sessionDurationSeconds: Int
        // A session opened from a reminder never passes the home screen that sets this, so fall back to the
        // length the user chose there before the 60 s default.
        get() = savedStateHandle.get<Int>(KEY_SESSION_DURATION_SECONDS)
            ?: userPreferences.value?.defaultSessionDuration
            ?: 60
        set(value) { savedStateHandle[KEY_SESSION_DURATION_SECONDS] = value }

    fun completeOnboarding() {
        viewModelScope.launch {
            repository.setOnboardingCompleted(true)
        }
    }

    fun saveNotificationSettings(enabled: Boolean, hour: Int, minute: Int, frequency: Int) {
        viewModelScope.launch {
            repository.setNotificationSettings(enabled, hour, minute, frequency)
            ReminderScheduler.scheduleAlarms(getApplication(), enabled, hour, minute, frequency)
        }
    }

    fun setSessionDuration(seconds: Int) {
        viewModelScope.launch {
            repository.setDefaultSessionDuration(seconds)
        }
    }

    fun completeBreathingSession(moodAfter: String) {
        viewModelScope.launch {
            val session = BreathingSessionEntity(
                moodBefore = sessionMoodBefore,
                moodAfter = moodAfter,
                durationSeconds = sessionDurationSeconds
            )
            repository.insertSession(session)
        }
    }

    fun deleteSession(id: Long) {
        viewModelScope.launch {
            repository.deleteSession(id)
        }
    }

    fun clearAllSessions() {
        viewModelScope.launch {
            repository.deleteAllSessions()
        }
    }

    fun testNotification() {
        ReminderScheduler.triggerTestNotification(getApplication())
    }

    private companion object {
        const val KEY_SESSION_MOOD_BEFORE = "session_mood_before"
        const val KEY_SESSION_DURATION_SECONDS = "session_duration_seconds"
    }
}
