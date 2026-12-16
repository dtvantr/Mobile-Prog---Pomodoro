package com.example.focusflow.feature_pomodoro

import com.example.focusflow.core.data.local.HabitEntity
import com.example.focusflow.core.data.local.PomodoroMode
import com.example.focusflow.core.data.preferences.AmbientSound

data class PomodoroUiState(
    val mode: PomodoroMode = PomodoroMode.FOCUS,
    val totalSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val habits: List<HabitEntity> = emptyList(),
    val selectedHabitId: Long? = null,
    val ambientSound: AmbientSound = AmbientSound.NONE,
    val ambientVolume: Float = 0.5f,
    val todayFocusSessions: Int = 0
) {
    val progress: Float
        get() = if (totalSeconds <= 0) 0f else remainingSeconds.toFloat() / totalSeconds.toFloat()
}
