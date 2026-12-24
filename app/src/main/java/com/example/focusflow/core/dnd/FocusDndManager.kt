package com.example.focusflow.core.dnd

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.provider.Settings

sealed interface DndAction {
    data object None : DndAction
    data class EnableDnd(val targetFilter: Int, val savePreviousFilter: Int) : DndAction
    data class RestoreDnd(val restoreToFilter: Int) : DndAction
}

/**
 * Pure-Kotlin state machine deciding when FocusFlow should toggle Do Not Disturb
 * so user's manual DND is never accidentally overwritten or left stuck on.
 */
object FocusDndLogic {
    const val FILTER_ALL = NotificationManager.INTERRUPTION_FILTER_ALL
    const val FILTER_PRIORITY = NotificationManager.INTERRUPTION_FILTER_PRIORITY

    fun decide(
        shouldEnableDnd: Boolean,
        hasPermission: Boolean,
        currentFilter: Int,
        managedPreviousFilter: Int?
    ): DndAction {
        if (shouldEnableDnd) {
            if (!hasPermission) return DndAction.None
            if (managedPreviousFilter != null) return DndAction.None
            // Không đè nếu người dùng đã tự bật Không làm phiền từ trước
            if (currentFilter != FILTER_ALL) return DndAction.None
            return DndAction.EnableDnd(
                targetFilter = FILTER_PRIORITY,
                savePreviousFilter = currentFilter
            )
        } else {
            if (managedPreviousFilter == null || !hasPermission) return DndAction.None
            return DndAction.RestoreDnd(restoreToFilter = managedPreviousFilter)
        }
    }
}

class FocusDndManager(context: Context) {

    private val appContext = context.applicationContext
    private val notificationManager = appContext.getSystemService(NotificationManager::class.java)
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun hasPolicyAccess(): Boolean {
        return notificationManager?.isNotificationPolicyAccessGranted == true
    }

    fun syncForFocusSession(shouldEnableDnd: Boolean) {
        val manager = notificationManager ?: return
        val hasPermission = manager.isNotificationPolicyAccessGranted
        val storedPrev = getStoredPreviousFilter()

        if (!hasPermission && !shouldEnableDnd && storedPrev != null) {
            clearStoredPreviousFilter()
            return
        }

        val currentFilter = runCatching { manager.currentInterruptionFilter }
            .getOrDefault(NotificationManager.INTERRUPTION_FILTER_ALL)

        when (
            val action = FocusDndLogic.decide(
                shouldEnableDnd = shouldEnableDnd,
                hasPermission = hasPermission,
                currentFilter = currentFilter,
                managedPreviousFilter = storedPrev
            )
        ) {
            DndAction.None -> Unit
            is DndAction.EnableDnd -> {
                val applied = runCatching {
                    manager.setInterruptionFilter(action.targetFilter)
                    true
                }.getOrDefault(false)
                if (applied) {
                    savePreviousFilter(action.savePreviousFilter)
                }
            }
            is DndAction.RestoreDnd -> {
                clearStoredPreviousFilter()
                runCatching {
                    manager.setInterruptionFilter(action.restoreToFilter)
                }
            }
        }
    }

    fun restoreIfOrphaned(isFocusActivelyRunning: Boolean) {
        if (!isFocusActivelyRunning && getStoredPreviousFilter() != null) {
            syncForFocusSession(shouldEnableDnd = false)
        }
    }

    private fun getStoredPreviousFilter(): Int? {
        return if (prefs.contains(KEY_PREVIOUS_FILTER)) {
            prefs.getInt(KEY_PREVIOUS_FILTER, NotificationManager.INTERRUPTION_FILTER_ALL)
        } else {
            null
        }
    }

    private fun savePreviousFilter(filter: Int) {
        prefs.edit().putInt(KEY_PREVIOUS_FILTER, filter).commit()
    }

    private fun clearStoredPreviousFilter() {
        prefs.edit().remove(KEY_PREVIOUS_FILTER).commit()
    }

    companion object {
        private const val PREFS_NAME = "focus_dnd_state"
        private const val KEY_PREVIOUS_FILTER = "previous_interruption_filter"

        fun createPolicySettingsIntent(): Intent {
            return Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        }
    }
}
