package com.example.focusflow.feature_pomodoro

import androidx.compose.runtime.Immutable
import com.example.focusflow.core.data.local.HabitEntity
import com.example.focusflow.core.data.local.PomodoroMode
import com.example.focusflow.core.data.preferences.AmbientSound
import com.example.focusflow.feature_pomodoro.service.PomodoroTimerMath

@Immutable
data class PomodoroUiState(
    val mode: PomodoroMode = PomodoroMode.FOCUS,
    val totalSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val hasActiveSession: Boolean = false,
    val habits: List<HabitEntity> = emptyList(),
    val selectedHabitId: Long? = null,
    val selectedHabitName: String? = null,
    val ambientSound: AmbientSound = AmbientSound.NONE,
    val ambientVolume: Float = 0.5f,
    val autoDndEnabled: Boolean = false,
    val focusSeconds: Int = 25 * 60,
    val shortBreakSeconds: Int = 5 * 60,
    val longBreakSeconds: Int = 15 * 60,
    val todayFocusSessions: Int = 0,
    val completedEventId: Long = 0L,
    val completedMessage: String? = null
) {
    val progress: Float
        get() = PomodoroTimerMath.computeProgress(remainingSeconds, totalSeconds)
}
