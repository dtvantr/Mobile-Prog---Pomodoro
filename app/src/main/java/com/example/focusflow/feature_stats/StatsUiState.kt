package com.example.focusflow.feature_stats

import com.example.focusflow.core.data.local.PomodoroSessionEntity
import java.time.LocalDate

data class DailyFocusBar(
    val date: LocalDate,
    val label: String,
    val minutes: Int,
    val sessionCount: Int
)

data class HeatmapCell(
    val date: LocalDate,
    val completionRatio: Float
)

data class SessionHistoryItem(
    val session: PomodoroSessionEntity,
    val habitName: String?
)

data class StatsUiState(
    val todayFocusMinutes: Int = 0,
    val todayFocusSessions: Int = 0,
    val weeklyFocusMinutes: Int = 0,
    val todayHabitsCompleted: Int = 0,
    val todayHabitsTotal: Int = 0,
    val weeklyBars: List<DailyFocusBar> = emptyList(),
    val heatmapCells: List<HeatmapCell> = emptyList(),
    val recentSessions: List<SessionHistoryItem> = emptyList()
)
