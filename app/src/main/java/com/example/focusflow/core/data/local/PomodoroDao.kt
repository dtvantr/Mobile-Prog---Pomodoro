package com.example.focusflow.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PomodoroDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: PomodoroSessionEntity): Long

    @Query("SELECT * FROM pomodoro_sessions ORDER BY completedAt DESC")
    fun observeAllSessions(): Flow<List<PomodoroSessionEntity>>

    @Query("SELECT * FROM pomodoro_sessions WHERE date >= :startDate ORDER BY completedAt DESC")
    fun observeSessionsSince(startDate: String): Flow<List<PomodoroSessionEntity>>

    @Query("SELECT * FROM pomodoro_sessions ORDER BY completedAt ASC")
    suspend fun getAllSessionsOnce(): List<PomodoroSessionEntity>

    @Query("DELETE FROM pomodoro_sessions")
    suspend fun clearAllSessions()
}
