package com.example.focusflow.feature_settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.focusflow.core.data.preferences.AccentColor
import com.example.focusflow.core.data.preferences.ThemeMode
import com.example.focusflow.core.data.preferences.UserPreferencesRepository
import com.example.focusflow.core.data.repository.FocusFlowRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val repository: FocusFlowRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            preferencesRepository.userPreferencesFlow.collect { prefs ->
                _uiState.update { it.copy(preferences = prefs) }
            }
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.updateThemeMode(mode) }
    }

    fun updateAccentColor(accent: AccentColor) {
        viewModelScope.launch { preferencesRepository.updateAccentColor(accent) }
    }

    fun updatePomodoroDurations(focus: Int, shortBreak: Int, longBreak: Int) {
        viewModelScope.launch {
            preferencesRepository.updatePomodoroDurations(focus, shortBreak, longBreak)
            _uiState.update { it.copy(statusMessage = "Đã lưu thời gian Pomodoro") }
        }
    }

    fun seedDemoData() {
        viewModelScope.launch {
            repository.seedDemoData()
            _uiState.update { it.copy(statusMessage = "Đã nạp dữ liệu mẫu (nếu DB đang trống)") }
        }
    }

    suspend fun buildBackupJson(): String {
        val payload = BackupPayload(
            habits = repository.getAllHabitsOnce(),
            logs = repository.getAllLogsOnce(),
            sessions = repository.getAllSessionsOnce()
        )
        return BackupManager.toJsonString(payload)
    }

    fun restoreFromBackupJson(json: String) {
        viewModelScope.launch {
            runCatching {
                val payload = BackupManager.fromJsonString(json)
                repository.replaceAllData(payload.habits, payload.logs, payload.sessions)
            }.onSuccess {
                _uiState.update { it.copy(statusMessage = "Khôi phục dữ liệu thành công!") }
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = "Lỗi khôi phục: ${err.message}") }
            }
        }
    }

    fun notifyMessage(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    class Factory(
        private val repository: FocusFlowRepository,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(repository, preferencesRepository) as T
        }
    }
}
