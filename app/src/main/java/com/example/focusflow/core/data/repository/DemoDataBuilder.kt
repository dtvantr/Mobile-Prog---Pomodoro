package com.example.focusflow.core.data.repository

import com.example.focusflow.core.data.local.HabitEntity
import com.example.focusflow.core.data.local.PomodoroMode
import com.example.focusflow.core.util.DateUtils
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

data class DemoLogSpec(
    val habitIndex: Int,
    val date: String,
    val completedAt: Long
)

data class DemoSessionSpec(
    val habitIndex: Int?,
    val mode: PomodoroMode,
    val durationMinutes: Int,
    val date: String,
    val completedAt: Long
)

data class DemoDataset(
    val habits: List<HabitEntity>,
    val logs: List<DemoLogSpec>,
    val sessions: List<DemoSessionSpec>
)

/**
 * Tạo dữ liệu mẫu phong phú (60 ngày thói quen + 14 ngày phiên Pomodoro)
 * để các tab Thống kê, Thói quen và Tập trung hiển thị đầy đủ ngay khi mở app.
 */
object DemoDataBuilder {

    fun build(
        today: LocalDate = DateUtils.today(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): DemoDataset {
        val createdAtMillis = timestampFor(today.minusDays(59), LocalTime.of(8, 0), zoneId)

        val habits = listOf(
            HabitEntity(
                name = "Học Android & Kotlin",
                description = "Thực hành Compose 45 phút mỗi ngày",
                iconKey = "code",
                colorHex = 0xFF4F46E5,
                targetDaysMask = "1111110",
                createdAt = createdAtMillis
            ),
            HabitEntity(
                name = "Đọc sách chuyên ngành",
                description = "Ít nhất 20 trang trước khi ngủ",
                iconKey = "book",
                colorHex = 0xFF059669,
                targetDaysMask = "1111111",
                createdAt = createdAtMillis
            ),
            HabitEntity(
                name = "Uống đủ 2L nước",
                description = "Giữ tập trung và sức khỏe",
                iconKey = "water",
                colorHex = 0xFF0284C7,
                targetDaysMask = "1111111",
                createdAt = createdAtMillis
            ),
            HabitEntity(
                name = "Chạy bộ / Thể dục",
                description = "30 phút vận động buổi chiều",
                iconKey = "run",
                colorHex = 0xFFD97706,
                targetDaysMask = "1010100",
                createdAt = createdAtMillis
            )
        )

        val logs = mutableListOf<DemoLogSpec>()
        for (daysAgo in 59 downTo 0) {
            val day = today.minusDays(daysAgo.toLong())
            val iso = DateUtils.toIsoString(day)

            // Habit 0: Học Android (T2..T7), hôm nay chưa tick để user có thể thử tick
            if (daysAgo > 0 && DateUtils.isScheduledForDay(habits[0].targetDaysMask, day)) {
                if (daysAgo in 1..6 || (daysAgo % 4 != 0 && daysAgo % 7 != 0)) {
                    logs += DemoLogSpec(
                        habitIndex = 0,
                        date = iso,
                        completedAt = timestampFor(day, LocalTime.of(20, 30), zoneId)
                    )
                }
            }

            // Habit 1: Đọc sách (mỗi ngày), tạo chuỗi Streak 10 ngày tới hôm nay
            if (daysAgo in 0..9 || daysAgo % 3 != 1) {
                logs += DemoLogSpec(
                    habitIndex = 1,
                    date = iso,
                    completedAt = timestampFor(day, LocalTime.of(21, 45), zoneId)
                )
            }

            // Habit 2: Uống nước (mỗi ngày), tạo chuỗi 5 ngày tới hôm nay
            if (daysAgo in 0..4 || daysAgo % 2 == 0) {
                logs += DemoLogSpec(
                    habitIndex = 2,
                    date = iso,
                    completedAt = timestampFor(day, LocalTime.of(18, 15), zoneId)
                )
            }

            // Habit 3: Chạy bộ (T2, T4, T6), hôm nay để trống nếu trúng lịch
            if (daysAgo > 0 && DateUtils.isScheduledForDay(habits[3].targetDaysMask, day)) {
                if (daysAgo in 1..14 || daysAgo % 6 != 0) {
                    logs += DemoLogSpec(
                        habitIndex = 3,
                        date = iso,
                        completedAt = timestampFor(day, LocalTime.of(17, 40), zoneId)
                    )
                }
            }
        }

        val sessions = mutableListOf<DemoSessionSpec>()
        // 7 ngày gần nhất (index 0 = 6 ngày trước, index 6 = hôm nay)
        val last7DaysFocusCounts = listOf(2, 3, 1, 4, 2, 3, 2)

        for (daysAgo in 13 downTo 0) {
            val day = today.minusDays(daysAgo.toLong())
            val iso = DateUtils.toIsoString(day)
            val focusCount = if (daysAgo <= 6) {
                last7DaysFocusCounts[6 - daysAgo]
            } else {
                if (daysAgo % 2 == 0) 2 else 1
            }

            for (slot in 0 until focusCount) {
                val baseHour = (9 + slot * 3).coerceAtMost(21)

                sessions += DemoSessionSpec(
                    habitIndex = null,
                    mode = PomodoroMode.FOCUS,
                    durationMinutes = 25,
                    date = iso,
                    completedAt = timestampFor(day, LocalTime.of(baseHour, 25), zoneId)
                )

                // Xen kẽ một số phiên nghỉ ngắn / nghỉ dài để bộ lọc "Nghỉ ngơi" có dữ liệu
                if (slot == 0) {
                    val breakMode = if (daysAgo % 2 == 1) PomodoroMode.LONG_BREAK else PomodoroMode.SHORT_BREAK
                    val breakDuration = if (breakMode == PomodoroMode.LONG_BREAK) 15 else 5
                    sessions += DemoSessionSpec(
                        habitIndex = null,
                        mode = breakMode,
                        durationMinutes = breakDuration,
                        date = iso,
                        completedAt = timestampFor(day, LocalTime.of(baseHour, 35), zoneId)
                    )
                }
            }
        }

        return DemoDataset(habits = habits, logs = logs, sessions = sessions)
    }

    private fun timestampFor(date: LocalDate, time: LocalTime, zoneId: ZoneId): Long {
        return ZonedDateTime.of(date, time, zoneId).toInstant().toEpochMilli()
    }
}
