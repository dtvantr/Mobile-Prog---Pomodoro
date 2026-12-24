package com.example.focusflow.core.data.repository

import androidx.room.withTransaction
import com.example.focusflow.core.data.local.AppDatabase
import com.example.focusflow.core.data.local.HabitEntity
import com.example.focusflow.core.data.local.HabitLogEntity
import com.example.focusflow.core.data.local.PomodoroMode
import com.example.focusflow.core.data.local.PomodoroSessionEntity
import com.example.focusflow.core.util.DateUtils
import kotlinx.coroutines.flow.Flow

class FocusFlowRepository(private val database: AppDatabase) {
    private val habitDao = database.habitDao()
    private val pomodoroDao = database.pomodoroDao()

    // --- Habits ---

    fun observeActiveHabits(): Flow<List<HabitEntity>> = habitDao.observeActiveHabits()

    fun observeAllHabits(): Flow<List<HabitEntity>> = habitDao.observeAllHabits()

    suspend fun getHabitById(habitId: Long): HabitEntity? = habitDao.getHabitById(habitId)

    suspend fun archiveHabit(habitId: Long) {
        habitDao.archiveHabitById(habitId)
    }

    suspend fun upsertHabit(habit: HabitEntity): Long {
        return if (habit.id == 0L) {
            habitDao.insertHabit(habit)
        } else {
            habitDao.updateHabit(habit)
            habit.id
        }
    }

    suspend fun deleteHabit(habit: HabitEntity) {
        habitDao.deleteHabit(habit)
    }

    // --- Habit Logs ---

    fun observeLogsForDate(date: String): Flow<List<HabitLogEntity>> =
        habitDao.observeLogsForDate(date)

    fun observeLogsBetween(startDate: String, endDate: String): Flow<List<HabitLogEntity>> =
        habitDao.observeLogsBetween(startDate, endDate)

    fun observeLogsForHabit(habitId: Long): Flow<List<HabitLogEntity>> =
        habitDao.observeLogsForHabit(habitId)

    /**
     * Toggles completion for [habitId] on [date]. Returns true if now completed.
     */
    suspend fun toggleHabitCompletion(habitId: Long, date: String = DateUtils.todayIso()): Boolean {
        val existing = habitDao.getLogForHabitAndDate(habitId, date)
        return if (existing != null) {
            habitDao.deleteLogByHabitAndDate(habitId, date)
            false
        } else {
            habitDao.insertLog(HabitLogEntity(habitId = habitId, date = date))
            true
        }
    }

    suspend fun markHabitCompleted(habitId: Long, date: String = DateUtils.todayIso()) {
        habitDao.insertLog(HabitLogEntity(habitId = habitId, date = date))
    }

    // --- Pomodoro Sessions ---

    fun observeAllSessions(): Flow<List<PomodoroSessionEntity>> =
        pomodoroDao.observeAllSessions()

    fun observeSessionsSince(startDate: String): Flow<List<PomodoroSessionEntity>> =
        pomodoroDao.observeSessionsSince(startDate)

    suspend fun recordPomodoroSession(
        habitId: Long?,
        mode: PomodoroMode,
        durationMinutes: Int,
        date: String = DateUtils.todayIso()
    ): Long {
        return pomodoroDao.insertSession(
            PomodoroSessionEntity(
                habitId = habitId,
                mode = mode.name,
                durationMinutes = durationMinutes,
                date = date
            )
        )
    }

    // --- Snapshot / Demo Helpers (Thành viên 3 sử dụng cho Backup & Demo) ---

    suspend fun getAllHabitsOnce(): List<HabitEntity> = habitDao.getAllHabitsOnce()

    suspend fun getAllLogsOnce(): List<HabitLogEntity> = habitDao.getAllLogsOnce()

    suspend fun getAllSessionsOnce(): List<PomodoroSessionEntity> = pomodoroDao.getAllSessionsOnce()

    suspend fun replaceAllData(
        habits: List<HabitEntity>,
        logs: List<HabitLogEntity>,
        sessions: List<PomodoroSessionEntity>
    ) {
        database.withTransaction {
            pomodoroDao.clearAllSessions()
            habitDao.clearAllHabits()
            habits.forEach { habitDao.insertHabit(it) }
            logs.forEach { habitDao.insertLog(it) }
            sessions.forEach { pomodoroDao.insertSession(it) }
        }
    }

    suspend fun clearAllData() {
        database.withTransaction {
            pomodoroDao.clearAllSessions()
            habitDao.clearAllHabits()
        }
    }

    /**
     * Seeds demo data when database has no habits or sessions yet. Returns true if data was seeded.
     */
    suspend fun seedDemoData(): Boolean {
        val existingHabits = habitDao.getAllHabitsOnce()
        val existingSessions = pomodoroDao.getAllSessionsOnce()
        if (existingHabits.isNotEmpty() || existingSessions.isNotEmpty()) return false

        val dataset = DemoDataBuilder.build()
        database.withTransaction {
            val insertedIds = dataset.habits.map { habitDao.insertHabit(it) }
            dataset.logs.forEach { logSpec ->
                val habitId = insertedIds.getOrNull(logSpec.habitIndex) ?: return@forEach
                habitDao.insertLog(
                    HabitLogEntity(
                        habitId = habitId,
                        date = logSpec.date,
                        completedAt = logSpec.completedAt
                    )
                )
            }
            dataset.sessions.forEach { sessionSpec ->
                val habitId = sessionSpec.habitIndex?.let { insertedIds.getOrNull(it) }
                pomodoroDao.insertSession(
                    PomodoroSessionEntity(
                        habitId = habitId,
                        mode = sessionSpec.mode.name,
                        durationMinutes = sessionSpec.durationMinutes,
                        date = sessionSpec.date,
                        completedAt = sessionSpec.completedAt
                    )
                )
            }
        }
        return true
    }
}
