package com.example.focusflow.feature_stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.focusflow.core.data.repository.FocusFlowRepository
import com.example.focusflow.core.util.DateUtils
import com.example.focusflow.feature_stats.domain.StatsCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class StatsViewModel(
    private val repository: FocusFlowRepository
) : ViewModel() {

    private val modeFilterFlow = MutableStateFlow(HistoryModeFilter.ALL)
    private val selectedBarIndexFlow = MutableStateFlow<Int?>(null)
    private val selectedHeatmapIndexFlow = MutableStateFlow<Int?>(null)
    private val isHistoryExpandedFlow = MutableStateFlow(false)

    private val _uiState = MutableStateFlow(StatsUiState())
    val uiState: StateFlow<StatsUiState> = _uiState.asStateFlow()

    init {
        val today = DateUtils.today()
        val startHeatmap = DateUtils.toIsoString(today.minusDays(83))
        val todayIso = DateUtils.toIsoString(today)

        val dataFlow = combine(
            repository.observeAllHabits(),
            repository.observeLogsBetween(startHeatmap, todayIso),
            repository.observeAllSessions()
        ) { habits, logs, sessions ->
            Triple(habits, logs, sessions)
        }

        val uiControlsFlow = combine(
            modeFilterFlow,
            selectedBarIndexFlow,
            selectedHeatmapIndexFlow,
            isHistoryExpandedFlow
        ) { modeFilter, barIndex, heatmapIndex, expanded ->
            UiControls(modeFilter, barIndex, heatmapIndex, expanded)
        }

        viewModelScope.launch {
            combine(dataFlow, uiControlsFlow) { (habits, logs, sessions), controls ->
                val analytics = StatsCalculator.computeAnalytics(
                    habits = habits,
                    logs = logs,
                    sessions = sessions,
                    today = DateUtils.today()
                )
                val matchedSessions = StatsCalculator.filterSessions(
                    sessions = sessions,
                    modeFilter = controls.modeFilter
                )
                val limit = if (controls.isHistoryExpanded) matchedSessions.size else DEFAULT_HISTORY_LIMIT

                StatsUiState(
                    todayFocusMinutes = analytics.todayFocusMinutes,
                    todayFocusSessions = analytics.todayFocusSessions,
                    weeklyFocusMinutes = analytics.weeklyFocusMinutes,
                    weeklyHabitCompletionPercent = analytics.weeklyHabitCompletionPercent,
                    todayHabitsCompleted = analytics.todayHabitsCompleted,
                    todayHabitsTotal = analytics.todayHabitsTotal,
                    weeklyBars = analytics.weeklyBars,
                    selectedBarIndex = controls.selectedBarIndex?.takeIf { it in analytics.weeklyBars.indices },
                    heatmapCells = analytics.heatmapCells,
                    selectedHeatmapIndex = controls.selectedHeatmapIndex?.takeIf { it in analytics.heatmapCells.indices },
                    modeFilter = controls.modeFilter,
                    totalMatchedSessions = matchedSessions.size,
                    visibleSessions = matchedSessions.take(limit),
                    isHistoryExpanded = controls.isHistoryExpanded
                )
            }.collect { newState ->
                _uiState.value = newState
            }
        }
    }

    fun selectBar(index: Int?) {
        selectedBarIndexFlow.value = if (selectedBarIndexFlow.value == index) null else index
    }

    fun selectHeatmapCell(index: Int?) {
        selectedHeatmapIndexFlow.value = if (selectedHeatmapIndexFlow.value == index) null else index
    }

    fun updateModeFilter(filter: HistoryModeFilter) {
        modeFilterFlow.value = filter
    }

    fun toggleHistoryExpanded() {
        isHistoryExpandedFlow.value = !isHistoryExpandedFlow.value
    }

    private data class UiControls(
        val modeFilter: HistoryModeFilter,
        val selectedBarIndex: Int?,
        val selectedHeatmapIndex: Int?,
        val isHistoryExpanded: Boolean
    )

    class Factory(private val repository: FocusFlowRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StatsViewModel(repository) as T
        }
    }

    companion object {
        const val DEFAULT_HISTORY_LIMIT = 10
    }
}
