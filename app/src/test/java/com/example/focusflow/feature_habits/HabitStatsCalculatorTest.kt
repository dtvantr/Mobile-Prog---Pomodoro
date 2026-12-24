package com.example.focusflow.feature_habits

import com.example.focusflow.feature_habits.domain.HabitDayStatus
import com.example.focusflow.feature_habits.domain.HabitStatsCalculator
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class HabitStatsCalculatorTest {

    // 2026-12-10 là Thứ Năm
    private val today = LocalDate.of(2026, 12, 10)

    @Test
    fun `every day habit counts missed and done days`() {
        val stats = HabitStatsCalculator.lastNDays(
            completedIsoDates = setOf("2026-12-08", "2026-12-09", "2026-12-10"),
            targetDaysMask = "1111111",
            trackingStart = LocalDate.of(2026, 12, 6),
            today = today
        )
        // 06..10 = 5 ngày mục tiêu, tick 3
        assertEquals(5, stats.scheduledDays)
        assertEquals(3, stats.completedScheduledDays)
        assertEquals(3, stats.totalCompletions)
        assertEquals(0.6f, stats.completionRate, 0.001f)
    }

    @Test
    fun `today not ticked yet is not counted as missed`() {
        val stats = HabitStatsCalculator.lastNDays(
            completedIsoDates = setOf("2026-12-09"),
            targetDaysMask = "1111111",
            trackingStart = LocalDate.of(2026, 12, 9),
            today = today
        )
        assertEquals(1, stats.scheduledDays)
        assertEquals(1f, stats.completionRate, 0.001f)
    }

    @Test
    fun `off day tick counts in total but not in rate`() {
        // Mask T2..T6; 2026-12-06 là Chủ Nhật
        val stats = HabitStatsCalculator.lastNDays(
            completedIsoDates = setOf("2026-12-06", "2026-12-07"),
            targetDaysMask = "1111100",
            trackingStart = LocalDate.of(2026, 12, 6),
            today = today
        )
        // Ngày mục tiêu: 07, 08, 09 (10 đang chờ) -> 1/3
        assertEquals(3, stats.scheduledDays)
        assertEquals(1, stats.completedScheduledDays)
        assertEquals(2, stats.totalCompletions)
    }

    @Test
    fun `days before tracking start are ignored`() {
        val stats = HabitStatsCalculator.lastNDays(
            completedIsoDates = emptySet(),
            targetDaysMask = "1111111",
            trackingStart = today,
            today = today
        )
        assertEquals(0, stats.scheduledDays)
        assertEquals(0f, stats.completionRate, 0.001f)
    }

    @Test
    fun `day status covers every case`() {
        val done = setOf("2026-12-08")
        val start = LocalDate.of(2026, 12, 2)
        fun status(day: Int) = HabitStatsCalculator.dayStatus(
            LocalDate.of(2026, 12, day), done, "1111100", start, today
        )
        assertEquals(HabitDayStatus.INACTIVE, status(1))  // trước ngày bắt đầu
        assertEquals(HabitDayStatus.OFF, status(6))       // Chủ Nhật
        assertEquals(HabitDayStatus.MISSED, status(7))
        assertEquals(HabitDayStatus.DONE, status(8))
        assertEquals(HabitDayStatus.PENDING, status(10))  // hôm nay
        assertEquals(HabitDayStatus.INACTIVE, status(11)) // tương lai
    }

    @Test
    fun `tracking start uses earlier of created date and first log`() {
        val created = LocalDate.of(2026, 12, 10)
        assertEquals(
            LocalDate.of(2026, 11, 1),
            HabitStatsCalculator.trackingStart(created, setOf("2026-11-01", "2026-12-05"))
        )
        assertEquals(created, HabitStatsCalculator.trackingStart(created, emptySet()))
    }
}
