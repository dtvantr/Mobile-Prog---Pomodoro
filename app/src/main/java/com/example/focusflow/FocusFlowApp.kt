package com.example.focusflow

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.example.focusflow.core.data.local.PomodoroMode
import com.example.focusflow.core.di.AppContainer
import com.example.focusflow.core.dnd.FocusDndManager
import com.example.focusflow.feature_pomodoro.service.PomodoroRuntimeStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FocusFlowApp : Application() {
    lateinit var appContainer: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        appContainer = AppContainer(this)
        createNotificationChannels()
        val snap = PomodoroRuntimeStore.snapshot.value
        FocusDndManager(this).restoreIfOrphaned(snap.isRunning && snap.mode == PomodoroMode.FOCUS)
        seedInitialDemoDataIfNeeded()
    }

    private fun seedInitialDemoDataIfNeeded() {
        appScope.launch {
            runCatching {
                if (!appContainer.preferencesRepository.isInitialDemoSeeded()) {
                    appContainer.repository.seedDemoData()
                    appContainer.preferencesRepository.markInitialDemoSeeded()
                }
            }
        }
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java)

        val pomodoroChannel = NotificationChannel(
            CHANNEL_POMODORO,
            "Bộ đếm Pomodoro",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Hiển thị đồng hồ đếm ngược Pomodoro khi chạy nền"
        }

        val habitChannel = NotificationChannel(
            CHANNEL_HABIT_REMINDER,
            "Nhắc nhở thói quen",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Thông báo nhắc nhở thực hiện thói quen đúng giờ"
        }

        manager.createNotificationChannel(pomodoroChannel)
        manager.createNotificationChannel(habitChannel)
    }

    companion object {
        const val CHANNEL_POMODORO = "pomodoro_timer_channel"
        const val CHANNEL_HABIT_REMINDER = "habit_reminder_channel"
    }
}
