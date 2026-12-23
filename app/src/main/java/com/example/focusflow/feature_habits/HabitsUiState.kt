package com.example.focusflow.feature_habits

import com.example.focusflow.core.data.local.HabitEntity
import com.example.focusflow.core.util.DateUtils
import java.time.LocalDate

enum class HabitFilter(val labelVi: String) {
    ALL("Tất cả"),
    PENDING("Chưa xong"),
    DONE("Đã xong")
}

data class HabitItemUi(
    val habit: HabitEntity,
    val isCompletedOnSelectedDate: Boolean,
    val currentStreak: Int,
    val bestStreak: Int,
    val completedIsoDates: Set<String> = emptySet()
)

data class HabitsUiState(
    val selectedDate: LocalDate = DateUtils.today(),
    val weekDates: List<LocalDate> = DateUtils.lastNDays(7),
    val searchQuery: String = "",
    val filter: HabitFilter = HabitFilter.ALL,
    val items: List<HabitItemUi> = emptyList(),
    val hasAnyHabit: Boolean = false
)
