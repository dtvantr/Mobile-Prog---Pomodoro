package com.example.focusflow.feature_settings

import com.example.focusflow.core.data.local.HabitEntity
import com.example.focusflow.core.data.local.HabitLogEntity
import com.example.focusflow.core.data.local.PomodoroMode
import com.example.focusflow.core.data.local.PomodoroSessionEntity
import com.example.focusflow.core.util.DateUtils
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class BackupPayload(
    val habits: List<HabitEntity>,
    val logs: List<HabitLogEntity>,
    val sessions: List<PomodoroSessionEntity>
)

class BackupValidationException(message: String) : IllegalArgumentException(message)

/**
 * Thành viên 3 sở hữu logic Sao lưu, Kiểm tra hợp lệ JSON & Xuất báo cáo CSV.
 */
object BackupManager {

    private const val SUPPORTED_VERSION = 1
    private val DAYS_MASK_REGEX = Regex("^[01]{7}$")

    fun toJsonString(payload: BackupPayload): String {
        val root = JSONObject()
        root.put("version", SUPPORTED_VERSION)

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
        if (json.isBlank()) {
            throw BackupValidationException("File sao lưu đang trống.")
        }

        try {
            val root = JSONObject(json)
            if (!root.has("version")) {
                throw BackupValidationException("Thiếu thông tin phiên bản (version) trong file JSON.")
            }
            val version = root.getInt("version")
            if (version != SUPPORTED_VERSION) {
                throw BackupValidationException("Phiên bản sao lưu v$version không được hỗ trợ (cần v$SUPPORTED_VERSION).")
            }
            if (!root.has("habits") || !root.has("logs") || !root.has("sessions")) {
                throw BackupValidationException("File JSON thiếu dữ liệu habits, logs hoặc sessions.")
            }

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

            return validatePayload(BackupPayload(habits = habits, logs = logs, sessions = sessions))
        } catch (e: BackupValidationException) {
            throw e
        } catch (e: JSONException) {
            throw BackupValidationException("File JSON không đúng cấu trúc FocusFlow: ${e.message}")
        }
    }

    fun validatePayload(payload: BackupPayload): BackupPayload {
        val seenHabitIds = mutableSetOf<Long>()
        val sanitizedHabits = payload.habits.map { habit ->
            if (habit.id <= 0L) {
                throw BackupValidationException("ID thói quen không hợp lệ (${habit.id}).")
            }
            if (!seenHabitIds.add(habit.id)) {
                throw BackupValidationException("Trùng ID thói quen: ${habit.id}.")
            }
            val cleanName = habit.name.trim()
            if (cleanName.isEmpty()) {
                throw BackupValidationException("Thói quen ID ${habit.id} bị trống tên.")
            }
            if (!DAYS_MASK_REGEX.matches(habit.targetDaysMask)) {
                throw BackupValidationException("Lịch lặp của '${cleanName}' phải gồm 7 ký tự 0 hoặc 1.")
            }
            habit.reminderHour?.let { hour ->
                if (hour !in 0..23) {
                    throw BackupValidationException("Giờ nhắc của '${cleanName}' không hợp lệ ($hour).")
                }
            }
            habit.reminderMinute?.let { minute ->
                if (minute !in 0..59) {
                    throw BackupValidationException("Phút nhắc của '${cleanName}' không hợp lệ ($minute).")
                }
            }
            habit.copy(name = cleanName, description = habit.description.trim())
        }

        val validLogs = payload.logs.map { log ->
            if (log.habitId !in seenHabitIds) {
                throw BackupValidationException("Bản ghi log tham chiếu tới thói quen không tồn tại (ID=${log.habitId}).")
            }
            if (runCatching { DateUtils.parseIsoDate(log.date) }.isFailure) {
                throw BackupValidationException("Ngày log không đúng định dạng yyyy-MM-dd: ${log.date}")
            }
            log
        }

        val validModes = PomodoroMode.entries.map { it.name }.toSet()
        val validSessions = payload.sessions.map { session ->
            if (session.mode !in validModes) {
                throw BackupValidationException("Chế độ Pomodoro không hợp lệ: ${session.mode}")
            }
            if (session.durationMinutes !in 1..240) {
                throw BackupValidationException("Thời lượng phiên không hợp lệ: ${session.durationMinutes} phút.")
            }
            if (runCatching { DateUtils.parseIsoDate(session.date) }.isFailure) {
                throw BackupValidationException("Ngày phiên Pomodoro không đúng định dạng yyyy-MM-dd: ${session.date}")
            }
            val cleanHabitId = session.habitId?.takeIf { it in seenHabitIds }
            session.copy(habitId = cleanHabitId)
        }

        return BackupPayload(
            habits = sanitizedHabits,
            logs = validLogs,
            sessions = validSessions
        )
    }

    fun toCsvReport(payload: BackupPayload): String {
        val habitNames = payload.habits.associate { it.id to it.name }
        val logCountsByHabit = payload.logs.groupingBy { it.habitId }.eachCount()

        return buildString {
            // UTF-8 BOM để mở Excel trên Windows không bị lỗi dấu tiếng Việt
            append('\uFEFF')
            appendLine("=== THONG KE THOI QUEN ===")
            appendLine("ID,Ten thoi quen,Mo ta,Lich T2-CN,So ngay hoan thanh")
            payload.habits.forEach { habit ->
                val count = logCountsByHabit[habit.id] ?: 0
                appendLine(
                    listOf(
                        habit.id.toString(),
                        escapeCsvCell(habit.name),
                        escapeCsvCell(habit.description),
                        escapeCsvCell(habit.targetDaysMask),
                        count.toString()
                    ).joinToString(",")
                )
            }

            appendLine()
            appendLine("=== LICH SU PHIEN POMODORO ===")
            appendLine("Ngay,Gio hoan thanh,Che do,Thoi quen,Thoi luong (phut)")
            payload.sessions.forEach { session ->
                val modeVi = PomodoroMode.entries
                    .firstOrNull { it.name == session.mode }
                    ?.labelVi ?: session.mode
                val habitLabel = session.habitId?.let { habitNames[it] } ?: "Tu do"
                appendLine(
                    listOf(
                        escapeCsvCell(session.date),
                        escapeCsvCell(DateUtils.formatTimeFromMillis(session.completedAt)),
                        escapeCsvCell(modeVi),
                        escapeCsvCell(habitLabel),
                        session.durationMinutes.toString()
                    ).joinToString(",")
                )
            }
        }
    }

    internal fun escapeCsvCell(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        if (!needsQuotes) return value
        return "\"" + value.replace("\"", "\"\"") + "\""
    }
}
