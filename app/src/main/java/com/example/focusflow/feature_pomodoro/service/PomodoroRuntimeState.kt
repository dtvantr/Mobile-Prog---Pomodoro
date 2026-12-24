package com.example.focusflow.feature_pomodoro.service

import androidx.annotation.RawRes
import com.example.focusflow.R
import com.example.focusflow.core.data.local.PomodoroMode
import com.example.focusflow.core.data.preferences.AmbientSound
import com.example.focusflow.core.data.preferences.UserPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Snapshot trạng thái trực tiếp của Pomodoro Engine, dùng chung giữa Foreground Service và UI.
 */
data class PomodoroServiceSnapshot(
    val mode: PomodoroMode = PomodoroMode.FOCUS,
    val totalSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val hasActiveSession: Boolean = false,
    val selectedHabitId: Long? = null,
    val selectedHabitName: String? = null,
    val ambientSound: AmbientSound = AmbientSound.NONE,
    val ambientVolume: Float = 0.5f,
    val completedEventId: Long = 0L,
    val lastCompletedMessage: String? = null,
    val sessionToken: Long = 0L,
    val commandSeq: Long = 0L
)

data class CountdownStepResult(
    val nextRemainingSeconds: Int,
    val didSecondChange: Boolean,
    val isCompleted: Boolean,
    val nextDelayMs: Long
)

object PomodoroTimerMath {
    fun formatMmSs(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return "%02d:%02d".format(mins, secs)
    }

    fun computeProgress(remainingSeconds: Int, totalSeconds: Int): Float {
        if (totalSeconds <= 0) return 0f
        return (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    }

    /**
     * Tính bước nhảy đếm ngược an toàn theo elapsedRealtime:
     * - Nhảy tiến vượt endElapsedMs (Doze/sleep): kết thúc ngay tại 0.
     * - Thời gian tụt lùi bất thường: kẹp tối đa bằng lastRenderedSec để đồng hồ không chạy ngược.
     */
    fun computeCountdownStep(
        endElapsedMs: Long,
        currentElapsedMs: Long,
        lastRenderedSec: Int
    ): CountdownStepResult {
        val safeLast = lastRenderedSec.coerceAtLeast(0)
        if (safeLast == 0) {
            return CountdownStepResult(
                nextRemainingSeconds = 0,
                didSecondChange = false,
                isCompleted = true,
                nextDelayMs = 0L
            )
        }
        val millisLeft = endElapsedMs - currentElapsedMs
        if (millisLeft <= 0L) {
            return CountdownStepResult(
                nextRemainingSeconds = 0,
                didSecondChange = true,
                isCompleted = true,
                nextDelayMs = 0L
            )
        }
        val maxReasonableMillis = safeLast.toLong() * 1000L + 1000L
        val boundedMillis = millisLeft.coerceAtMost(maxReasonableMillis)
        val nextSec = ((boundedMillis + 999L) / 1000L).toInt().coerceIn(1, safeLast)
        val msUntilNextSecond = (boundedMillis - (nextSec - 1L) * 1000L).coerceIn(50L, 1000L)
        return CountdownStepResult(
            nextRemainingSeconds = nextSec,
            didSecondChange = nextSec != safeLast,
            isCompleted = false,
            nextDelayMs = msUntilNextSecond
        )
    }

    fun minutesForMode(mode: PomodoroMode, prefs: UserPreferences): Int = when (mode) {
        PomodoroMode.FOCUS -> prefs.focusMinutes
        PomodoroMode.SHORT_BREAK -> prefs.shortBreakMinutes
        PomodoroMode.LONG_BREAK -> prefs.longBreakMinutes
    }

    fun secondsForMode(mode: PomodoroMode, prefs: UserPreferences): Int = when (mode) {
        PomodoroMode.FOCUS -> prefs.focusSeconds
        PomodoroMode.SHORT_BREAK -> prefs.shortBreakSeconds
        PomodoroMode.LONG_BREAK -> prefs.longBreakSeconds
    }

    fun formatDurationSummary(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(1)
        return if (safe < 60) {
            "$safe giây"
        } else {
            val mins = safe / 60
            val secs = safe % 60
            if (secs == 0) "$mins phút" else "${mins}p ${secs}s"
        }
    }

    fun buildNotificationContent(
        mode: PomodoroMode,
        remainingSeconds: Int,
        isRunning: Boolean,
        habitName: String?
    ): String {
        val statusPrefix = if (isRunning) mode.labelVi else "Tạm dừng • ${mode.labelVi}"
        val formattedTime = formatMmSs(remainingSeconds)
        return if (!habitName.isNullOrBlank()) {
            "$statusPrefix: $formattedTime • $habitName"
        } else {
            "$statusPrefix: $formattedTime"
        }
    }

    @RawRes
    fun rawResForAmbientSound(sound: AmbientSound): Int? = when (sound) {
        AmbientSound.NONE -> null
        AmbientSound.RAIN -> R.raw.noise_rain
        AmbientSound.CAFE -> R.raw.noise_cafe
        AmbientSound.FOREST -> R.raw.noise_forest
    }
}

sealed class CompletionOutcome {
    data class Completed(
        val snapshot: PomodoroServiceSnapshot,
        val completedMinutes: Int
    ) : CompletionOutcome()

