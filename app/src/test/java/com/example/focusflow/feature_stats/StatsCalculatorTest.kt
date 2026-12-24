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
            PomodoroSessionEntity(id = 1L, habitId = null, mode = PomodoroMode.FOCUS.name, durationMinutes = 25, date = "2026-12-22"),
            PomodoroSessionEntity(id = 2L, habitId = null, mode = PomodoroMode.FOCUS.name, durationMinutes = 25, date = "2026-12-22"),
            PomodoroSessionEntity(id = 3L, habitId = null, mode = PomodoroMode.SHORT_BREAK.name, durationMinutes = 5, date = "2026-12-22"),
            PomodoroSessionEntity(id = 4L, habitId = null, mode = PomodoroMode.FOCUS.name, durationMinutes = 30, date = "2026-12-20")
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
    fun `filterSessions filters by mode correctly`() {
        val sessions = listOf(
            PomodoroSessionEntity(id = 1L, habitId = null, mode = PomodoroMode.FOCUS.name, durationMinutes = 25, date = "2026-12-22"),
            PomodoroSessionEntity(id = 2L, habitId = null, mode = PomodoroMode.FOCUS.name, durationMinutes = 25, date = "2026-12-22"),
            PomodoroSessionEntity(id = 3L, habitId = null, mode = PomodoroMode.SHORT_BREAK.name, durationMinutes = 5, date = "2026-12-22"),
            PomodoroSessionEntity(id = 4L, habitId = null, mode = PomodoroMode.LONG_BREAK.name, durationMinutes = 15, date = "2026-12-21")
        )

        val all = StatsCalculator.filterSessions(sessions, HistoryModeFilter.ALL)
        assertEquals(4, all.size)

        val focusOnly = StatsCalculator.filterSessions(sessions, HistoryModeFilter.FOCUS)
        assertEquals(2, focusOnly.size)

        val breakOnly = StatsCalculator.filterSessions(sessions, HistoryModeFilter.BREAK)
        assertEquals(2, breakOnly.size)
    }

    @Test
    fun `archived habits keep heatmap history while excluding from today active quota`() {
        val habits = listOf(
            HabitEntity(id = 1L, name = "Active Habit", isArchived = false),
            HabitEntity(id = 2L, name = "Completed Goal", isArchived = true)
        )
        val logs = listOf(
            HabitLogEntity(id = 1L, habitId = 1L, date = "2026-12-22"),
            HabitLogEntity(id = 2L, habitId = 2L, date = "2026-12-21"),
            HabitLogEntity(id = 3L, habitId = 2L, date = "2026-12-22")
        )

        val result = StatsCalculator.computeAnalytics(habits, logs, emptyList(), today)

        // Chỉ tiêu hôm nay chỉ tính thói quen đang hoạt động (1/1)
        assertEquals(1, result.todayHabitsTotal)
        assertEquals(1, result.todayHabitsCompleted)

        // Heatmap ngày hôm qua vẫn giữ dữ liệu của thói quen đã lưu trữ
        val yesterdayCell = result.heatmapCells[result.heatmapCells.lastIndex - 1]
        assertEquals(1, yesterdayCell.completedCount)
        assertEquals(2, yesterdayCell.totalHabits)
        assertEquals(0.5f, yesterdayCell.completionRatio, 0.001f)
    }
}
