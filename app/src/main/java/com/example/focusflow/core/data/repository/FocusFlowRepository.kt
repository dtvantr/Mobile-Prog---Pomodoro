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

    suspend fun getHabitById(habitId: Long): HabitEntity? = habitDao.getHabitById(habitId)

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
     * Seeds demo data when database has no habits yet. Returns true if data was seeded.
     */
    suspend fun seedDemoData(): Boolean {
        val existingHabits = habitDao.getAllHabitsOnce()
        if (existingHabits.isNotEmpty()) return false

        database.withTransaction {
            val h1 = habitDao.insertHabit(
                HabitEntity(
                    name = "Học Android & Kotlin",
                    description = "Thực hành Compose 45 phút mỗi ngày",
                    iconKey = "code",
                    colorHex = 0xFF4F46E5,
                    targetDaysMask = "1111110"
                )
            )
            val h2 = habitDao.insertHabit(
                HabitEntity(
                    name = "Đọc sách chuyên ngành",
                    description = "Ít nhất 20 trang trước khi ngủ",
                    iconKey = "book",
                    colorHex = 0xFF059669,
                    targetDaysMask = "1111111"
                )
            )
            val h3 = habitDao.insertHabit(
                HabitEntity(
                    name = "Uống đủ 2L nước",
                    description = "Giữ tập trung và sức khỏe",
                    iconKey = "water",
                    colorHex = 0xFF0284C7,
                    targetDaysMask = "1111111"
                )
            )

            val recentDays = DateUtils.lastNDays(14)
            recentDays.forEachIndexed { idx, day ->
                val iso = DateUtils.toIsoString(day)
                if (idx % 2 == 0 || idx >= 10) {
                    habitDao.insertLog(HabitLogEntity(habitId = h1, date = iso))
                }
                if (idx >= 8) {
                    habitDao.insertLog(HabitLogEntity(habitId = h2, date = iso))
                }
                if (idx % 3 != 0) {
                    habitDao.insertLog(HabitLogEntity(habitId = h3, date = iso))
                }
                if (idx >= 7) {
                    val count = (idx % 3) + 1
                    repeat(count) { sessionIndex ->
                        pomodoroDao.insertSession(
                            PomodoroSessionEntity(
                                habitId = if (sessionIndex % 2 == 0) h1 else h2,
                                mode = PomodoroMode.FOCUS.name,
                                durationMinutes = 25,
                                date = iso,
                                completedAt = System.currentTimeMillis() - ((14 - idx) * 86_400_000L) + sessionIndex * 10_000L
                            )
                        )
                    }
                }
            }
        }
        return true
    }
}
