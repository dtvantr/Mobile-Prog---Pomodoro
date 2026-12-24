package com.example.focusflow.feature_habits

import com.example.focusflow.feature_habits.domain.StreakCalculator
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StreakCalculatorTest {

    @Test
    fun `empty dates returns zero streak`() {
        val result = StreakCalculator.calculate(
            completedIsoDates = emptySet(),
            targetDaysMask = "1111111",
            today = LocalDate.of(2026, 12, 10)
        )
        assertEquals(0, result.currentStreak)
        assertEquals(0, result.bestStreak)
    }

    @Test
    fun `consecutive days calculate current and best streak`() {
        val result = StreakCalculator.calculate(
            completedIsoDates = setOf(
                "2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04",
                "2026-12-09", "2026-12-10"
            ),
            targetDaysMask = "1111111",
            today = LocalDate.of(2026, 12, 10)
        )
        assertEquals(2, result.currentStreak)
        assertEquals(4, result.bestStreak)
    }

    @Test
    fun `unscheduled rest days do not break streak`() {
        // Mask: Mon..Fri active (1111100), Sat & Sun rest
        // 2026-12-04 is Friday, 2026-12-05 Sat, 2026-12-06 Sun, 2026-12-07 Monday
        val result = StreakCalculator.calculate(
            completedIsoDates = setOf("2026-12-04", "2026-12-07"),
            targetDaysMask = "1111100",
            today = LocalDate.of(2026, 12, 7)
        )
        assertEquals(2, result.currentStreak)
        assertEquals(2, result.bestStreak)
    }

    @Test
    fun `tick on unscheduled day does not add to streak`() {
        // Mask Mon..Fri. Fri 04, Sat 05 (ngày nghỉ nhưng vẫn tick), Mon 07
        val result = StreakCalculator.calculate(
            completedIsoDates = setOf("2026-12-04", "2026-12-05", "2026-12-07"),
            targetDaysMask = "1111100",
            today = LocalDate.of(2026, 12, 7)
        )
        assertEquals(2, result.currentStreak)
        assertEquals(2, result.bestStreak)
    }

    @Test
    fun `missed scheduled day breaks streak`() {
        val result = StreakCalculator.calculate(
            completedIsoDates = setOf("2026-12-07", "2026-12-08", "2026-12-10"),
            targetDaysMask = "1111111",
            today = LocalDate.of(2026, 12, 10)
        )
        assertEquals(1, result.currentStreak)
        assertEquals(2, result.bestStreak)
    }

    @Test
    fun `today not ticked yet keeps streak pending`() {
        val result = StreakCalculator.calculate(
            completedIsoDates = setOf("2026-12-08", "2026-12-09"),
            targetDaysMask = "1111111",
            today = LocalDate.of(2026, 12, 10)
        )
        assertEquals(2, result.currentStreak)
        assertEquals(2, result.bestStreak)
    }

    @Test
    fun `yesterday missed and today not ticked resets streak`() {
        val result = StreakCalculator.calculate(
            completedIsoDates = setOf("2026-12-07", "2026-12-08"),
            targetDaysMask = "1111111",
            today = LocalDate.of(2026, 12, 10)
        )
        assertEquals(0, result.currentStreak)
        assertEquals(2, result.bestStreak)
    }

    @Test
    fun `streak continues across month and year boundary`() {
        val result = StreakCalculator.calculate(
            completedIsoDates = setOf("2026-12-30", "2026-12-31", "2027-01-01"),
            targetDaysMask = "1111111",
            today = LocalDate.of(2027, 1, 1)
        )
        assertEquals(3, result.currentStreak)
        assertEquals(3, result.bestStreak)
    }

    @Test
    fun `best streak older than 60 days is kept`() {
        val today = LocalDate.of(2026, 12, 10)
        val start = today.minusDays(200)
        val dates = (0L until 70L).map { start.plusDays(it).toString() }.toSet()
        val result = StreakCalculator.calculate(
            completedIsoDates = dates,
            targetDaysMask = "1111111",
            today = today
        )
        assertEquals(0, result.currentStreak)
        assertEquals(70, result.bestStreak)
    }

    @Test
    fun `future dated logs are ignored`() {
        val result = StreakCalculator.calculate(
            completedIsoDates = setOf("2026-12-10", "2026-12-11", "2026-12-12"),
            targetDaysMask = "1111111",
            today = LocalDate.of(2026, 12, 10)
        )
        assertEquals(1, result.currentStreak)
        assertEquals(1, result.bestStreak)
    }

    @Test
    fun `mask with no target days returns zero`() {
        val result = StreakCalculator.calculate(
            completedIsoDates = setOf("2026-12-09", "2026-12-10"),
            targetDaysMask = "0000000",
            today = LocalDate.of(2026, 12, 10)
        )
        assertEquals(0, result.currentStreak)
        assertEquals(0, result.bestStreak)
    }

    @Test
    fun `milestone returns highest reached badge`() {
        assertEquals(null, StreakCalculator.milestoneFor(2))
        assertEquals(3, StreakCalculator.milestoneFor(3))
        assertEquals(7, StreakCalculator.milestoneFor(20))
        assertEquals(21, StreakCalculator.milestoneFor(29))
        assertEquals(30, StreakCalculator.milestoneFor(45))
    }
}
