package com.example.focusflow.feature_pomodoro

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.focusflow.core.data.local.PomodoroMode
import com.example.focusflow.core.data.preferences.AmbientSound
import com.example.focusflow.core.data.preferences.UserPreferences
import com.example.focusflow.core.data.preferences.UserPreferencesRepository
import com.example.focusflow.core.data.repository.FocusFlowRepository
import com.example.focusflow.core.util.DateUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Thành viên 1 phụ trách module Pomodoro.
 *
 * TODO (TV1 - Nâng cao):
 * 1. Đồng bộ bộ đếm với PomodoroTimerService (Foreground Service) để chạy khi thoát app.
 * 2. Tích hợp MediaPlayer phát White Noise (res/raw) và Vibrator khi hết giờ.
 */
class PomodoroViewModel(
    private val repository: FocusFlowRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PomodoroUiState())
    val uiState: StateFlow<PomodoroUiState> = _uiState.asStateFlow()

    private var latestPrefs = UserPreferences()
    private var timerJob: Job? = null

    init {
        viewModelScope.launch {
            combine(
                preferencesRepository.userPreferencesFlow,
                repository.observeActiveHabits(),
                repository.observeSessionsSince(DateUtils.todayIso())
            ) { prefs, habits, todaySessions ->
                Triple(prefs, habits, todaySessions)
            }.collect { (prefs, habits, todaySessions) ->
                latestPrefs = prefs
                val focusCount = todaySessions.count { it.mode == PomodoroMode.FOCUS.name }
                _uiState.update { state ->
                    val updatedTotal = if (!state.isRunning && state.remainingSeconds == state.totalSeconds) {
                        minutesForMode(state.mode, prefs) * 60
                    } else {
                        state.totalSeconds
                    }
                    val updatedRemaining = if (!state.isRunning && state.remainingSeconds == state.totalSeconds) {
                        updatedTotal
                    } else {
                        state.remainingSeconds
                    }
                    state.copy(
                        totalSeconds = updatedTotal,
                        remainingSeconds = updatedRemaining,
                        habits = habits,
                        ambientSound = prefs.ambientSound,
                        ambientVolume = prefs.ambientVolume,
                        todayFocusSessions = focusCount
                    )
                }
            }
        }
    }

    fun selectMode(mode: PomodoroMode) {
        timerJob?.cancel()
        val seconds = minutesForMode(mode, latestPrefs) * 60
        _uiState.update {
            it.copy(
                mode = mode,
                totalSeconds = seconds,
                remainingSeconds = seconds,
                isRunning = false
            )
        }
    }

    fun selectHabit(habitId: Long?) {
        _uiState.update { it.copy(selectedHabitId = habitId) }
    }

    fun toggleStartPause() {
        if (_uiState.value.isRunning) {
            pauseTimer()
        } else {
            startTimer()
        }
    }

    fun startTimer() {
        if (_uiState.value.isRunning) return
        _uiState.update { it.copy(isRunning = true) }

        // TODO (TV1 - Nâng cao): Gọi Context.startForegroundService() tới PomodoroTimerService
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (_uiState.value.remainingSeconds > 0 && _uiState.value.isRunning) {
                delay(1000L)
                _uiState.update { state ->
                    if (!state.isRunning) state else state.copy(remainingSeconds = (state.remainingSeconds - 1).coerceAtLeast(0))
                }
            }
            if (_uiState.value.remainingSeconds == 0 && _uiState.value.isRunning) {
                onTimerCompleted()
            }
        }
    }

    fun pauseTimer() {
        timerJob?.cancel()
        _uiState.update { it.copy(isRunning = false) }
    }

    fun resetTimer() {
        timerJob?.cancel()
        val seconds = minutesForMode(_uiState.value.mode, latestPrefs) * 60
        _uiState.update {
            it.copy(
                totalSeconds = seconds,
                remainingSeconds = seconds,
                isRunning = false
            )
        }
    }

    fun updateAmbientSound(sound: AmbientSound, volume: Float) {
        viewModelScope.launch {
            preferencesRepository.updateAmbientSound(sound, volume)
        }
    }

    private suspend fun onTimerCompleted() {
        val current = _uiState.value
        val completedMinutes = (current.totalSeconds / 60).coerceAtLeast(1)
        repository.recordPomodoroSession(
            habitId = current.selectedHabitId,
            mode = current.mode,
            durationMinutes = completedMinutes
        )
        // TODO (TV1 - Nâng cao): Phát chuông báo / rung & gửi Notification hoàn thành
        resetTimer()
    }

    private fun minutesForMode(mode: PomodoroMode, prefs: UserPreferences): Int = when (mode) {
        PomodoroMode.FOCUS -> prefs.focusMinutes
        PomodoroMode.SHORT_BREAK -> prefs.shortBreakMinutes
        PomodoroMode.LONG_BREAK -> prefs.longBreakMinutes
    }

    class Factory(
        private val repository: FocusFlowRepository,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PomodoroViewModel(repository, preferencesRepository) as T
        }
    }
}