    data object Ignored : CompletionOutcome()
}

/**
 * Điều phối kết thúc phiên nguyên tử: đảm bảo mỗi sessionToken chỉ ghi Room tối đa 1 lần,
 * và phiên bị hủy giữa chừng sẽ không bao giờ bị ghi nhầm vào database.
 */
class PomodoroCompletionCoordinator(
    private val stateHolder: PomodoroStateHolder,
    private val persistSession: suspend (habitId: Long?, mode: PomodoroMode, durationMinutes: Int) -> Unit,
    private val resolveResetSeconds: suspend (PomodoroMode) -> Int? = { null },
    private val habitExists: suspend (Long) -> Boolean = { true },
    private val isConstraintViolation: (Throwable) -> Boolean = { false }
) {
    suspend fun completeSession(
        expectedSessionToken: Long,
        onClaimed: (snapshot: PomodoroServiceSnapshot, completedMinutes: Int) -> Unit = { _, _ -> }
    ): CompletionOutcome {
        val claimed = stateHolder.tryClaimCompletion(expectedSessionToken)
            ?: return CompletionOutcome.Ignored

        val completedMinutes = (claimed.totalSeconds / 60).coerceAtLeast(1)
        onClaimed(claimed, completedMinutes)

        val targetHabitId = claimed.selectedHabitId?.let { id ->
            val existsResult = runCatching { habitExists(id) }
            if (existsResult.getOrNull() == true) {
                id
            } else {
                if (existsResult.isSuccess) {
                    stateHolder.clearDeletedHabitIfMatches(id)
                }
                null
            }
        }

        try {
            persistSession(targetHabitId, claimed.mode, completedMinutes)
        } catch (err: Throwable) {
            if (targetHabitId != null && isConstraintViolation(err)) {
                stateHolder.clearDeletedHabitIfMatches(targetHabitId)
                runCatching { persistSession(null, claimed.mode, completedMinutes) }
            }
        }

        val resetSec = runCatching { resolveResetSeconds(claimed.mode) }.getOrNull()
        if (resetSec != null) {
            stateHolder.syncIdleDurationForToken(
                expectedToken = expectedSessionToken,
                resetTotalSeconds = resetSec,
                expectedMode = claimed.mode
            )
        }
        return CompletionOutcome.Completed(
            snapshot = claimed,
            completedMinutes = completedMinutes
        )
    }
}

/**
 * State machine thuần Kotlin giữ trạng thái đồng bộ hai chiều giữa Service và ViewModel,
 * đồng bộ bằng khóa @Synchronized + token/sequence để chống race condition khi spam nút.
 */
open class PomodoroStateHolder {
    private val lock = Any()
    private val _snapshot = MutableStateFlow(PomodoroServiceSnapshot())
    val snapshot: StateFlow<PomodoroServiceSnapshot> = _snapshot.asStateFlow()

    private var tokenCounter = 0L
    private var seqCounter = 0L
    private var lastClaimedCompletionToken = -1L

    fun syncIdlePreferences(
        defaultSecondsForMode: Int,
        ambientSound: AmbientSound,
        ambientVolume: Float,
        resolvedHabitName: String?,
        syncAudioFromPrefs: Boolean = true
    ) {
        synchronized(lock) {
            val state = _snapshot.value
            val updatedVolume = if (syncAudioFromPrefs) ambientVolume.coerceIn(0f, 1f) else state.ambientVolume
            val updatedSound = if (syncAudioFromPrefs) ambientSound else state.ambientSound
            val updatedHabitName = if (state.selectedHabitId != null) {
                resolvedHabitName ?: state.selectedHabitName
            } else {
                null
            }
            _snapshot.value = if (state.hasActiveSession) {
                state.copy(
                    ambientSound = updatedSound,
                    ambientVolume = updatedVolume,
                    selectedHabitName = updatedHabitName
                )
            } else {
                val safeSeconds = defaultSecondsForMode.coerceAtLeast(1)
                state.copy(
                    totalSeconds = safeSeconds,
                    remainingSeconds = safeSeconds,
                    ambientSound = updatedSound,
                    ambientVolume = updatedVolume,
                    selectedHabitName = updatedHabitName
                )
            }
        }
    }

