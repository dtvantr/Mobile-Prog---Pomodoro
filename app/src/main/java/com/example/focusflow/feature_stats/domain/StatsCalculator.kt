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

        val activeHabits = habits.filter { !it.isArchived }
        val allHabitIds = habits.map { it.id }.toSet()
        val activeHabitIds = activeHabits.map { it.id }.toSet()

        val logsByDate = logs
            .filter { it.habitId in allHabitIds }
            .groupBy { it.date }

        val totalActiveHabits = activeHabits.size
        val todayCompleted = logsByDate[todayIso]
            ?.map { it.habitId }
            ?.filter { it in activeHabitIds }
            ?.distinct()
            ?.size ?: 0

        val weeklyCompletedActiveCount = last7Days.sumOf { date ->
            val iso = DateUtils.toIsoString(date)
            logsByDate[iso]?.map { it.habitId }?.filter { it in activeHabitIds }?.distinct()?.size ?: 0
        }
        val weeklyScheduledSlots = if (totalActiveHabits == 0) 0 else {
            last7Days.sumOf { date ->
                activeHabits.count { DateUtils.isScheduledForDay(it.targetDaysMask, date) }
            }
        }
        val weeklyCompletionPercent = if (weeklyScheduledSlots == 0) {
            0
        } else {
            ((weeklyCompletedActiveCount * 100f) / weeklyScheduledSlots).toInt().coerceIn(0, 100)
        }

        // Heatmap giữ cả dữ liệu lịch sử của những thói quen đã được lưu trữ (isArchived = true)
        val heatmapCells = DateUtils.lastNDays(84, today).map { date ->
            val iso = DateUtils.toIsoString(date)
            val doneIds = logsByDate[iso]?.map { it.habitId }?.distinct().orEmpty()
            val doneCount = doneIds.size
            val archivedDoneCount = doneIds.count { it !in activeHabitIds }
            val totalForDay = totalActiveHabits + archivedDoneCount
            val ratio = if (totalForDay == 0) 0f else (doneCount.toFloat() / totalForDay).coerceIn(0f, 1f)
            HeatmapCell(
                date = date,
                completedCount = doneCount,
                totalHabits = totalForDay,
                completionRatio = ratio
            )
        }

        return ComputedAnalytics(
            todayFocusMinutes = todaySessions.sumOf { it.durationMinutes },
            todayFocusSessions = todaySessions.size,
            weeklyFocusMinutes = weeklyBars.sumOf { it.minutes },
            weeklyHabitCompletionPercent = weeklyCompletionPercent,
            todayHabitsCompleted = todayCompleted,
            todayHabitsTotal = totalActiveHabits,
            weeklyBars = weeklyBars,
            heatmapCells = heatmapCells
        )
    }

    fun filterSessions(
        sessions: List<PomodoroSessionEntity>,
        modeFilter: HistoryModeFilter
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
            .map { session -> SessionHistoryItem(session = session) }
            .toList()
    }
}
