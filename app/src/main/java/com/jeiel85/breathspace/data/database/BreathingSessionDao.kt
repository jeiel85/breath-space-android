package com.jeiel85.breathspace.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BreathingSessionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: BreathingSessionEntity): Long

    @Query("UPDATE breathing_sessions SET moodAfter = :mood WHERE id = :id")
    suspend fun setMoodAfter(id: Long, mood: String)

    @Query("SELECT * FROM breathing_sessions ORDER BY timestamp DESC")
    fun getAllSessionsFlow(): Flow<List<BreathingSessionEntity>>

    @Query("SELECT * FROM breathing_sessions WHERE timestamp >= :sinceTimestamp ORDER BY timestamp DESC")
    fun getSessionsSinceFlow(sinceTimestamp: Long): Flow<List<BreathingSessionEntity>>

    @Query("SELECT COUNT(*) FROM breathing_sessions")
    fun getTotalSessionsCountFlow(): Flow<Int>

    @Query("SELECT SUM(durationSeconds) FROM breathing_sessions")
    fun getTotalDurationFlow(): Flow<Int?>

    @Query("DELETE FROM breathing_sessions WHERE id = :id")
    suspend fun deleteSession(id: Long)

    @Query("DELETE FROM breathing_sessions")
    suspend fun deleteAllSessions()
}
