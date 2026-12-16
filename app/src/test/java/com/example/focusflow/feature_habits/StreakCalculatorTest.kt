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
}
