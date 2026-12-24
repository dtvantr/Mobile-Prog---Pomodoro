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
 * Quy tắc:
 * - Streak = số NGÀY MỤC TIÊU (theo targetDaysMask) liên tiếp đã hoàn thành.
 * - Ngày nghỉ (không nằm trong mask) được bỏ qua: không làm đứt chuỗi và cũng không cộng thêm,
 *   kể cả khi người dùng vẫn tick vào ngày đó.
 * - Hôm nay là ngày "đang chờ": nếu hôm nay là ngày mục tiêu mà chưa tick thì chuỗi vẫn giữ nguyên
 *   (tính từ ngày mục tiêu gần nhất trước hôm nay), chỉ đứt khi qua ngày mà vẫn chưa tick.
 * - Log có ngày sau hôm nay bị bỏ qua. Mask không có ngày nào -> streak = 0.
 * - Best streak = chuỗi dài nhất trong toàn bộ lịch sử, luôn >= current streak.
 */
object StreakCalculator {

    /** Các cột mốc huy hiệu (số ngày liên tiếp). */
    val MILESTONES = listOf(3, 7, 21, 30)

    fun calculate(
        completedIsoDates: Set<String>,
        targetDaysMask: String,
        today: LocalDate = DateUtils.today()
    ): StreakResult {
        if (!hasAnyScheduledDay(targetDaysMask)) return StreakResult(0, 0)

        val completedDates = completedIsoDates
            .mapNotNull { runCatching { DateUtils.parseIsoDate(it) }.getOrNull() }
            .filter { !it.isAfter(today) }
            .toSet()
        if (completedDates.isEmpty()) return StreakResult(0, 0)

        val earliest = completedDates.min()
        fun isScheduled(date: LocalDate) = DateUtils.isScheduledForDay(targetDaysMask, date)

        // Current streak: đi lùi từ hôm nay qua các ngày mục tiêu
        var currentStreak = 0
        var cursor = today
        if (isScheduled(today) && today !in completedDates) {
            cursor = today.minusDays(1) // Hôm nay chưa tick -> vẫn đang chờ, chưa đứt chuỗi
        }
        while (!cursor.isBefore(earliest)) {
            if (isScheduled(cursor)) {
                if (cursor in completedDates) currentStreak++ else break
            }
            cursor = cursor.minusDays(1)
        }

        // Best streak: quét toàn bộ lịch sử từ log đầu tiên tới hôm nay
        var bestStreak = 0
        var running = 0
        var scan = earliest
        while (!scan.isAfter(today)) {
            if (isScheduled(scan)) {
                if (scan in completedDates) {
                    running++
                    if (running > bestStreak) bestStreak = running
                } else if (scan != today) {
                    running = 0
                }
            }
            scan = scan.plusDays(1)
        }

        return StreakResult(
            currentStreak = currentStreak,
            bestStreak = maxOf(bestStreak, currentStreak)
        )
    }

    /** Cột mốc cao nhất đã đạt với [streak] (3, 7, 21, 30), hoặc null nếu chưa đạt cột mốc nào. */
    fun milestoneFor(streak: Int): Int? = MILESTONES.lastOrNull { streak >= it }

    private fun hasAnyScheduledDay(targetDaysMask: String): Boolean =
        targetDaysMask.length != 7 || targetDaysMask.contains('1')
}
