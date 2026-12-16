package com.example.focusflow

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.focusflow.core.di.AppContainer

class FocusFlowApp : Application() {
    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        appContainer = AppContainer(this)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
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
    }

    companion object {
        const val CHANNEL_POMODORO = "pomodoro_timer_channel"
        const val CHANNEL_HABIT_REMINDER = "habit_reminder_channel"
    }
}
