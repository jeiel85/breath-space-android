package com.jeiel85.breathspace.data.repository

import com.jeiel85.breathspace.data.database.BreathingSessionDao
import com.jeiel85.breathspace.data.database.BreathingSessionEntity
import com.jeiel85.breathspace.data.database.UserPreferencesDao
import com.jeiel85.breathspace.data.database.UserPreferencesEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Calendar

class BreathRepository(
    private val userPreferencesDao: UserPreferencesDao,
    private val breathingSessionDao: BreathingSessionDao
) {
    // Preferences Flow, guaranteeing a non-null object
    val userPreferencesFlow: Flow<UserPreferencesEntity> = userPreferencesDao.getUserPreferencesFlow()
        .map { it ?: UserPreferencesEntity() }

    suspend fun getUserPreferences(): UserPreferencesEntity {
        return userPreferencesDao.getUserPreferences() ?: UserPreferencesEntity()
    }

    suspend fun saveUserPreferences(preferences: UserPreferencesEntity) {
        userPreferencesDao.saveUserPreferences(preferences)
    }

    // The preferences live in one row that is read, copied and written back. Two updates running at the
    // same time (finishing onboarding while the reminder defaults are saved) would each start from the
    // same old row and the later write would undo the earlier one, so updates go through one lock.
    private val preferencesMutex = Mutex()

    private suspend fun updatePreferences(transform: (UserPreferencesEntity) -> UserPreferencesEntity) {
        preferencesMutex.withLock {
            saveUserPreferences(transform(getUserPreferences()))
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        updatePreferences { it.copy(isOnboardingCompleted = completed) }
    }

    suspend fun setNotificationSettings(enabled: Boolean, hour: Int, minute: Int, frequency: Int) {
        updatePreferences {
            it.copy(
                isNotificationEnabled = enabled,
                notificationHour = hour,
                notificationMinute = minute,
                notificationFrequency = frequency
            )
        }
    }

    suspend fun setDefaultSessionDuration(seconds: Int) {
        updatePreferences { it.copy(defaultSessionDuration = seconds) }
    }

    // Sessions flow
    val allSessionsFlow: Flow<List<BreathingSessionEntity>> = breathingSessionDao.getAllSessionsFlow()

    // Filter today's sessions reactively
    val todaySessionsFlow: Flow<List<BreathingSessionEntity>> = allSessionsFlow.map { sessions ->
        val todayStart = getStartOfToday()
        sessions.filter { it.timestamp >= todayStart }
    }

    val totalCompletedSessionsCountFlow: Flow<Int> = breathingSessionDao.getTotalSessionsCountFlow()

    val totalBreathingDurationFlow: Flow<Int> = breathingSessionDao.getTotalDurationFlow()
        .map { it ?: 0 }

    /** Returns the id of the stored row, so the mood picked afterwards can be added to it. */
    suspend fun insertSession(session: BreathingSessionEntity): Long = breathingSessionDao.insertSession(session)

    suspend fun setMoodAfter(id: Long, mood: String) = breathingSessionDao.setMoodAfter(id, mood)

    suspend fun deleteSession(id: Long) {
        breathingSessionDao.deleteSession(id)
    }

    suspend fun deleteAllSessions() {
        breathingSessionDao.deleteAllSessions()
    }

    private fun getStartOfToday(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
