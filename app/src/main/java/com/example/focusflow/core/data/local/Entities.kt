package com.example.focusflow.core.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class PomodoroMode(val labelVi: String) {
    FOCUS("Tập trung"),
    SHORT_BREAK("Nghỉ ngắn"),
    LONG_BREAK("Nghỉ dài")
}

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val description: String = "",
    val iconKey: String = "star",
    val colorHex: Long = 0xFF4F46E5,
    val targetDaysMask: String = "1111111",
    val reminderHour: Int? = null,
    val reminderMinute: Int? = null,
    val isReminderEnabled: Boolean = false,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "habit_logs",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["habitId", "date"], unique = true)
    ]
)
data class HabitLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val habitId: Long,
    val date: String,
    val completedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "pomodoro_sessions",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["habitId"]),
        Index(value = ["date"])
    ]
)
data class PomodoroSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val habitId: Long? = null,
    val mode: String,
    val durationMinutes: Int,
    val date: String,
    val completedAt: Long = System.currentTimeMillis()
)
