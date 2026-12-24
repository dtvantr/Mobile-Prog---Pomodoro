package com.example.focusflow.feature_stats

import com.example.focusflow.core.data.local.HabitEntity
import com.example.focusflow.core.data.local.HabitLogEntity
import com.example.focusflow.core.data.local.PomodoroMode
import com.example.focusflow.core.data.local.PomodoroSessionEntity
import com.example.focusflow.feature_stats.domain.StatsCalculator
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StatsCalculatorTest {

    private val today = LocalDate.of(2026, 12, 22)

    @Test
    fun `computeAnalytics calculates weekly bars, heatmap and completion percent`() {
        val habits = listOf(
            HabitEntity(id = 1L, name = "Code Kotlin", targetDaysMask = "1111111"),
            HabitEntity(id = 2L, name = "Doc sach", targetDaysMask = "1111111")
        )
        val logs = listOf(
            HabitLogEntity(id = 1L, habitId = 1L, date = "2026-12-22"),
            HabitLogEntity(id = 2L, habitId = 2L, date = "2026-12-22"),
            HabitLogEntity(id = 3L, habitId = 1L, date = "2026-12-21")
        )
        val sessions = listOf(
            PomodoroSessionEntity(id = 1L, habitId = 1L, mode = PomodoroMode.FOCUS.name, durationMinutes = 25, date = "2026-12-22"),
            PomodoroSessionEntity(id = 2L, habitId = null, mode = PomodoroMode.FOCUS.name, durationMinutes = 25, date = "2026-12-22"),
            PomodoroSessionEntity(id = 3L, habitId = 1L, mode = PomodoroMode.SHORT_BREAK.name, durationMinutes = 5, date = "2026-12-22"),
            PomodoroSessionEntity(id = 4L, habitId = 2L, mode = PomodoroMode.FOCUS.name, durationMinutes = 30, date = "2026-12-20")
        )

        val result = StatsCalculator.computeAnalytics(habits, logs, sessions, today)

        assertEquals(50, result.todayFocusMinutes)
        assertEquals(2, result.todayFocusSessions)
        assertEquals(80, result.weeklyFocusMinutes)
        assertEquals(2, result.todayHabitsCompleted)
        assertEquals(2, result.todayHabitsTotal)
        assertEquals(21, result.weeklyHabitCompletionPercent) // 3 / 14 = 21%
        assertEquals(7, result.weeklyBars.size)
        assertEquals(84, result.heatmapCells.size)
        assertEquals(1.0f, result.heatmapCells.last().completionRatio, 0.001f)
        assertEquals(0.5f, result.heatmapCells[result.heatmapCells.lastIndex - 1].completionRatio, 0.001f)
    }

    @Test
    fun `filterSessions filters by mode and habit correctly`() {
        val sessions = listOf(
            PomodoroSessionEntity(id = 1L, habitId = 1L, mode = PomodoroMode.FOCUS.name, durationMinutes = 25, date = "2026-12-22"),
            PomodoroSessionEntity(id = 2L, habitId = null, mode = PomodoroMode.FOCUS.name, durationMinutes = 25, date = "2026-12-22"),
            PomodoroSessionEntity(id = 3L, habitId = 1L, mode = PomodoroMode.SHORT_BREAK.name, durationMinutes = 5, date = "2026-12-22"),
            PomodoroSessionEntity(id = 4L, habitId = 2L, mode = PomodoroMode.LONG_BREAK.name, durationMinutes = 15, date = "2026-12-21")
        )
        val habitNames = mapOf(1L to "Code Kotlin", 2L to "Doc sach")

        val focusOnly = StatsCalculator.filterSessions(sessions, habitNames, HistoryModeFilter.FOCUS, null)
        assertEquals(2, focusOnly.size)

        val breakOnly = StatsCalculator.filterSessions(sessions, habitNames, HistoryModeFilter.BREAK, null)
        assertEquals(2, breakOnly.size)

        val freeOnly = StatsCalculator.filterSessions(
            sessions,
            habitNames,
            HistoryModeFilter.ALL,
            StatsCalculator.HABIT_FILTER_FREE
        )
        assertEquals(1, freeOnly.size)
        assertEquals(2L, freeOnly.first().session.id)

        val habit1Focus = StatsCalculator.filterSessions(sessions, habitNames, HistoryModeFilter.FOCUS, 1L)
        assertEquals(1, habit1Focus.size)
        assertEquals("Code Kotlin", habit1Focus.first().habitName)
    }
}
