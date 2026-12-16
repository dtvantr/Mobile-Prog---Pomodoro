package com.example.focusflow.feature_habits.reminder

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.focusflow.FocusFlowApp
import com.example.focusflow.MainActivity
import com.example.focusflow.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * BroadcastReceiver cho Thành viên 2 xử lý nhắc nhở thói quen và nút tick nhanh.
 *
 * TODO (TV2 - Nâng cao):
 * - Viết HabitReminderScheduler dùng AlarmManager để đặt lịch lặp lại mỗi ngày theo giờ người dùng chọn.
 * - Khi người dùng bấm nút "Đã xong" trên Notification, gọi ACTION_COMPLETE_HABIT để đánh dấu hoàn thành ngay.
 */
class HabitReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val habitId = intent.getLongExtra(EXTRA_HABIT_ID, -1L)
        val habitName = intent.getStringExtra(EXTRA_HABIT_NAME) ?: "Thói quen hằng ngày"
        if (habitId <= 0L) return

        when (intent.action) {
            ACTION_COMPLETE_HABIT -> {
                val pendingResult = goAsync()
                val app = context.applicationContext as FocusFlowApp
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        app.appContainer.repository.markHabitCompleted(habitId)
                        val manager = context.getSystemService(NotificationManager::class.java)
                        manager.cancel(habitId.toInt())
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            else -> showReminderNotification(context, habitId, habitName)
        }
    }

    private fun showReminderNotification(context: Context, habitId: Long, habitName: String) {
        val openAppIntent = PendingIntent.getActivity(
            context,
            habitId.toInt(),
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        val completeIntent = PendingIntent.getBroadcast(
            context,
            habitId.toInt() + 10_000,
            Intent(context, HabitReminderReceiver::class.java).apply {
                action = ACTION_COMPLETE_HABIT
                putExtra(EXTRA_HABIT_ID, habitId)
                putExtra(EXTRA_HABIT_NAME, habitName)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, FocusFlowApp.CHANNEL_HABIT_REMINDER)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Đã đến giờ: $habitName")
            .setContentText("Đừng để đứt chuỗi Streak hôm nay nhé!")
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .addAction(0, "Đã hoàn thành", completeIntent)
            .build()

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.notify(habitId.toInt(), notification)
    }

    companion object {
        const val ACTION_SHOW_REMINDER = "com.example.focusflow.ACTION_HABIT_REMINDER"
        const val ACTION_COMPLETE_HABIT = "com.example.focusflow.ACTION_HABIT_COMPLETE"
        const val EXTRA_HABIT_ID = "extra_habit_id"
        const val EXTRA_HABIT_NAME = "extra_habit_name"
    }
}
