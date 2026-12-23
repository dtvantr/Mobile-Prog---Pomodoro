package com.example.focusflow.feature_habits.domain

import com.example.focusflow.core.util.DateUtils
import java.time.LocalDate

/** Trạng thái 1 ô trong lịch chi tiết thói quen. */
enum class HabitDayStatus {
    DONE,        // Đã tick
    MISSED,      // Ngày mục tiêu đã qua mà chưa tick
    PENDING,     // Hôm nay là ngày mục tiêu, chưa tick (vẫn còn thời gian)
    OFF,         // Ngày nghỉ (không nằm trong targetDaysMask)
    INACTIVE     // Ngoài khoảng thời gian (trước khi bắt đầu theo dõi hoặc ở tương lai)
}

data class HabitPeriodStats(
    val scheduledDays: Int,
    val completedScheduledDays: Int,
    val totalCompletions: Int
) {
    /** Tỉ lệ hoàn thành 0f..1f trên các ngày mục tiêu. */
    val completionRate: Float
        get() = if (scheduledDays == 0) 0f else completedScheduledDays.toFloat() / scheduledDays
}

/**
 * Thống kê cho màn chi tiết thói quen.
 * Quy tắc giống StreakCalculator: chỉ ngày mục tiêu được tính, hôm nay chưa tick thì chưa tính là trượt.
 */
object HabitStatsCalculator {

    /**
     * Trạng thái của [date]. [trackingStart] là ngày bắt đầu theo dõi
     * (ngày tạo thói quen, hoặc ngày tick sớm nhất nếu sớm hơn).
     */
    fun dayStatus(
        date: LocalDate,
        completedIsoDates: Set<String>,
        targetDaysMask: String,
        trackingStart: LocalDate,
        today: LocalDate = DateUtils.today()
    ): HabitDayStatus {
        if (date.isAfter(today) || date.isBefore(trackingStart)) return HabitDayStatus.INACTIVE
        if (DateUtils.toIsoString(date) in completedIsoDates) return HabitDayStatus.DONE
        if (!DateUtils.isScheduledForDay(targetDaysMask, date)) return HabitDayStatus.OFF
        return if (date == today) HabitDayStatus.PENDING else HabitDayStatus.MISSED
    }

    /** Thống kê trong [days] ngày gần nhất tính đến hôm nay. */
    fun lastNDays(
        completedIsoDates: Set<String>,
        targetDaysMask: String,
        trackingStart: LocalDate,
        days: Int = 30,
        today: LocalDate = DateUtils.today()
    ): HabitPeriodStats {
        var scheduled = 0
        var completedScheduled = 0
        var total = 0
        for (offset in 0 until days) {
            val date = today.minusDays(offset.toLong())
            val isScheduled = DateUtils.isScheduledForDay(targetDaysMask, date)
            when (dayStatus(date, completedIsoDates, targetDaysMask, trackingStart, today)) {
                HabitDayStatus.DONE -> {
                    total++
                    if (isScheduled) {
                        scheduled++
                        completedScheduled++
                    }
                }
                HabitDayStatus.MISSED -> scheduled++
                HabitDayStatus.PENDING, HabitDayStatus.OFF, HabitDayStatus.INACTIVE -> Unit
            }
        }
        return HabitPeriodStats(scheduled, completedScheduled, total)
    }

    /** Ngày bắt đầu theo dõi = ngày sớm hơn giữa ngày tạo và ngày tick đầu tiên. */
    fun trackingStart(createdOn: LocalDate, completedIsoDates: Set<String>): LocalDate {
        val earliestLog = completedIsoDates
            .mapNotNull { runCatching { DateUtils.parseIsoDate(it) }.getOrNull() }
            .minOrNull()
        return if (earliestLog != null && earliestLog.isBefore(createdOn)) earliestLog else createdOn
    }
}
