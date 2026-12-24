package com.example.focusflow.core.data.repository

import com.example.focusflow.core.data.local.HabitLogEntity
import com.example.focusflow.core.data.local.PomodoroMode
import com.example.focusflow.core.data.local.PomodoroSessionEntity
import com.example.focusflow.core.util.DateUtils
import com.example.focusflow.feature_stats.domain.StatsCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DemoDataBuilderTest {

    @Test
    fun `demo dataset produces rich stats and valid focus and break sessions`() {
        val today = LocalDate.of(2026, 12, 24)
        val dataset = DemoDataBuilder.build(today = today)

        assertEquals(4, dataset.habits.size)
        assertTrue(dataset.habits.all { it.name.isNotBlank() && it.targetDaysMask.length == 7 })
        assertTrue(dataset.logs.size > 100)
        assertTrue(dataset.logs.all { runCatching { DateUtils.parseIsoDate(it.date) }.isSuccess })
        assertTrue(dataset.sessions.any { it.mode == PomodoroMode.FOCUS })
        assertTrue(dataset.sessions.any { it.mode == PomodoroMode.SHORT_BREAK })
        assertTrue(dataset.sessions.any { it.mode == PomodoroMode.LONG_BREAK })
        assertTrue(dataset.sessions.all { it.habitIndex == null })

        val habitsWithIds = dataset.habits.mapIndexed { idx, habit -> habit.copy(id = (idx + 1).toLong()) }
        val logEntities = dataset.logs.mapIndexed { idx, spec ->
            HabitLogEntity(
                id = (idx + 1).toLong(),
                habitId = (spec.habitIndex + 1).toLong(),
                date = spec.date,
                completedAt = spec.completedAt
            )
        }
        val sessionEntities = dataset.sessions.mapIndexed { idx, spec ->
            PomodoroSessionEntity(
                id = (idx + 1).toLong(),
                habitId = null,
                mode = spec.mode.name,
                durationMinutes = spec.durationMinutes,
                date = spec.date,
                completedAt = spec.completedAt
            )
        }

        val analytics = StatsCalculator.computeAnalytics(
            habits = habitsWithIds,
            logs = logEntities,
            sessions = sessionEntities,
            today = today
        )
        assertEquals(50, analytics.todayFocusMinutes)
        assertEquals(2, analytics.todayFocusSessions)
        assertEquals(425, analytics.weeklyFocusMinutes)
        assertEquals(2, analytics.todayHabitsCompleted)
        assertEquals(4, analytics.todayHabitsTotal)
        assertTrue(analytics.weeklyBars.all { it.minutes > 0 })
        assertTrue(analytics.heatmapCells.any { it.completionRatio > 0f })
        assertTrue(analytics.heatmapCells.any { it.completionRatio >= 0.75f })
    }
}
