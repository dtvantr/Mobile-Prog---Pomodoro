package com.example.focusflow.feature_settings

import com.example.focusflow.core.data.local.HabitEntity
import com.example.focusflow.core.data.local.HabitLogEntity
import com.example.focusflow.core.data.local.PomodoroMode
import com.example.focusflow.core.data.local.PomodoroSessionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupManagerTest {

    @Test
    fun `validatePayload accepts valid data and clears dangling session habitId`() {
        val payload = BackupPayload(
            habits = listOf(
                HabitEntity(id = 1L, name = "  Doc sach  ", targetDaysMask = "1111100")
            ),
            logs = listOf(
                HabitLogEntity(id = 10L, habitId = 1L, date = "2026-12-22")
            ),
            sessions = listOf(
                PomodoroSessionEntity(id = 20L, habitId = 999L, mode = PomodoroMode.FOCUS.name, durationMinutes = 25, date = "2026-12-22")
            )
        )

        val validated = BackupManager.validatePayload(payload)
        assertEquals("Doc sach", validated.habits.first().name)
        assertNull(validated.sessions.first().habitId)
    }

    @Test(expected = BackupValidationException::class)
    fun `validatePayload rejects blank habit name`() {
        val payload = BackupPayload(
            habits = listOf(HabitEntity(id = 1L, name = "   ")),
            logs = emptyList(),
            sessions = emptyList()
        )
        BackupManager.validatePayload(payload)
    }

    @Test(expected = BackupValidationException::class)
    fun `validatePayload rejects log referencing missing habit`() {
        val payload = BackupPayload(
            habits = listOf(HabitEntity(id = 1L, name = "Tap the duc")),
            logs = listOf(HabitLogEntity(id = 1L, habitId = 2L, date = "2026-12-22")),
            sessions = emptyList()
        )
        BackupManager.validatePayload(payload)
    }

    @Test(expected = BackupValidationException::class)
    fun `validatePayload rejects invalid session duration`() {
        val payload = BackupPayload(
            habits = emptyList(),
            logs = emptyList(),
            sessions = listOf(
                PomodoroSessionEntity(id = 1L, habitId = null, mode = PomodoroMode.FOCUS.name, durationMinutes = 0, date = "2026-12-22")
            )
        )
        BackupManager.validatePayload(payload)
    }

    @Test
    fun `toCsvReport includes UTF-8 BOM and escapes commas and quotes`() {
        val payload = BackupPayload(
            habits = listOf(
                HabitEntity(id = 1L, name = "Doc sach, ghi chu", description = "Sach \"Kotlin\"")
            ),
            logs = listOf(
                HabitLogEntity(id = 1L, habitId = 1L, date = "2026-12-22")
            ),
            sessions = listOf(
                PomodoroSessionEntity(
                    id = 1L,
                    habitId = 1L,
                    mode = PomodoroMode.FOCUS.name,
                    durationMinutes = 25,
                    date = "2026-12-22",
                    completedAt = 1_700_000_000_000L
                )
            )
        )

        val csv = BackupManager.toCsvReport(payload)
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("\"Doc sach, ghi chu\""))
        assertTrue(csv.contains("\"Sach \"\"Kotlin\"\"\""))
        assertTrue(csv.contains("Tập trung"))
        assertTrue(csv.contains(",25"))
    }
}
