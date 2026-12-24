package com.example.focusflow.feature_pomodoro

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.focusflow.core.data.local.PomodoroMode
import com.example.focusflow.core.data.preferences.AmbientSound
import com.example.focusflow.feature_pomodoro.service.PomodoroRuntimeStore
import com.example.focusflow.feature_pomodoro.service.PomodoroServiceSnapshot
import com.example.focusflow.feature_pomodoro.service.PomodoroStateHolder
import com.example.focusflow.feature_pomodoro.service.PomodoroTimerService
import kotlinx.coroutines.flow.StateFlow

interface PomodoroEngineController {
    val snapshot: StateFlow<PomodoroServiceSnapshot>

    fun startOrResume(
        mode: PomodoroMode,
        totalSeconds: Int,
        remainingSeconds: Int,
        habitId: Long?,
        habitName: String?,
        ambientSound: AmbientSound,
        ambientVolume: Float
    )

    fun pause()

    fun stopAndReset(mode: PomodoroMode, defaultSecondsForMode: Int)

    fun selectHabit(habitId: Long?, habitName: String?)

    fun updateAudio(ambientSound: AmbientSound, ambientVolume: Float, notifyService: Boolean = true)

    fun syncIdlePreferences(
        defaultSecondsForMode: Int,
        ambientSound: AmbientSound,
        ambientVolume: Float,
        resolvedHabitName: String?,
        syncAudioFromPrefs: Boolean = true
    )

    fun clearCompletedMessage()
}

class AndroidPomodoroEngineController(
    context: Context,
    private val stateHolder: PomodoroStateHolder = PomodoroRuntimeStore
) : PomodoroEngineController {

    private val appContext = context.applicationContext

    override val snapshot: StateFlow<PomodoroServiceSnapshot> = stateHolder.snapshot

    override fun startOrResume(
        mode: PomodoroMode,
        totalSeconds: Int,
        remainingSeconds: Int,
        habitId: Long?,
        habitName: String?,
        ambientSound: AmbientSound,
        ambientVolume: Float
    ) {
        val current = stateHolder.snapshot.value
        val wasResuming = current.hasActiveSession && !current.isRunning && current.mode == mode
        val updated = stateHolder.applyStarted(
            mode = mode,
            totalSeconds = totalSeconds,
            remainingSeconds = remainingSeconds,
            habitId = habitId,
            habitName = habitName,
            ambientSound = ambientSound,
            ambientVolume = ambientVolume
        )

        val intent = Intent(appContext, PomodoroTimerService::class.java).apply {
            action = if (wasResuming) PomodoroTimerService.ACTION_RESUME else PomodoroTimerService.ACTION_START
            putExtra(PomodoroTimerService.EXTRA_MODE, updated.mode.name)
            putExtra(PomodoroTimerService.EXTRA_TOTAL_SECONDS, updated.totalSeconds)
            putExtra(PomodoroTimerService.EXTRA_REMAINING_SECONDS, updated.remainingSeconds)
            putExtra(PomodoroTimerService.EXTRA_HABIT_ID, updated.selectedHabitId ?: -1L)
            putExtra(PomodoroTimerService.EXTRA_HABIT_NAME, updated.selectedHabitName)
            putExtra(PomodoroTimerService.EXTRA_AMBIENT_SOUND, updated.ambientSound.name)
            putExtra(PomodoroTimerService.EXTRA_AMBIENT_VOLUME, updated.ambientVolume)
            putExtra(PomodoroTimerService.EXTRA_COMMAND_SEQ, updated.commandSeq)
            putExtra(PomodoroTimerService.EXTRA_SESSION_TOKEN, updated.sessionToken)
            putExtra(PomodoroTimerService.EXTRA_EXPECT_FOREGROUND, true)
        }

        val started = runCatching {
            ContextCompat.startForegroundService(appContext, intent)
        }
        if (started.isFailure) {
            stateHolder.rollbackFailedStart(
                dispatchedSeq = updated.commandSeq,
                wasResuming = wasResuming
            )
        }
    }

    override fun pause() {
        val paused = stateHolder.applyPaused() ?: return
        dispatchIfServiceMayExist(PomodoroTimerService.ACTION_PAUSE) {
            putExtra(PomodoroTimerService.EXTRA_COMMAND_SEQ, paused.commandSeq)
            putExtra(PomodoroTimerService.EXTRA_SESSION_TOKEN, paused.sessionToken)
        }
    }

    override fun stopAndReset(mode: PomodoroMode, defaultSecondsForMode: Int) {
        val wasActive = stateHolder.snapshot.value.hasActiveSession
        val stopped = stateHolder.selectModeIdle(mode, defaultSecondsForMode)
        if (wasActive) {
            dispatchIfServiceMayExist(PomodoroTimerService.ACTION_STOP) {
                putExtra(PomodoroTimerService.EXTRA_TOTAL_SECONDS, stopped.totalSeconds)
                putExtra(PomodoroTimerService.EXTRA_COMMAND_SEQ, stopped.commandSeq)
            }
        }
    }

    override fun selectHabit(habitId: Long?, habitName: String?) {
        val updated = stateHolder.selectHabit(habitId, habitName)
        if (updated.hasActiveSession) {
            dispatchIfServiceMayExist(PomodoroTimerService.ACTION_UPDATE_HABIT) {
                putExtra(PomodoroTimerService.EXTRA_HABIT_ID, habitId ?: -1L)
                putExtra(PomodoroTimerService.EXTRA_HABIT_NAME, habitName)
                putExtra(PomodoroTimerService.EXTRA_SESSION_TOKEN, updated.sessionToken)
            }
        }
    }

    override fun updateAudio(
        ambientSound: AmbientSound,
        ambientVolume: Float,
        notifyService: Boolean
    ) {
        val updated = stateHolder.applyAudio(ambientSound, ambientVolume)
        if (notifyService && updated.hasActiveSession) {
            dispatchIfServiceMayExist(PomodoroTimerService.ACTION_UPDATE_AUDIO) {
                putExtra(PomodoroTimerService.EXTRA_AMBIENT_SOUND, updated.ambientSound.name)
                putExtra(PomodoroTimerService.EXTRA_AMBIENT_VOLUME, updated.ambientVolume)
                putExtra(PomodoroTimerService.EXTRA_SESSION_TOKEN, updated.sessionToken)
            }
        }
    }

    override fun syncIdlePreferences(
        defaultSecondsForMode: Int,
        ambientSound: AmbientSound,
        ambientVolume: Float,
        resolvedHabitName: String?,
        syncAudioFromPrefs: Boolean
    ) {
        stateHolder.syncIdlePreferences(
            defaultSecondsForMode = defaultSecondsForMode,
            ambientSound = ambientSound,
            ambientVolume = ambientVolume,
            resolvedHabitName = resolvedHabitName,
            syncAudioFromPrefs = syncAudioFromPrefs
        )
    }

    override fun clearCompletedMessage() {
        stateHolder.clearCompletedMessage()
    }

    private fun dispatchIfServiceMayExist(actionName: String, configure: Intent.() -> Unit = {}) {
        val intent = Intent(appContext, PomodoroTimerService::class.java).apply {
            action = actionName
            configure()
        }
        runCatching { appContext.startService(intent) }
    }
}