    fun selectModeIdle(mode: PomodoroMode, totalSecondsForMode: Int): PomodoroServiceSnapshot {
        synchronized(lock) {
            val safeSeconds = totalSecondsForMode.coerceAtLeast(1)
            val nextToken = ++tokenCounter
            val nextSeq = ++seqCounter
            val updated = _snapshot.value.copy(
                mode = mode,
                totalSeconds = safeSeconds,
                remainingSeconds = safeSeconds,
                isRunning = false,
                hasActiveSession = false,
                sessionToken = nextToken,
                commandSeq = nextSeq
            )
            _snapshot.value = updated
            return updated
        }
    }

    fun selectHabit(habitId: Long?, habitName: String?): PomodoroServiceSnapshot {
        synchronized(lock) {
            val updated = _snapshot.value.copy(
                selectedHabitId = habitId,
                selectedHabitName = if (habitId == null) null else habitName
            )
            _snapshot.value = updated
            return updated
        }
    }

    fun clearDeletedHabitIfMatches(deletedHabitId: Long) {
        synchronized(lock) {
            val state = _snapshot.value
            if (state.selectedHabitId == deletedHabitId) {
                _snapshot.value = state.copy(
                    selectedHabitId = null,
                    selectedHabitName = null
                )
            }
        }
    }

    fun applyStarted(
        mode: PomodoroMode,
        totalSeconds: Int,
        remainingSeconds: Int,
        habitId: Long?,
        habitName: String?,
        ambientSound: AmbientSound,
        ambientVolume: Float
    ): PomodoroServiceSnapshot {
        synchronized(lock) {
            val current = _snapshot.value
            val safeTotal = totalSeconds.coerceAtLeast(1)
            val safeRemaining = remainingSeconds.coerceIn(1, safeTotal)
            val isSameResumedSession =
                current.hasActiveSession && current.mode == mode && current.sessionToken > 0L
            val nextToken = if (isSameResumedSession) current.sessionToken else ++tokenCounter
            val nextSeq = ++seqCounter
            val updated = current.copy(
                mode = mode,
                totalSeconds = safeTotal,
                remainingSeconds = safeRemaining,
                isRunning = true,
                hasActiveSession = true,
                selectedHabitId = habitId,
                selectedHabitName = if (habitId == null) null else habitName,
                ambientSound = ambientSound,
                ambientVolume = ambientVolume.coerceIn(0f, 1f),
                sessionToken = nextToken,
                commandSeq = nextSeq
            )
            _snapshot.value = updated
            return updated
        }
    }

    fun applyResumed(): PomodoroServiceSnapshot? {
        synchronized(lock) {
            val state = _snapshot.value
            if (!state.hasActiveSession || state.remainingSeconds <= 0) return null
            val nextToken = if (state.sessionToken > 0L) state.sessionToken else ++tokenCounter
            val nextSeq = ++seqCounter
            val updated = state.copy(
                isRunning = true,
                sessionToken = nextToken,
                commandSeq = nextSeq
            )
            _snapshot.value = updated
            return updated
        }
    }

    fun applyTick(newRemainingSeconds: Int, expectedSessionToken: Long? = null): Boolean {
        synchronized(lock) {
            val state = _snapshot.value
            if (!state.isRunning || !state.hasActiveSession) return false
            if (expectedSessionToken != null && state.sessionToken != expectedSessionToken) return false
            _snapshot.value = state.copy(
                remainingSeconds = newRemainingSeconds.coerceIn(0, state.totalSeconds)
            )
            return true
        }
    }

    fun applyPaused(): PomodoroServiceSnapshot? {
        synchronized(lock) {
            val state = _snapshot.value
            if (!state.hasActiveSession) return null
            val nextSeq = ++seqCounter
            val updated = state.copy(
                isRunning = false,
                commandSeq = nextSeq
            )
            _snapshot.value = updated
            return updated
        }
    }

    fun applyAudio(ambientSound: AmbientSound, ambientVolume: Float): PomodoroServiceSnapshot {
        synchronized(lock) {
            val updated = _snapshot.value.copy(
                ambientSound = ambientSound,
                ambientVolume = ambientVolume.coerceIn(0f, 1f)
            )
            _snapshot.value = updated
            return updated
        }
    }

