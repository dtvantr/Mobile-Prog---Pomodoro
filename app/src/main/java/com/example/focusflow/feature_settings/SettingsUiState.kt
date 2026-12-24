package com.example.focusflow.feature_settings

import com.example.focusflow.core.data.preferences.UserPreferences

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val statusMessage: String? = null,
    val isErrorMessage: Boolean = false
)
