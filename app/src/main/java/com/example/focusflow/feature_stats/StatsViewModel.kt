package com.example.focusflow.feature_stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.focusflow.core.data.local.PomodoroMode
import com.example.focusflow.core.data.repository.FocusFlowRepository
import com.example.focusflow.core.util.DateUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Thành viên 3 phụ trách module Stats & Analytics.
 *
 * TODO (TV3 - Nâng cao):
 * - Thêm bộ lọc theo thói quen / chế độ cho danh sách lịch sử phiên tập trung.
 * - Thêm tương tác chạm vào từng cột biểu đồ hoặc ô Heatmap để xem thông tin chi tiết.
 */
class StatsViewModel(
    private val repository: FocusFlowRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(StatsUiState())
    val uiState: StateFlow<StatsUiState> = _uiState.asStateFlow()

    init {
        val today = DateUtils.today()
        val startHeatmap = DateUtils.toIsoString(today.minusDays(83))
        val todayIso = DateUtils.toIsoString(today)

        viewModelScope.launch {
            combine(
                repository.observeActiveHabits(),
                repository.observeLogsBetween(startHeatmap, todayIso),
                repository.observeAllSessions()
            ) { habits, logs, sessions ->
                val habitNameById = habits.associate { it.id to it.name }
                val focusSessions = sessions.filter { it.mode == PomodoroMode.FOCUS.name }

                val todaySessions = focusSessions.filter { it.date == todayIso }
                val last7Days = DateUtils.lastNDays(7, today)
                val sessionsByDate = focusSessions.groupBy { it.date }

                val weeklyBars = last7Days.map { date ->
                    val iso = DateUtils.toIsoString(date)
                    val list = sessionsByDate[iso].orEmpty()
                    DailyFocusBar(
                        date = date,
                        label = DateUtils.formatDayOfWeekVi(date),
                        minutes = list.sumOf { it.durationMinutes },
                        sessionCount = list.size
                    )
                }

                val logsByDate = logs.groupBy { it.date }
                val totalHabits = habits.size
                val todayCompleted = logsByDate[todayIso]?.map { it.habitId }?.distinct()?.size ?: 0

                val heatmapCells = DateUtils.lastNDays(84, today).map { date ->
                    val iso = DateUtils.toIsoString(date)
                    val doneCount = logsByDate[iso]?.map { it.habitId }?.distinct()?.size ?: 0
                    val ratio = if (totalHabits == 0) 0f else (doneCount.toFloat() / totalHabits).coerceIn(0f, 1f)
                    HeatmapCell(date = date, completionRatio = ratio)
                }

                StatsUiState(
                    todayFocusMinutes = todaySessions.sumOf { it.durationMinutes },
                    todayFocusSessions = todaySessions.size,
                    weeklyFocusMinutes = weeklyBars.sumOf { it.minutes },
                    todayHabitsCompleted = todayCompleted,
                    todayHabitsTotal = totalHabits,
                    weeklyBars = weeklyBars,
                    heatmapCells = heatmapCells,
                    recentSessions = sessions.take(20).map { s ->
                        SessionHistoryItem(
                            session = s,
                            habitName = s.habitId?.let { habitNameById[it] }
                        )
                    }
                )
            }.collect { newState ->
                _uiState.value = newState
            }
        }
    }

    class Factory(private val repository: FocusFlowRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StatsViewModel(repository) as T
        }
    }
}
