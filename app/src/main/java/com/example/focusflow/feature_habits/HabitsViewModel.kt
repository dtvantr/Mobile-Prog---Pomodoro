package com.example.focusflow.feature_habits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.focusflow.core.data.local.HabitEntity
import com.example.focusflow.core.data.repository.FocusFlowRepository
import com.example.focusflow.core.util.DateUtils
import com.example.focusflow.feature_habits.domain.HabitStatsCalculator
import com.example.focusflow.feature_habits.domain.StreakCalculator
import com.example.focusflow.feature_habits.reminder.HabitReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Thành viên 2 phụ trách module Habits.
 * Lập lịch / hủy lịch nhắc nhở qua [HabitReminderScheduler] trong saveHabit() / deleteHabit().
 */
class HabitsViewModel(
    private val repository: FocusFlowRepository,
    private val reminderScheduler: HabitReminderScheduler
) : ViewModel() {

    private val selectedDateFlow = MutableStateFlow(DateUtils.today())
    private val searchQueryFlow = MutableStateFlow("")
    private val filterFlow = MutableStateFlow(HabitFilter.ALL)

    private val _uiState = MutableStateFlow(HabitsUiState())
    val uiState: StateFlow<HabitsUiState> = _uiState.asStateFlow()

    init {
        val today = DateUtils.today()
        // Lấy toàn bộ lịch sử để Best Streak không bị giới hạn trong N ngày gần nhất
        val historyStart = "1970-01-01"
        val todayIso = DateUtils.toIsoString(today)

        // Đặt lại lịch nhắc cho mọi thói quen khi mở màn hình: phục hồi alarm sau khi
        // khởi động lại máy, Import JSON hoặc Nạp dữ liệu Demo.
        viewModelScope.launch {
            repository.getAllHabitsOnce().forEach { reminderScheduler.schedule(it) }
        }

        viewModelScope.launch {
            combine(
                repository.observeActiveHabits(),
                repository.observeLogsBetween(historyStart, todayIso),
                selectedDateFlow,
                searchQueryFlow,
                filterFlow
            ) { habits, logs, selectedDate, query, filter ->
                val selectedIso = DateUtils.toIsoString(selectedDate)
                val logsByHabit = logs.groupBy { it.habitId }

                val filtered = habits
                    .map { habit ->
                        habit to logsByHabit[habit.id]?.map { it.date }?.toSet().orEmpty()
                    }
                    // Chỉ hiện thói quen vào ngày mục tiêu, tính từ ngày tạo trở đi (ngày tạo vẫn được tính).
                    // Ngày bắt đầu = ngày tạo, hoặc ngày tick sớm nhất nếu sớm hơn (vd. dữ liệu Demo/Import).
                    // Ngoại lệ: ngày nào đã có tick thì vẫn hiện để có thể bỏ tick.
                    .filter { (habit, datesSet) ->
                        val createdOn = Instant.ofEpochMilli(habit.createdAt)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                        val trackingStart = HabitStatsCalculator.trackingStart(createdOn, datesSet)
                        val isActiveOnDate = !selectedDate.isBefore(trackingStart) &&
                            DateUtils.isScheduledForDay(habit.targetDaysMask, selectedDate)
                        isActiveOnDate || datesSet.contains(selectedIso)
                    }
                    .filter { (habit, _) ->
                        query.isBlank() || habit.name.contains(query, ignoreCase = true)
                    }
                    .map { (habit, datesSet) ->
                        val streak = StreakCalculator.calculate(
                            completedIsoDates = datesSet,
                            targetDaysMask = habit.targetDaysMask,
                            today = today
                        )
                        HabitItemUi(
                            habit = habit,
                            isCompletedOnSelectedDate = datesSet.contains(selectedIso),
                            currentStreak = streak.currentStreak,
                            bestStreak = streak.bestStreak,
                            completedIsoDates = datesSet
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
                    items = filtered,
                    hasAnyHabit = habits.isNotEmpty()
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
        val selectedDate = _uiState.value.selectedDate
        if (selectedDate.isAfter(DateUtils.today())) return // Không tick trước ngày tương lai
        val dateIso = DateUtils.toIsoString(selectedDate)
        viewModelScope.launch {
            repository.toggleHabitCompletion(habitId, dateIso)
        }
    }

    fun saveHabit(
        existing: HabitEntity?,
        name: String,
        description: String,
        colorHex: Long,
        targetDaysMask: String,
        reminderEnabled: Boolean,
        reminderHour: Int,
        reminderMinute: Int
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        // Chặn tạo mới khi đang xem ngày quá khứ (sửa thói quen cũ vẫn được phép)
        if (existing == null && _uiState.value.selectedDate.isBefore(DateUtils.today())) return

        viewModelScope.launch {
            val entity = existing?.copy(
                name = trimmed,
                description = description.trim(),
                colorHex = colorHex,
                targetDaysMask = targetDaysMask,
                isReminderEnabled = reminderEnabled,
                reminderHour = reminderHour,
                reminderMinute = reminderMinute
            ) ?: HabitEntity(
                name = trimmed,
                description = description.trim(),
                colorHex = colorHex,
                targetDaysMask = targetDaysMask,
                isReminderEnabled = reminderEnabled,
                reminderHour = reminderHour,
                reminderMinute = reminderMinute
            )
            val id = repository.upsertHabit(entity)
            reminderScheduler.schedule(entity.copy(id = id))
        }
    }

    fun archiveHabit(habit: HabitEntity) {
        reminderScheduler.cancel(habit.id)
        viewModelScope.launch {
            repository.archiveHabit(habit.id)
        }
    }

    fun deleteHabit(habit: HabitEntity) {
        reminderScheduler.cancel(habit.id)
        viewModelScope.launch {
            repository.deleteHabit(habit)
        }
    }

    fun canScheduleExactAlarms(): Boolean = reminderScheduler.canScheduleExactAlarms()

    class Factory(
        private val repository: FocusFlowRepository,
        private val reminderScheduler: HabitReminderScheduler
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HabitsViewModel(repository, reminderScheduler) as T
        }
    }
}
