package com.example.focusflow.feature_pomodoro.service

import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.focusflow.FocusFlowApp
import com.example.focusflow.MainActivity
import com.example.focusflow.R

/**
 * Khung Foreground Service cho Thành viên 1 triển khai đếm ngược chạy nền.
 *
 * TODO (TV1 - Nâng cao):
 * - Nhận ACTION_START / ACTION_PAUSE / ACTION_STOP qua onStartCommand().
 * - Chạy Coroutine timer và gọi startForeground(NOTIFICATION_ID, buildNotification(...)).
 * - Cập nhật Notification mỗi giây với thời gian còn lại + nút Action Tạm dừng / Dừng.
 * - Phát StateFlow hoặc Broadcast về PomodoroViewModel để đồng bộ UI.
 */
class PomodoroTimerService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            ACTION_START -> {
                val notification = buildNotification("Đang tập trung: 25:00")
                startForeground(NOTIFICATION_ID, notification)
            }
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(contentText: String) =
        NotificationCompat.Builder(this, FocusFlowApp.CHANNEL_POMODORO)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("FocusFlow Pomodoro")
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE
                )
            )
            .build()

    companion object {
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.example.focusflow.ACTION_POMODORO_START"
        const val ACTION_PAUSE = "com.example.focusflow.ACTION_POMODORO_PAUSE"
        const val ACTION_STOP = "com.example.focusflow.ACTION_POMODORO_STOP"
    }
}
