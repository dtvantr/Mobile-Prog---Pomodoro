package com.example.focusflow.feature_pomodoro

import com.example.focusflow.R
import com.example.focusflow.core.data.local.PomodoroMode
import com.example.focusflow.core.data.preferences.AmbientSound
import com.example.focusflow.core.data.preferences.UserPreferences
import com.example.focusflow.feature_pomodoro.service.CompletionOutcome
import com.example.focusflow.feature_pomodoro.service.PomodoroCompletionCoordinator
import com.example.focusflow.feature_pomodoro.service.PomodoroStateHolder
import com.example.focusflow.feature_pomodoro.service.PomodoroTimerMath
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PomodoroTimerStateTest {

    @Test
    fun `formatMmSs handles zero, normal, and negative seconds`() {
        assertEquals("25:00", PomodoroTimerMath.formatMmSs(25 * 60))
        assertEquals("05:09", PomodoroTimerMath.formatMmSs(5 * 60 + 9))
        assertEquals("00:00", PomodoroTimerMath.formatMmSs(0))
        assertEquals("00:00", PomodoroTimerMath.formatMmSs(-12))
    }

    @Test
    fun `computeProgress stays bounded between 0 and 1`() {
        assertEquals(1f, PomodoroTimerMath.computeProgress(1500, 1500), 0.0001f)
        assertEquals(0.5f, PomodoroTimerMath.computeProgress(750, 1500), 0.0001f)
        assertEquals(0f, PomodoroTimerMath.computeProgress(0, 1500), 0.0001f)
        assertEquals(0f, PomodoroTimerMath.computeProgress(10, 0), 0.0001f)
    }

    @Test
    fun `rawResForAmbientSound maps each sound to valid resource`() {
        assertNull(PomodoroTimerMath.rawResForAmbientSound(AmbientSound.NONE))
        assertEquals(R.raw.noise_rain, PomodoroTimerMath.rawResForAmbientSound(AmbientSound.RAIN))
        assertEquals(R.raw.noise_cafe, PomodoroTimerMath.rawResForAmbientSound(AmbientSound.CAFE))
        assertEquals(R.raw.noise_forest, PomodoroTimerMath.rawResForAmbientSound(AmbientSound.FOREST))
    }

    @Test
    fun `buildNotificationContent includes status, formatted clock, and optional habit`() {
        assertEquals(
            "Tập trung: 24:59 • Học Kotlin",
            PomodoroTimerMath.buildNotificationContent(
                mode = PomodoroMode.FOCUS,
                remainingSeconds = 24 * 60 + 59,
                isRunning = true,
                habitName = "Học Kotlin"
            )
        )
        assertEquals(
            "Tạm dừng • Nghỉ ngắn: 03:15",
            PomodoroTimerMath.buildNotificationContent(
                mode = PomodoroMode.SHORT_BREAK,
                remainingSeconds = 3 * 60 + 15,
                isRunning = false,
                habitName = null
            )
        )
    }

    @Test
    fun `minutesForMode pulls customized durations from preferences`() {
        val prefs = UserPreferences(focusMinutes = 50, shortBreakMinutes = 10, longBreakMinutes = 20)
        assertEquals(50, PomodoroTimerMath.minutesForMode(PomodoroMode.FOCUS, prefs))
        assertEquals(10, PomodoroTimerMath.minutesForMode(PomodoroMode.SHORT_BREAK, prefs))
        assertEquals(20, PomodoroTimerMath.minutesForMode(PomodoroMode.LONG_BREAK, prefs))
    }

    @Test
    fun `secondsForMode and formatDurationSummary support sub-minute demo durations`() {
        val demoPrefs = UserPreferences(focusSeconds = 10, shortBreakSeconds = 5, longBreakSeconds = 8)
        assertEquals(10, PomodoroTimerMath.secondsForMode(PomodoroMode.FOCUS, demoPrefs))
        assertEquals(5, PomodoroTimerMath.secondsForMode(PomodoroMode.SHORT_BREAK, demoPrefs))
        assertEquals(8, PomodoroTimerMath.secondsForMode(PomodoroMode.LONG_BREAK, demoPrefs))

        assertEquals("10 giây", PomodoroTimerMath.formatDurationSummary(10))
        assertEquals("25 phút", PomodoroTimerMath.formatDurationSummary(25 * 60))
        assertEquals("1p 30s", PomodoroTimerMath.formatDurationSummary(90))
    }

    @Test
    fun `sub-minute demo session formats completion message in seconds and saves cleanly`() = runBlocking {
        val holder = PomodoroStateHolder()
        val persisted = mutableListOf<Int>()
        val coordinator = PomodoroCompletionCoordinator(
            stateHolder = holder,
            persistSession = { _, _, durationMinutes -> persisted.add(durationMinutes) },
            resolveResetSeconds = { 10 }
        )

        val started = holder.applyStarted(
            mode = PomodoroMode.FOCUS,
            totalSeconds = 10,
            remainingSeconds = 10,
            habitId = null,
            habitName = null,
            ambientSound = AmbientSound.NONE,
            ambientVolume = 0.5f
        )

        val outcome = coordinator.completeSession(started.sessionToken)
        assertTrue(outcome is CompletionOutcome.Completed)
        assertEquals(listOf(1), persisted)
        assertTrue(holder.snapshot.value.lastCompletedMessage!!.contains("10 giây"))
        assertEquals(10, holder.snapshot.value.remainingSeconds)
    }

    @Test
    fun `stateHolder lifecycle start pause resume tick stop and complete`() {
        val holder = PomodoroStateHolder()

        // Start session
        val started = holder.applyStarted(
            mode = PomodoroMode.FOCUS,
            totalSeconds = 1500,
            remainingSeconds = 1500,
            habitId = 7L,
            habitName = "Đọc sách",
            ambientSound = AmbientSound.RAIN,
            ambientVolume = 0.7f
        )
        assertTrue(holder.snapshot.value.isRunning)
        assertTrue(holder.snapshot.value.hasActiveSession)
        assertEquals("Đọc sách", holder.snapshot.value.selectedHabitName)
        assertTrue(started.sessionToken > 0L)

        // Tick
        assertTrue(holder.applyTick(1200, started.sessionToken))
        assertEquals(1200, holder.snapshot.value.remainingSeconds)

        // Preference duration changes do NOT clobber active running session
        holder.syncIdlePreferences(
            defaultSecondsForMode = 1800,
            ambientSound = AmbientSound.CAFE,
            ambientVolume = 0.4f,
            resolvedHabitName = "Đọc sách"
        )
        assertEquals(1200, holder.snapshot.value.remainingSeconds)
        assertEquals(1500, holder.snapshot.value.totalSeconds)

        // Pause -> keeps remainingSeconds and active session flag
        assertNotNull(holder.applyPaused())
        assertFalse(holder.snapshot.value.isRunning)
        assertTrue(holder.snapshot.value.hasActiveSession)
        assertEquals(1200, holder.snapshot.value.remainingSeconds)

        // Resume -> restarts countdown from paused seconds with same token
        val resumed = holder.applyResumed()
        assertNotNull(resumed)
        assertEquals(started.sessionToken, resumed!!.sessionToken)
        assertTrue(holder.snapshot.value.isRunning)
        assertEquals(1200, holder.snapshot.value.remainingSeconds)

        // Complete -> clears active session, restores full duration, emits notification message
        holder.applyCompleted(completedMode = PomodoroMode.FOCUS, completedMinutes = 25, resetTotalSeconds = 1800)
        assertFalse(holder.snapshot.value.isRunning)
        assertFalse(holder.snapshot.value.hasActiveSession)
        assertEquals(1800, holder.snapshot.value.totalSeconds)
        assertEquals(1800, holder.snapshot.value.remainingSeconds)
        assertEquals(1L, holder.snapshot.value.completedEventId)
        assertNotNull(holder.snapshot.value.lastCompletedMessage)
        assertTrue(holder.snapshot.value.lastCompletedMessage!!.contains("Đọc sách"))
    }

    @Test
    fun `spam start pause resume stop bursts preserve consistency and mark stale commands`() {
        val holder = PomodoroStateHolder()

        // Idle pause / resume must safely be no-ops
        assertNull(holder.applyPaused())
        assertNull(holder.applyResumed())

        var lastSeq = 0L
        repeat(50) { idx ->
            val s = holder.applyStarted(
                mode = PomodoroMode.FOCUS,
                totalSeconds = 1500,
                remainingSeconds = 1500,
                habitId = 1L,
                habitName = "Habit",
                ambientSound = AmbientSound.RAIN,
                ambientVolume = 0.5f
            )
            assertTrue(s.commandSeq > lastSeq)
            val staleSeq = s.commandSeq

            holder.applyPaused()
            holder.applyResumed()
            val stopped = holder.selectModeIdle(
                if (idx % 2 == 0) PomodoroMode.SHORT_BREAK else PomodoroMode.FOCUS,
                if (idx % 2 == 0) 300 else 1500
            )
            lastSeq = stopped.commandSeq
            assertTrue(holder.isStaleCommandSeq(staleSeq))
            assertFalse(holder.isStaleCommandSeq(stopped.commandSeq))
        }

        val finalState = holder.snapshot.value
        assertFalse(finalState.isRunning)
        assertFalse(finalState.hasActiveSession)
        assertEquals(PomodoroMode.FOCUS, finalState.mode)
        assertEquals(1500, finalState.remainingSeconds)
    }

    @Test
    fun `rollbackFailedStart reverts only if no newer command superseded it`() {
        val holder = PomodoroStateHolder()
        val failedStart = holder.applyStarted(
            mode = PomodoroMode.FOCUS,
            totalSeconds = 1500,
            remainingSeconds = 1500,
            habitId = null,
            habitName = null,
            ambientSound = AmbientSound.NONE,
            ambientVolume = 0.5f
        )
        holder.rollbackFailedStart(dispatchedSeq = failedStart.commandSeq, wasResuming = false)
        assertFalse(holder.snapshot.value.hasActiveSession)
        assertFalse(holder.snapshot.value.isRunning)

        // Start a valid session; rolling back an obsolete seq must NOT cancel the valid session
        val validStart = holder.applyStarted(
            mode = PomodoroMode.FOCUS,
            totalSeconds = 1500,
            remainingSeconds = 1500,
            habitId = null,
            habitName = null,
            ambientSound = AmbientSound.NONE,
            ambientVolume = 0.5f
        )
        holder.rollbackFailedStart(dispatchedSeq = failedStart.commandSeq, wasResuming = false)
        assertTrue(holder.snapshot.value.hasActiveSession)
        assertTrue(holder.snapshot.value.isRunning)
        assertEquals(validStart.sessionToken, holder.snapshot.value.sessionToken)
    }

    @Test
    fun `computeCountdownStep handles forward Doze jumps, backward clock anomalies, and exact boundaries`() {
        // Normal step at boundary (9000ms left of 10s clock) -> next second 9, wait 1000ms
        val normal = PomodoroTimerMath.computeCountdownStep(
            endElapsedMs = 100_000L,
            currentElapsedMs = 91_000L,
            lastRenderedSec = 10
        )
        assertEquals(9, normal.nextRemainingSeconds)
        assertTrue(normal.didSecondChange)
        assertFalse(normal.isCompleted)
        assertEquals(1000L, normal.nextDelayMs)

        // Huge forward Doze jump (+2 hours past deadline) -> completes immediately
        val forwardJump = PomodoroTimerMath.computeCountdownStep(
            endElapsedMs = 100_000L,
            currentElapsedMs = 7_300_000L,
            lastRenderedSec = 10
        )
        assertEquals(0, forwardJump.nextRemainingSeconds)
        assertTrue(forwardJump.didSecondChange)
        assertTrue(forwardJump.isCompleted)

        // Backward time anomaly -> NEVER increases remainingSeconds above lastRenderedSec, no overflow
        val backwardJump = PomodoroTimerMath.computeCountdownStep(
            endElapsedMs = 100_000L,
            currentElapsedMs = -500_000L,
            lastRenderedSec = 10
        )
        assertEquals(10, backwardJump.nextRemainingSeconds)
        assertFalse(backwardJump.didSecondChange)
        assertFalse(backwardJump.isCompleted)
        assertTrue(backwardJump.nextDelayMs in 50L..1000L)

        // Exact 1ms remaining -> stays at 1s and clamps delay cleanly to >= 50ms
        val oneMsLeft = PomodoroTimerMath.computeCountdownStep(
            endElapsedMs = 100_000L,
            currentElapsedMs = 99_999L,
            lastRenderedSec = 1
        )
        assertEquals(1, oneMsLeft.nextRemainingSeconds)
        assertFalse(oneMsLeft.isCompleted)
        assertEquals(50L, oneMsLeft.nextDelayMs)
    }

    @Test
    fun `mid-session cancellation prevents phantom Room save`() = runBlocking {
        val holder = PomodoroStateHolder()
        val persistCount = AtomicInteger(0)
        val coordinator = PomodoroCompletionCoordinator(
            stateHolder = holder,
            persistSession = { _, _, _ -> persistCount.incrementAndGet() }
        )

        val started = holder.applyStarted(
            mode = PomodoroMode.FOCUS,
            totalSeconds = 1500,
            remainingSeconds = 1500,
            habitId = 9L,
            habitName = "Viết test",
            ambientSound = AmbientSound.CAFE,
            ambientVolume = 0.6f
        )
        holder.applyTick(840, started.sessionToken)

        // User cancels / resets mid-session
        holder.selectModeIdle(PomodoroMode.FOCUS, 1500)

        // Stale completion callback arriving after cancel MUST be ignored with 0 DB writes
        val outcome = coordinator.completeSession(started.sessionToken)
        assertEquals(CompletionOutcome.Ignored, outcome)
        assertEquals(0, persistCount.get())
        assertEquals(0L, holder.snapshot.value.completedEventId)
    }

    @Test
    fun `concurrent duplicate completion inserts into Room at most once and never clobbers next session`() = runBlocking {
        val holder = PomodoroStateHolder()
        val persistCount = AtomicInteger(0)
        val coordinator = PomodoroCompletionCoordinator(
            stateHolder = holder,
            persistSession = { _, _, _ ->
                delay(40L)
                persistCount.incrementAndGet()
            },
            resolveResetSeconds = { 1800 }
        )

        val session1 = holder.applyStarted(
            mode = PomodoroMode.FOCUS,
            totalSeconds = 1500,
            remainingSeconds = 1500,
            habitId = 4L,
            habitName = "Kotlin",
            ambientSound = AmbientSound.RAIN,
            ambientVolume = 0.5f
        )

        // Fire 2 simultaneous completions for the same token while also starting session #2 mid-IO
        val comp1 = async { coordinator.completeSession(session1.sessionToken) }
        val comp2 = async { coordinator.completeSession(session1.sessionToken) }
        val starter = launch {
            delay(15L)
            holder.applyStarted(
                mode = PomodoroMode.SHORT_BREAK,
                totalSeconds = 300,
                remainingSeconds = 300,
                habitId = null,
                habitName = null,
                ambientSound = AmbientSound.NONE,
                ambientVolume = 0.5f
            )
        }

        val outcomes = awaitAll(comp1, comp2)
        starter.join()

        assertEquals(1, persistCount.get())
        assertEquals(1, outcomes.count { it is CompletionOutcome.Completed })
        assertEquals(1, outcomes.count { it is CompletionOutcome.Ignored })

        // Session #2 (SHORT_BREAK 300s) MUST remain running untouched despite delayed pref reset of Session #1
        val after = holder.snapshot.value
        assertTrue(after.hasActiveSession)
        assertTrue(after.isRunning)
        assertEquals(PomodoroMode.SHORT_BREAK, after.mode)
        assertEquals(300, after.totalSeconds)
        assertEquals(300, after.remainingSeconds)
    }

    @Test
    fun `audio clamping and syncAudioFromPrefs guard prevent slider snap-back`() {
        val holder = PomodoroStateHolder()
        holder.applyAudio(AmbientSound.FOREST, -0.3f)
        assertEquals(0f, holder.snapshot.value.ambientVolume, 0.0001f)

        holder.applyAudio(AmbientSound.FOREST, 1.8f)
        assertEquals(1f, holder.snapshot.value.ambientVolume, 0.0001f)

        // Active slider drag sets syncAudioFromPrefs = false so older DataStore value won't revert UI
        holder.syncIdlePreferences(
            defaultSecondsForMode = 1500,
            ambientSound = AmbientSound.NONE,
            ambientVolume = 0.2f,
            resolvedHabitName = null,
            syncAudioFromPrefs = false
        )
        assertEquals(AmbientSound.FOREST, holder.snapshot.value.ambientSound)
        assertEquals(1f, holder.snapshot.value.ambientVolume, 0.0001f)
    }

    @Test
    fun `deleted habit falls back to null habitId and clears stale habit state`() = runBlocking {
        val holder = PomodoroStateHolder()
        val savedHabitIds = mutableListOf<Long?>()
        val coordinator = PomodoroCompletionCoordinator(
            stateHolder = holder,
            persistSession = { habitId, _, _ -> savedHabitIds.add(habitId) },
            habitExists = { false }
        )

        val started = holder.applyStarted(
            mode = PomodoroMode.FOCUS,
            totalSeconds = 1500,
            remainingSeconds = 1500,
            habitId = 42L,
            habitName = "Habit đã xóa",
            ambientSound = AmbientSound.RAIN,
            ambientVolume = 0.5f
        )

        val outcome = coordinator.completeSession(started.sessionToken)
        assertTrue(outcome is CompletionOutcome.Completed)
        assertEquals(listOf<Long?>(null), savedHabitIds)
        assertNull(holder.snapshot.value.selectedHabitId)
        assertNull(holder.snapshot.value.selectedHabitName)
    }

    @Test
    fun `constraint violation retries session save with null habitId and db errors never crash`() = runBlocking {
        val holder = PomodoroStateHolder()
        val savedHabitIds = mutableListOf<Long?>()
        val coordinator = PomodoroCompletionCoordinator(
            stateHolder = holder,
            persistSession = { habitId, _, _ ->
                savedHabitIds.add(habitId)
                if (habitId != null) throw IllegalStateException("FK constraint failed")
            },
            habitExists = { true },
            isConstraintViolation = { it is IllegalStateException }
        )

        val s1 = holder.applyStarted(
            mode = PomodoroMode.FOCUS,
            totalSeconds = 1500,
            remainingSeconds = 1500,
            habitId = 7L,
            habitName = "Đọc sách",
            ambientSound = AmbientSound.NONE,
            ambientVolume = 0.5f
        )
        val outcome1 = coordinator.completeSession(s1.sessionToken)
        assertTrue(outcome1 is CompletionOutcome.Completed)
        assertEquals(listOf<Long?>(7L, null), savedHabitIds)
        assertNull(holder.snapshot.value.selectedHabitId)
        assertNull(holder.snapshot.value.selectedHabitName)

        // Generic DB exception is swallowed safely without crashing completion flow
        val safeCoordinator = PomodoroCompletionCoordinator(
            stateHolder = holder,
            persistSession = { _, _, _ -> throw RuntimeException("Disk full") }
        )
        val s2 = holder.applyStarted(
            mode = PomodoroMode.FOCUS,
            totalSeconds = 1500,
            remainingSeconds = 1500,
            habitId = null,
            habitName = null,
            ambientSound = AmbientSound.NONE,
            ambientVolume = 0.5f
        )
        val outcome2 = safeCoordinator.completeSession(s2.sessionToken)
        assertTrue(outcome2 is CompletionOutcome.Completed)
        assertFalse(holder.snapshot.value.hasActiveSession)
    }

    @Test
    fun `onClaimed executes before IO and switching mode mid-IO is not overwritten`() = runBlocking {
        val holder = PomodoroStateHolder()
        val events = mutableListOf<String>()
        val coordinator = PomodoroCompletionCoordinator(
            stateHolder = holder,
            persistSession = { _, _, _ ->
                events.add("persistSession")
                delay(20L)
            },
            resolveResetSeconds = {
                events.add("resolveResetSeconds")
                // User switches to SHORT_BREAK while DataStore read is still in flight
                holder.selectModeIdle(PomodoroMode.SHORT_BREAK, 300)
                1500
            }
        )

        val started = holder.applyStarted(
            mode = PomodoroMode.FOCUS,
            totalSeconds = 1500,
            remainingSeconds = 1500,
            habitId = null,
            habitName = null,
            ambientSound = AmbientSound.RAIN,
            ambientVolume = 0.6f
        )

        val outcome = coordinator.completeSession(started.sessionToken) { _, _ ->
            events.add("onClaimed")
        }
        assertTrue(outcome is CompletionOutcome.Completed)
        assertEquals(listOf("onClaimed", "persistSession", "resolveResetSeconds"), events)

        val after = holder.snapshot.value
        assertFalse(after.hasActiveSession)
        assertEquals(PomodoroMode.SHORT_BREAK, after.mode)
        assertEquals(300, after.totalSeconds)
        assertEquals(300, after.remainingSeconds)
        assertTrue(after.sessionToken > started.sessionToken)
    }

    @Test
    fun `applyStopped and selectModeIdle rotate sessionToken and guard stale duration sync`() {
        val holder = PomodoroStateHolder()
        val started = holder.applyStarted(
            mode = PomodoroMode.FOCUS,
            totalSeconds = 1500,
            remainingSeconds = 1200,
            habitId = 1L,
            habitName = "Code",
            ambientSound = AmbientSound.CAFE,
            ambientVolume = 0.5f
        )

        val stopped = holder.applyStopped(resetTotalSeconds = 1500)
        assertFalse(stopped.hasActiveSession)
        assertFalse(stopped.isRunning)
        assertTrue(stopped.sessionToken > started.sessionToken)

        val switched = holder.selectModeIdle(PomodoroMode.LONG_BREAK, 900)
        assertTrue(switched.sessionToken > stopped.sessionToken)

        // Mismatched mode even with current token must NOT overwrite duration
        holder.syncIdleDurationForToken(
            expectedToken = switched.sessionToken,
            resetTotalSeconds = 1500,
            expectedMode = PomodoroMode.FOCUS
        )
        assertEquals(900, holder.snapshot.value.totalSeconds)
        assertEquals(900, holder.snapshot.value.remainingSeconds)
    }
}
