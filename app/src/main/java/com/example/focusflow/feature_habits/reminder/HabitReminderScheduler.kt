package com.example.focusflow.feature_habits.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.focusflow.core.data.local.HabitEntity
import com.example.focusflow.core.util.DateUtils
import java.time.LocalTime
import java.time.ZonedDateTime

/**
 * Đặt / hủy lịch nhắc nhở cho từng thói quen bằng AlarmManager.
 *
 * Mỗi thói quen chỉ có 1 alarm "một lần" cho lần nhắc kế tiếp. Khi alarm nổ,
 * [HabitReminderReceiver] hiện Notification rồi gọi lại [schedule] để đặt lần kế tiếp.
 * Cách này chạy đúng giờ hơn setRepeating() và tự bỏ qua các ngày không nằm trong targetDaysMask.
 */
class HabitReminderScheduler(context: Context) {

    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(AlarmManager::class.java)

    /** Android 12+ có thể chặn báo thức chính xác; khi đó ta dùng setAndAllowWhileIdle (có thể trễ vài phút). */
    fun canScheduleExactAlarms(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    /**
     * Đặt lịch cho lần nhắc kế tiếp của [habit]. Nếu thói quen đã tắt nhắc nhở,
     * bị lưu trữ hoặc không có ngày mục tiêu nào thì hủy lịch cũ.
     */
    fun schedule(habit: HabitEntity, now: ZonedDateTime = ZonedDateTime.now()) {
        val hour = habit.reminderHour
        val minute = habit.reminderMinute
        if (habit.id <= 0L || !habit.isReminderEnabled || habit.isArchived || hour == null || minute == null) {
            cancel(habit.id)
            return
        }

        val triggerAt = nextTriggerMillis(hour, minute, habit.targetDaysMask, now)
        if (triggerAt == null) {
            cancel(habit.id)
            return
        }

        val pendingIntent = reminderPendingIntent(habit.id, habit.name)
        if (canScheduleExactAlarms()) {
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                return
            } catch (_: SecurityException) {
                // Quyền bị thu hồi giữa chừng -> rơi xuống nhánh không chính xác bên dưới
            }
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
    }

    fun cancel(habitId: Long) {
        if (habitId <= 0L) return
        val existing = PendingIntent.getBroadcast(
            appContext,
            requestCode(habitId),
            Intent(appContext, HabitReminderReceiver::class.java).apply {
                action = HabitReminderReceiver.ACTION_SHOW_REMINDER
            },
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (existing != null) {
            alarmManager.cancel(existing)
            existing.cancel()
        }
    }

    private fun reminderPendingIntent(habitId: Long, habitName: String): PendingIntent =
        PendingIntent.getBroadcast(
            appContext,
            requestCode(habitId),
            Intent(appContext, HabitReminderReceiver::class.java).apply {
                action = HabitReminderReceiver.ACTION_SHOW_REMINDER
                putExtra(HabitReminderReceiver.EXTRA_HABIT_ID, habitId)
                putExtra(HabitReminderReceiver.EXTRA_HABIT_NAME, habitName)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    companion object {
        private fun requestCode(habitId: Long): Int = habitId.toInt()

        /**
         * Thời điểm (epoch millis) của lần nhắc kế tiếp sau [now], chỉ rơi vào ngày có trong [targetDaysMask].
         * Trả về null nếu mask không có ngày nào được chọn.
         */
        fun nextTriggerMillis(
            hour: Int,
            minute: Int,
            targetDaysMask: String,
            now: ZonedDateTime
        ): Long? {
            val time = LocalTime.of(hour, minute)
            for (offset in 0L..7L) {
                val date = now.toLocalDate().plusDays(offset)
                if (!DateUtils.isScheduledForDay(targetDaysMask, date)) continue
                val candidate = ZonedDateTime.of(date, time, now.zone)
                if (candidate.isAfter(now)) return candidate.toInstant().toEpochMilli()
            }
            return null
        }
    }
}
