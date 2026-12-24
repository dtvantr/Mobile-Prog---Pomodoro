package com.example.focusflow.feature_pomodoro

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.focusflow.core.data.local.HabitEntity
import com.example.focusflow.core.data.local.PomodoroMode
import com.example.focusflow.core.data.preferences.AmbientSound
import com.example.focusflow.core.data.preferences.UserPreferences
import com.example.focusflow.core.data.preferences.UserPreferencesRepository
import com.example.focusflow.core.data.repository.FocusFlowRepository
import com.example.focusflow.core.util.DateUtils
import com.example.focusflow.feature_pomodoro.service.PomodoroTimerMath
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Thành viên 1 phụ trách module Pomodoro.
 * Điều phối giữa UI Compose, Preferences DataStore, Room và PomodoroTimerService chạy nền.
 */
class PomodoroViewModel(
    private val repository: FocusFlowRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val engineController: PomodoroEngineController
) : ViewModel() {

    private val _uiState = MutableStateFlow(PomodoroUiState())
    val uiState: StateFlow<PomodoroUiState> = _uiState.asStateFlow()

    @Volatile
    private var latestPrefs = UserPreferences()

    @Volatile
    private var latestHabits: List<HabitEntity> = emptyList()

    private var isDraggingVolume = false
    private var lastDispatchedServiceVolume = -1f
    private var audioPersistJob: Job? = null

    init {
        // Một nguồn duy nhất cập nhật cấu hình DataStore/Habits vào engine khi rảnh (hoặc khi chưa đè âm lượng)
        viewModelScope.launch {
            combine(
                preferencesRepository.userPreferencesFlow,
                repository.observeActiveHabits()
            ) { prefs, habits ->
                prefs to habits
            }.collect { (prefs, habits) ->
                latestPrefs = prefs
                latestHabits = habits
                val engineSnap = engineController.snapshot.value
                val defaultSec = PomodoroTimerMath.secondsForMode(engineSnap.mode, prefs)
                val selectedHabitName = engineSnap.selectedHabitId
                    ?.let { id -> habits.firstOrNull { it.id == id }?.name }
                val allowAudioSync = !isDraggingVolume && audioPersistJob?.isActive != true
                engineController.syncIdlePreferences(
                    defaultSecondsForMode = defaultSec,
                    ambientSound = prefs.ambientSound,
                    ambientVolume = prefs.ambientVolume,
                    resolvedHabitName = selectedHabitName,
                    syncAudioFromPrefs = allowAudioSync
                )
            }
        }

        // Hợp nhất trạng thái Service, thói quen, cài đặt DND và thống kê hôm nay ra UI không gây trễ DataStore lên Slider
        viewModelScope.launch {
            combine(
                repository.observeActiveHabits(),
                repository.observeSessionsSince(DateUtils.todayIso()),
                engineController.snapshot,
                preferencesRepository.userPreferencesFlow
            ) { habits, todaySessions, engine, prefs ->
                val currentDayIso = DateUtils.todayIso()
                val focusCount = todaySessions.count {
                    it.date == currentDayIso && it.mode == PomodoroMode.FOCUS.name
                }
                val habitName = engine.selectedHabitId
                    ?.let { id -> habits.firstOrNull { it.id == id }?.name }
                    ?: engine.selectedHabitName

                PomodoroUiState(
                    mode = engine.mode,
                    totalSeconds = engine.totalSeconds,
                    remainingSeconds = engine.remainingSeconds,
                    isRunning = engine.isRunning,
                    hasActiveSession = engine.hasActiveSession,
                    habits = habits,
                    selectedHabitId = engine.selectedHabitId,
                    selectedHabitName = habitName,
                    ambientSound = engine.ambientSound,
                    ambientVolume = engine.ambientVolume,
                    autoDndEnabled = prefs.autoDndEnabled,
                    focusSeconds = prefs.focusSeconds,
                    shortBreakSeconds = prefs.shortBreakSeconds,
                    longBreakSeconds = prefs.longBreakSeconds,
                    todayFocusSessions = focusCount,
                    completedEventId = engine.completedEventId,
                    completedMessage = engine.lastCompletedMessage
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    fun selectMode(mode: PomodoroMode) {
        val defaultSeconds = PomodoroTimerMath.secondsForMode(mode, latestPrefs)
        engineController.stopAndReset(mode, defaultSeconds)
    }

    fun updateDurationsSeconds(
        focusSeconds: Int,
        shortBreakSeconds: Int,
        longBreakSeconds: Int
    ) {
        viewModelScope.launch {
            preferencesRepository.updatePomodoroDurationsSeconds(
                focusSeconds = focusSeconds,
                shortBreakSeconds = shortBreakSeconds,
                longBreakSeconds = longBreakSeconds
            )
        }
    }

    fun selectHabit(habitId: Long?) {
        val habitName = habitId?.let { id -> latestHabits.firstOrNull { it.id == id }?.name }
        engineController.selectHabit(habitId, habitName)
    }

    fun toggleStartPause() {
        val current = _uiState.value
        if (current.isRunning) {
            pauseTimer()
        } else {
            startTimer()
        }
    }

    fun startTimer() {
        val current = _uiState.value
        if (current.isRunning) return
        val startSeconds = if (current.hasActiveSession && current.remainingSeconds > 0) {
            current.remainingSeconds
        } else {
            current.totalSeconds
        }
        lastDispatchedServiceVolume = current.ambientVolume
        engineController.startOrResume(
            mode = current.mode,
            totalSeconds = current.totalSeconds,
            remainingSeconds = startSeconds,
            habitId = current.selectedHabitId,
            habitName = current.selectedHabitName,
            ambientSound = current.ambientSound,
            ambientVolume = current.ambientVolume
        )
    }

    fun pauseTimer() {
        engineController.pause()
    }

    fun resetTimer() {
        val mode = _uiState.value.mode
        val defaultSeconds = PomodoroTimerMath.secondsForMode(mode, latestPrefs)
        engineController.stopAndReset(mode, defaultSeconds)
    }

    fun selectAmbientSound(sound: AmbientSound) {
        val currentVol = engineController.snapshot.value.ambientVolume
        isDraggingVolume = false
        audioPersistJob?.cancel()
        lastDispatchedServiceVolume = currentVol
        engineController.updateAudio(sound, currentVol, notifyService = true)
        audioPersistJob = viewModelScope.launch {
            preferencesRepository.updateAmbientSound(sound, currentVol)
        }
    }

    fun previewAmbientVolume(volume: Float) {
        val clampedVol = volume.coerceIn(0f, 1f)
        val sound = engineController.snapshot.value.ambientSound
        isDraggingVolume = true
        val shouldNotifyService = lastDispatchedServiceVolume < 0f ||
            abs(clampedVol - lastDispatchedServiceVolume) >= 0.03f
        if (shouldNotifyService) {
            lastDispatchedServiceVolume = clampedVol
        }
        engineController.updateAudio(sound, clampedVol, notifyService = shouldNotifyService)

        audioPersistJob?.cancel()
        audioPersistJob = viewModelScope.launch {
            delay(300L)
            val finalSnap = engineController.snapshot.value
            if (lastDispatchedServiceVolume != finalSnap.ambientVolume) {
                lastDispatchedServiceVolume = finalSnap.ambientVolume
                engineController.updateAudio(finalSnap.ambientSound, finalSnap.ambientVolume, notifyService = true)
            }
            try {
                preferencesRepository.updateAmbientSound(finalSnap.ambientSound, finalSnap.ambientVolume)
            } finally {
                if (isActive) {
                    isDraggingVolume = false
                }
            }
        }
    }

    fun commitAmbientVolume() {
        audioPersistJob?.cancel()
        val snap = engineController.snapshot.value
        lastDispatchedServiceVolume = snap.ambientVolume
        engineController.updateAudio(snap.ambientSound, snap.ambientVolume, notifyService = true)
        audioPersistJob = viewModelScope.launch {
            try {
                preferencesRepository.updateAmbientSound(snap.ambientSound, snap.ambientVolume)
            } finally {
                if (isActive) {
                    isDraggingVolume = false
                }
            }
        }
    }

    fun updateAmbientSound(sound: AmbientSound, volume: Float) {
        val clampedVol = volume.coerceIn(0f, 1f)
        audioPersistJob?.cancel()
        lastDispatchedServiceVolume = clampedVol
        engineController.updateAudio(sound, clampedVol, notifyService = true)
        audioPersistJob = viewModelScope.launch {
            try {
                preferencesRepository.updateAmbientSound(sound, clampedVol)
            } finally {
                if (isActive) {
                    isDraggingVolume = false
                }
            }
        }
    }

    fun clearCompletedMessage() {
        engineController.clearCompletedMessage()
    }

    class Factory(
        private val appContext: Context,
        private val repository: FocusFlowRepository,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PomodoroViewModel(
                repository = repository,
                preferencesRepository = preferencesRepository,
                engineController = AndroidPomodoroEngineController(appContext)
            ) as T
        }
    }
}
