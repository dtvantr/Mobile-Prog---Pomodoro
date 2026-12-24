package com.example.focusflow.core.util

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object DateUtils {
    private val isoFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val shortFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM")
    private val fullFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun today(): LocalDate = LocalDate.now()

    fun todayIso(): String = today().format(isoFormatter)

    fun toIsoString(date: LocalDate): String = date.format(isoFormatter)

    fun parseIsoDate(dateStr: String): LocalDate = LocalDate.parse(dateStr, isoFormatter)

    fun lastNDays(days: Int, endDate: LocalDate = today()): List<LocalDate> {
        if (days <= 0) return emptyList()
        return (days - 1 downTo 0).map { offset -> endDate.minusDays(offset.toLong()) }
    }

    fun formatShortDate(date: LocalDate): String = date.format(shortFormatter)

    fun formatFullDate(date: LocalDate): String = date.format(fullFormatter)

    fun formatTimeFromMillis(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        return Instant.ofEpochMilli(millis).atZone(zoneId).toLocalTime().format(timeFormatter)
    }

    fun formatDayOfWeekVi(date: LocalDate): String = when (date.dayOfWeek) {
        DayOfWeek.MONDAY -> "T2"
        DayOfWeek.TUESDAY -> "T3"
        DayOfWeek.WEDNESDAY -> "T4"
        DayOfWeek.THURSDAY -> "T5"
        DayOfWeek.FRIDAY -> "T6"
        DayOfWeek.SATURDAY -> "T7"
        DayOfWeek.SUNDAY -> "CN"
    }

    /**
     * Checks whether [date] is an active scheduled day based on a 7-char mask (Mon..Sun).
     */
    fun isScheduledForDay(targetDaysMask: String, date: LocalDate): Boolean {
        if (targetDaysMask.length != 7) return true
        val index = date.dayOfWeek.value - 1
        return targetDaysMask[index] == '1'
    }
}
