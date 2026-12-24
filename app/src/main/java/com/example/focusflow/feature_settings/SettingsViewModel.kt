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
            notifyMessage("Đã lưu thời gian Pomodoro")
        }
    }

    fun seedDemoData() {
        viewModelScope.launch {
            val seeded = repository.seedDemoData()
            if (seeded) {
                notifyMessage("Đã nạp dữ liệu mẫu thành công!")
            } else {
                notifyMessage("Dữ liệu hiện đang có sẵn. Hãy xóa dữ liệu trước nếu muốn nạp lại mẫu.")
            }
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllData()
            notifyMessage("Đã xóa toàn bộ thói quen và lịch sử phiên.")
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

    suspend fun buildCsvReport(): String {
        val payload = BackupPayload(
            habits = repository.getAllHabitsOnce(),
            logs = repository.getAllLogsOnce(),
            sessions = repository.getAllSessionsOnce()
        )
        return BackupManager.toCsvReport(payload)
    }

    fun prepareRestoreFromJson(json: String) {
        runCatching {
            BackupManager.fromJsonString(json)
        }.onSuccess { payload ->
            _uiState.update {
                it.copy(
                    pendingRestore = PendingRestorePreview(
                        payload = payload,
                        habitsCount = payload.habits.size,
                        logsCount = payload.logs.size,
                        sessionsCount = payload.sessions.size
                    )
                )
            }
        }.onFailure { err ->
            notifyMessage(err.message ?: "File JSON không hợp lệ.", isError = true)
        }
    }

    fun confirmRestore() {
        val preview = _uiState.value.pendingRestore ?: return
        _uiState.update { it.copy(pendingRestore = null) }

        viewModelScope.launch {
            runCatching {
                repository.replaceAllData(
                    habits = preview.payload.habits,
                    logs = preview.payload.logs,
                    sessions = preview.payload.sessions
                )
            }.onSuccess {
                notifyMessage("Khôi phục dữ liệu thành công!")
            }.onFailure { err ->
                notifyMessage("Lỗi khôi phục: ${err.message}", isError = true)
            }
        }
    }

    fun cancelRestore() {
        _uiState.update { it.copy(pendingRestore = null) }
    }

    fun notifyMessage(message: String, isError: Boolean = false) {
        _uiState.update { it.copy(statusMessage = message, isErrorMessage = isError) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null, isErrorMessage = false) }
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
