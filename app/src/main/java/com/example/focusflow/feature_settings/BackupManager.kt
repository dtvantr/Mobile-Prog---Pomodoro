package com.example.focusflow.feature_settings

import com.example.focusflow.core.data.local.HabitEntity
import com.example.focusflow.core.data.local.HabitLogEntity
import com.example.focusflow.core.data.local.PomodoroSessionEntity
import org.json.JSONArray
import org.json.JSONObject

data class BackupPayload(
    val habits: List<HabitEntity>,
    val logs: List<HabitLogEntity>,
    val sessions: List<PomodoroSessionEntity>
)

/**
 * Thành viên 3 sở hữu logic Sao lưu & Khôi phục JSON (dùng org.json có sẵn trong Android SDK).
 *
 * TODO (TV3 - Nâng cao):
 * - Bổ sung xuất báo cáo dạng CSV nếu muốn mở rộng thêm.
 * - Thêm kiểm tra phiên bản backup & thông báo lỗi chi tiết khi file JSON không hợp lệ.
 */
object BackupManager {

    fun toJsonString(payload: BackupPayload): String {
        val root = JSONObject()
        root.put("version", 1)

        val habitsArr = JSONArray()
        payload.habits.forEach { h ->
            habitsArr.put(
                JSONObject().apply {
                    put("id", h.id)
                    put("name", h.name)
                    put("description", h.description)
                    put("iconKey", h.iconKey)
                    put("colorHex", h.colorHex)
                    put("targetDaysMask", h.targetDaysMask)
                    put("reminderHour", h.reminderHour ?: JSONObject.NULL)
                    put("reminderMinute", h.reminderMinute ?: JSONObject.NULL)
                    put("isReminderEnabled", h.isReminderEnabled)
                    put("isArchived", h.isArchived)
                    put("createdAt", h.createdAt)
                }
            )
        }
        root.put("habits", habitsArr)

        val logsArr = JSONArray()
        payload.logs.forEach { l ->
            logsArr.put(
                JSONObject().apply {
                    put("id", l.id)
                    put("habitId", l.habitId)
                    put("date", l.date)
                    put("completedAt", l.completedAt)
                }
            )
        }
        root.put("logs", logsArr)

        val sessionsArr = JSONArray()
        payload.sessions.forEach { s ->
            sessionsArr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("habitId", s.habitId ?: JSONObject.NULL)
                    put("mode", s.mode)
                    put("durationMinutes", s.durationMinutes)
                    put("date", s.date)
                    put("completedAt", s.completedAt)
                }
            )
        }
        root.put("sessions", sessionsArr)

        return root.toString(2)
    }

    fun fromJsonString(json: String): BackupPayload {
        val root = JSONObject(json)
        val habitsArr = root.getJSONArray("habits")
        val logsArr = root.getJSONArray("logs")
        val sessionsArr = root.getJSONArray("sessions")

        val habits = buildList {
            for (i in 0 until habitsArr.length()) {
                val obj = habitsArr.getJSONObject(i)
                add(
                    HabitEntity(
                        id = obj.getLong("id"),
                        name = obj.getString("name"),
                        description = obj.optString("description", ""),
                        iconKey = obj.optString("iconKey", "star"),
                        colorHex = obj.optLong("colorHex", 0xFF4F46E5),
                        targetDaysMask = obj.optString("targetDaysMask", "1111111"),
                        reminderHour = if (obj.isNull("reminderHour")) null else obj.getInt("reminderHour"),
                        reminderMinute = if (obj.isNull("reminderMinute")) null else obj.getInt("reminderMinute"),
                        isReminderEnabled = obj.optBoolean("isReminderEnabled", false),
                        isArchived = obj.optBoolean("isArchived", false),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
        }

        val logs = buildList {
            for (i in 0 until logsArr.length()) {
                val obj = logsArr.getJSONObject(i)
                add(
                    HabitLogEntity(
                        id = obj.getLong("id"),
                        habitId = obj.getLong("habitId"),
                        date = obj.getString("date"),
                        completedAt = obj.optLong("completedAt", System.currentTimeMillis())
                    )
                )
            }
        }

        val sessions = buildList {
            for (i in 0 until sessionsArr.length()) {
                val obj = sessionsArr.getJSONObject(i)
                add(
                    PomodoroSessionEntity(
                        id = obj.getLong("id"),
                        habitId = if (obj.isNull("habitId")) null else obj.getLong("habitId"),
                        mode = obj.getString("mode"),
                        durationMinutes = obj.getInt("durationMinutes"),
                        date = obj.getString("date"),
                        completedAt = obj.optLong("completedAt", System.currentTimeMillis())
                    )
                )
            }
        }

        return BackupPayload(habits = habits, logs = logs, sessions = sessions)
    }
}