    fun applyStopped(resetTotalSeconds: Int? = null): PomodoroServiceSnapshot {
        synchronized(lock) {
            val state = _snapshot.value
            val safeTotal = (resetTotalSeconds ?: state.totalSeconds).coerceAtLeast(1)
            val nextToken = ++tokenCounter
            val nextSeq = ++seqCounter
            val updated = state.copy(
                totalSeconds = safeTotal,
                remainingSeconds = safeTotal,
                isRunning = false,
                hasActiveSession = false,
                sessionToken = nextToken,
                commandSeq = nextSeq
            )
            _snapshot.value = updated
            return updated
        }
    }

    fun rollbackFailedStart(dispatchedSeq: Long, wasResuming: Boolean) {
        synchronized(lock) {
            val state = _snapshot.value
            if (state.commandSeq != dispatchedSeq) return
            val nextSeq = ++seqCounter
            _snapshot.value = if (wasResuming && state.hasActiveSession) {
                state.copy(isRunning = false, commandSeq = nextSeq)
            } else {
                state.copy(
                    isRunning = false,
                    hasActiveSession = false,
                    remainingSeconds = state.totalSeconds,
                    commandSeq = nextSeq
                )
            }
        }
    }

    fun tryClaimCompletion(expectedSessionToken: Long): PomodoroServiceSnapshot? {
        synchronized(lock) {
            val state = _snapshot.value
            if (!state.hasActiveSession || state.sessionToken <= 0L) return null
            if (state.sessionToken != expectedSessionToken) return null
            if (expectedSessionToken <= lastClaimedCompletionToken) return null

            lastClaimedCompletionToken = expectedSessionToken
            val durationLabel = PomodoroTimerMath.formatDurationSummary(state.totalSeconds)
            val habitSuffix = state.selectedHabitName?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            val nextSeq = ++seqCounter

            _snapshot.value = state.copy(
                remainingSeconds = state.totalSeconds,
                isRunning = false,
                hasActiveSession = false,
                completedEventId = state.completedEventId + 1L,
                lastCompletedMessage = "Đã hoàn thành phiên ${state.mode.labelVi} $durationLabel$habitSuffix!",
                commandSeq = nextSeq
            )
            return state
        }
    }

    fun syncIdleDurationForToken(
        expectedToken: Long,
        resetTotalSeconds: Int,
        expectedMode: PomodoroMode? = null
    ) {
        synchronized(lock) {
            val state = _snapshot.value
            if (state.hasActiveSession || state.sessionToken != expectedToken) return
            if (expectedMode != null && state.mode != expectedMode) return
            val safeTotal = resetTotalSeconds.coerceAtLeast(1)
            _snapshot.value = state.copy(
                totalSeconds = safeTotal,
                remainingSeconds = safeTotal
            )
        }
    }

    fun applyCompleted(
        completedMode: PomodoroMode,
        completedMinutes: Int,
        resetTotalSeconds: Int? = null
    ) {
        synchronized(lock) {
            val state = _snapshot.value
            val safeTotal = (resetTotalSeconds ?: state.totalSeconds).coerceAtLeast(1)
            val habitSuffix = state.selectedHabitName?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            lastClaimedCompletionToken = maxOf(lastClaimedCompletionToken, state.sessionToken)
            val nextSeq = ++seqCounter
            _snapshot.value = state.copy(
                mode = completedMode,
                totalSeconds = safeTotal,
                remainingSeconds = safeTotal,
                isRunning = false,
                hasActiveSession = false,
                completedEventId = state.completedEventId + 1L,
                lastCompletedMessage = "Đã hoàn thành phiên ${completedMode.labelVi} ${completedMinutes} phút$habitSuffix!",
                commandSeq = nextSeq
            )
        }
    }

    fun isStaleCommandSeq(incomingCommandSeq: Long): Boolean {
        if (incomingCommandSeq <= 0L) return false
        synchronized(lock) {
            return incomingCommandSeq < _snapshot.value.commandSeq
        }
    }

    fun clearCompletedMessage() {
        synchronized(lock) {
            _snapshot.value = _snapshot.value.copy(lastCompletedMessage = null)
        }
    }
}

/**
 * Singleton dùng trong ứng dụng Android thực tế để Service và ViewModel chia sẻ cùng một nguồn trạng thái.
 */
object PomodoroRuntimeStore : PomodoroStateHolder()
