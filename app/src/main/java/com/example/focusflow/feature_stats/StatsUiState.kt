package com.example.focusflow.feature_stats

import com.example.focusflow.core.data.local.HabitEntity
import com.example.focusflow.core.data.local.PomodoroSessionEntity
import java.time.LocalDate

enum class HistoryModeFilter(val labelVi: String) {
    ALL("Tất cả"),
    FOCUS("Tập trung"),
    BREAK("Nghỉ ngơi")
}

data class DailyFocusBar(
    val date: LocalDate,
    val label: String,
    val shortDate: String,
    val minutes: Int,
    val sessionCount: Int
)

data class HeatmapCell(
    val date: LocalDate,
    val completedCount: Int,
    val totalHabits: Int,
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
    val weeklyHabitCompletionPercent: Int = 0,
    val todayHabitsCompleted: Int = 0,
    val todayHabitsTotal: Int = 0,
    val weeklyBars: List<DailyFocusBar> = emptyList(),
    val selectedBarIndex: Int? = null,
    val heatmapCells: List<HeatmapCell> = emptyList(),
    val selectedHeatmapIndex: Int? = null,
    val availableHabits: List<HabitEntity> = emptyList(),
    val modeFilter: HistoryModeFilter = HistoryModeFilter.ALL,
    val selectedHabitFilterId: Long? = null,
    val totalMatchedSessions: Int = 0,
    val visibleSessions: List<SessionHistoryItem> = emptyList(),
    val isHistoryExpanded: Boolean = false
)
