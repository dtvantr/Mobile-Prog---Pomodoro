package com.example.focusflow.feature_habits.domain

import com.example.focusflow.core.util.DateUtils
import java.time.LocalDate

data class StreakResult(
    val currentStreak: Int,
    val bestStreak: Int
)

/**
 * Thành viên 2 sở hữu logic tính Streak và cột mốc huy hiệu.
 *
 * TODO (TV2 - Nâng cao):
 * - Bổ sung unit test trong app/src/test/ cho StreakCalculator.
 * - Thêm hàm xác định huy hiệu đạt được (3, 7, 21, 30 ngày).
 */
object StreakCalculator {

    fun calculate(
        completedIsoDates: Set<String>,
        targetDaysMask: String,
        today: LocalDate = DateUtils.today()
    ): StreakResult {
        if (completedIsoDates.isEmpty()) return StreakResult(0, 0)

        val completedDates = completedIsoDates
            .mapNotNull { runCatching { DateUtils.parseIsoDate(it) }.getOrNull() }
            .toSet()

        if (completedDates.isEmpty()) return StreakResult(0, 0)

        // Tính Current Streak lùi từ hôm nay (nếu hôm nay chưa tick thì kiểm tra từ hôm qua)
        var currentStreak = 0
        var cursor = today
        if (!completedDates.contains(cursor)) {
            cursor = cursor.minusDays(1)
        }
        while (cursor >= completedDates.min()) {
            val isScheduled = DateUtils.isScheduledForDay(targetDaysMask, cursor)
            if (completedDates.contains(cursor)) {
                currentStreak++
            } else if (isScheduled) {
                break
            }
            cursor = cursor.minusDays(1)
        }

        // Tính Best Streak theo lịch sử
        var bestStreak = 0
        var running = 0
        val minDate = completedDates.min()
        val maxDate = maxOf(completedDates.max(), today)
        var scan = minDate
        while (!scan.isAfter(maxDate)) {
            val isScheduled = DateUtils.isScheduledForDay(targetDaysMask, scan)
            if (completedDates.contains(scan)) {
                running++
                if (running > bestStreak) bestStreak = running
            } else if (isScheduled) {
                running = 0
            }
            scan = scan.plusDays(1)
        }

        return StreakResult(
            currentStreak = currentStreak,
            bestStreak = maxOf(bestStreak, currentStreak)
        )
    }
}
