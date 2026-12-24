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

    fun updateAutoDndEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateAutoDndEnabled(enabled)
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllData()
            notifyMessage("Đã xóa toàn bộ thói quen và lịch sử phiên.")
        }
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
