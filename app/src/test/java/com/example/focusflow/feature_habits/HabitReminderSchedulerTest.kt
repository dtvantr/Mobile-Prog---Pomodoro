package com.example.focusflow.feature_habits

import com.example.focusflow.feature_habits.reminder.HabitReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class HabitReminderSchedulerTest {

    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")

    // 2026-12-21 là Thứ Hai
    private fun at(day: Int, hour: Int, minute: Int): ZonedDateTime =
        ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone)

    private fun millis(day: Int, hour: Int, minute: Int): Long =
        at(day, hour, minute).toInstant().toEpochMilli()

    @Test
    fun `before reminder time schedules today`() {
        val next = HabitReminderScheduler.nextTriggerMillis(20, 0, "1111111", at(21, 8, 0))
        assertEquals(millis(21, 20, 0), next)
    }

    @Test
    fun `after reminder time schedules tomorrow`() {
        val next = HabitReminderScheduler.nextTriggerMillis(20, 0, "1111111", at(21, 21, 0))
        assertEquals(millis(22, 20, 0), next)
    }

    @Test
    fun `exactly at reminder time schedules next occurrence`() {
        val next = HabitReminderScheduler.nextTriggerMillis(20, 0, "1111111", at(21, 20, 0))
        assertEquals(millis(22, 20, 0), next)
    }

    @Test
    fun `skips days not in target mask`() {
        // Chỉ Thứ Tư (T4) -> từ Thứ Hai 21/12 nhảy tới Thứ Tư 23/12
        val next = HabitReminderScheduler.nextTriggerMillis(7, 30, "0010000", at(21, 8, 0))
        assertEquals(millis(23, 7, 30), next)
    }

    @Test
    fun `same weekday already passed waits a full week`() {
        // Chỉ Thứ Hai, đã qua giờ nhắc của Thứ Hai 21/12 -> Thứ Hai 28/12
        val next = HabitReminderScheduler.nextTriggerMillis(7, 0, "1000000", at(21, 8, 0))
        assertEquals(millis(28, 7, 0), next)
    }

    @Test
    fun `empty mask returns null`() {
        assertNull(HabitReminderScheduler.nextTriggerMillis(20, 0, "0000000", at(21, 8, 0)))
    }
}
