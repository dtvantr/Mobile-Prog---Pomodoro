package com.example.focusflow.feature_habits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.focusflow.core.data.local.HabitEntity
import com.example.focusflow.core.data.repository.FocusFlowRepository
import com.example.focusflow.core.util.DateUtils
import com.example.focusflow.feature_habits.domain.StreakCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Thành viên 2 phụ trách module Habits.
 *
 * TODO (TV2 - Nâng cao):
 * - Gọi AlarmManager lập lịch/hủy lịch nhắc nhở khi isReminderEnabled thay đổi trong saveHabit() / deleteHabit().
 */
class HabitsViewModel(
    private val repository: FocusFlowRepository
) : ViewModel() {

    private val selectedDateFlow = MutableStateFlow(DateUtils.today())
    private val searchQueryFlow = MutableStateFlow("")
    private val filterFlow = MutableStateFlow(HabitFilter.ALL)

    private val _uiState = MutableStateFlow(HabitsUiState())
    val uiState: StateFlow<HabitsUiState> = _uiState.asStateFlow()

    init {
        val today = DateUtils.today()
        val sixtyDaysAgo = DateUtils.toIsoString(today.minusDays(60))
        val todayIso = DateUtils.toIsoString(today)

        viewModelScope.launch {
            combine(
                repository.observeActiveHabits(),
                repository.observeLogsBetween(sixtyDaysAgo, todayIso),
                selectedDateFlow,
                searchQueryFlow,
                filterFlow
            ) { habits, logs, selectedDate, query, filter ->
                val selectedIso = DateUtils.toIsoString(selectedDate)
                val logsByHabit = logs.groupBy { it.habitId }

                val filtered = habits
                    .filter { habit ->
                        query.isBlank() || habit.name.contains(query, ignoreCase = true)
                    }
                    .map { habit ->
                        val datesSet = logsByHabit[habit.id]?.map { it.date }?.toSet().orEmpty()
                        val streak = StreakCalculator.calculate(
                            completedIsoDates = datesSet,
                            targetDaysMask = habit.targetDaysMask,
                            today = today
                        )
                        HabitItemUi(
                            habit = habit,
                            isCompletedOnSelectedDate = datesSet.contains(selectedIso),
                            currentStreak = streak.currentStreak,
                            bestStreak = streak.bestStreak
                        )
                    }
                    .filter { item ->
                        when (filter) {
                            HabitFilter.ALL -> true
                            HabitFilter.PENDING -> !item.isCompletedOnSelectedDate
                            HabitFilter.DONE -> item.isCompletedOnSelectedDate
                        }
                    }

                HabitsUiState(
                    selectedDate = selectedDate,
                    weekDates = DateUtils.lastNDays(7, today),
                    searchQuery = query,
                    filter = filter,
                    items = filtered
                )
            }.collect { newState ->
                _uiState.value = newState
            }
        }
    }

    fun selectDate(date: LocalDate) {
        selectedDateFlow.value = date
    }

    fun updateSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun updateFilter(filter: HabitFilter) {
        filterFlow.value = filter
    }

    fun toggleHabitCompletion(habitId: Long) {
        val dateIso = DateUtils.toIsoString(_uiState.value.selectedDate)
        viewModelScope.launch {
            repository.toggleHabitCompletion(habitId, dateIso)
        }
    }

    fun saveHabit(
        existing: HabitEntity?,
        name: String,
        description: String,
        colorHex: Long,
        targetDaysMask: String
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return

        viewModelScope.launch {
            val entity = existing?.copy(
                name = trimmed,
                description = description.trim(),
                colorHex = colorHex,
                targetDaysMask = targetDaysMask
            ) ?: HabitEntity(
                name = trimmed,
                description = description.trim(),
                colorHex = colorHex,
                targetDaysMask = targetDaysMask
            )
            repository.upsertHabit(entity)
        }
    }

    fun deleteHabit(habit: HabitEntity) {
        viewModelScope.launch {
            repository.deleteHabit(habit)
        }
    }

    class Factory(private val repository: FocusFlowRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HabitsViewModel(repository) as T
        }
    }
}
