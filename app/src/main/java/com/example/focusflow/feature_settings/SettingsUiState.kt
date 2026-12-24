package com.example.focusflow.feature_settings

import com.example.focusflow.core.data.preferences.UserPreferences

data class PendingRestorePreview(
    val payload: BackupPayload,
    val habitsCount: Int,
    val logsCount: Int,
    val sessionsCount: Int
)

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val statusMessage: String? = null,
    val isErrorMessage: Boolean = false,
    val pendingRestore: PendingRestorePreview? = null
)
