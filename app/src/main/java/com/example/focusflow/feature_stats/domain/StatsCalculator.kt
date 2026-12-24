package com.example.focusflow.feature_stats.domain

import com.example.focusflow.core.data.local.HabitEntity
import com.example.focusflow.core.data.local.HabitLogEntity
import com.example.focusflow.core.data.local.PomodoroMode
import com.example.focusflow.core.data.local.PomodoroSessionEntity
import com.example.focusflow.core.util.DateUtils
import com.example.focusflow.feature_stats.DailyFocusBar
import com.example.focusflow.feature_stats.HeatmapCell
import com.example.focusflow.feature_stats.HistoryModeFilter
import com.example.focusflow.feature_stats.SessionHistoryItem
import java.time.LocalDate

data class ComputedAnalytics(
    val todayFocusMinutes: Int,
    val todayFocusSessions: Int,
    val weeklyFocusMinutes: Int,
    val weeklyHabitCompletionPercent: Int,
    val todayHabitsCompleted: Int,
    val todayHabitsTotal: Int,
    val weeklyBars: List<DailyFocusBar>,
    val heatmapCells: List<HeatmapCell>
)

/**
 * Pure-Kotlin analytics helper for Member 3 (Stats & Analytics).
 */
object StatsCalculator {

    const val HABIT_FILTER_FREE = -1L

    fun computeAnalytics(
        habits: List<HabitEntity>,
        logs: List<HabitLogEntity>,
        sessions: List<PomodoroSessionEntity>,
        today: LocalDate = DateUtils.today()
    ): ComputedAnalytics {
        val todayIso = DateUtils.toIsoString(today)
        val focusSessions = sessions.filter { it.mode == PomodoroMode.FOCUS.name }
        val todaySessions = focusSessions.filter { it.date == todayIso }

        val last7Days = DateUtils.lastNDays(7, today)
        val sessionsByDate = focusSessions.groupBy { it.date }
        val weeklyBars = last7Days.map { date ->
            val iso = DateUtils.toIsoString(date)
            val daySessions = sessionsByDate[iso].orEmpty()
            DailyFocusBar(
                date = date,
                label = DateUtils.formatDayOfWeekVi(date),
                shortDate = DateUtils.formatShortDate(date),
                minutes = daySessions.sumOf { it.durationMinutes },
                sessionCount = daySessions.size
            )
        }

        val activeHabitIds = habits.map { it.id }.toSet()
        val logsByDate = logs
            .filter { it.habitId in activeHabitIds }
            .groupBy { it.date }

        val totalHabits = habits.size
        val todayCompleted = logsByDate[todayIso]?.map { it.habitId }?.distinct()?.size ?: 0

        val weeklyCompletedCount = last7Days.sumOf { date ->
            val iso = DateUtils.toIsoString(date)
            logsByDate[iso]?.map { it.habitId }?.distinct()?.size ?: 0
        }
        val weeklyScheduledSlots = if (totalHabits == 0) 0 else {
            last7Days.sumOf { date ->
                habits.count { DateUtils.isScheduledForDay(it.targetDaysMask, date) }
            }
        }
        val weeklyCompletionPercent = if (weeklyScheduledSlots == 0) {
            0
        } else {
            ((weeklyCompletedCount * 100f) / weeklyScheduledSlots).toInt().coerceIn(0, 100)
        }

        val heatmapCells = DateUtils.lastNDays(84, today).map { date ->
            val iso = DateUtils.toIsoString(date)
            val doneCount = logsByDate[iso]?.map { it.habitId }?.distinct()?.size ?: 0
            val ratio = if (totalHabits == 0) 0f else (doneCount.toFloat() / totalHabits).coerceIn(0f, 1f)
            HeatmapCell(
                date = date,
                completedCount = doneCount,
                totalHabits = totalHabits,
                completionRatio = ratio
            )
        }

        return ComputedAnalytics(
            todayFocusMinutes = todaySessions.sumOf { it.durationMinutes },
            todayFocusSessions = todaySessions.size,
            weeklyFocusMinutes = weeklyBars.sumOf { it.minutes },
            weeklyHabitCompletionPercent = weeklyCompletionPercent,
            todayHabitsCompleted = todayCompleted,
            todayHabitsTotal = totalHabits,
            weeklyBars = weeklyBars,
            heatmapCells = heatmapCells
        )
    }

    fun filterSessions(
        sessions: List<PomodoroSessionEntity>,
        habitNameById: Map<Long, String>,
        modeFilter: HistoryModeFilter,
        habitFilterId: Long?
    ): List<SessionHistoryItem> {
        return sessions
            .asSequence()
            .filter { session ->
                when (modeFilter) {
                    HistoryModeFilter.ALL -> true
                    HistoryModeFilter.FOCUS -> session.mode == PomodoroMode.FOCUS.name
                    HistoryModeFilter.BREAK -> session.mode == PomodoroMode.SHORT_BREAK.name ||
                        session.mode == PomodoroMode.LONG_BREAK.name
                }
            }
            .filter { session ->
                when (habitFilterId) {
                    null -> true
                    HABIT_FILTER_FREE -> session.habitId == null
                    else -> session.habitId == habitFilterId
                }
            }
            .map { session ->
                SessionHistoryItem(
                    session = session,
                    habitName = session.habitId?.let { habitNameById[it] }
                )
            }
            .toList()
    }
}
