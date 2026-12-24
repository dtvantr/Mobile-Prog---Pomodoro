package com.example.focusflow.feature_habits

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.focusflow.core.util.DateUtils
import com.example.focusflow.feature_habits.domain.HabitDayStatus
import com.example.focusflow.feature_habits.domain.HabitStatsCalculator
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

private const val DETAIL_DAYS = 30
private val dayHeaders = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")

/**
 * Bottom sheet chi tiết thói quen: chuỗi hiện tại, kỷ lục, tỉ lệ hoàn thành 30 ngày
 * và lịch 30 ngày gần nhất.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitDetailSheet(
    item: HabitItemUi,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val habit = item.habit
    val habitColor = Color(habit.colorHex)
    val today = remember { DateUtils.today() }
    val trackingStart = remember(habit.createdAt, item.completedIsoDates) {
        val createdOn = Instant.ofEpochMilli(habit.createdAt).atZone(ZoneId.systemDefault()).toLocalDate()
        HabitStatsCalculator.trackingStart(createdOn, item.completedIsoDates)
    }
    val stats = remember(item, trackingStart) {
        HabitStatsCalculator.lastNDays(
            completedIsoDates = item.completedIsoDates,
            targetDaysMask = habit.targetDaysMask,
            trackingStart = trackingStart,
            days = DETAIL_DAYS,
            today = today
        )
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Tiêu đề
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(habitColor)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = habit.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (habit.description.isNotBlank()) {
                Text(
                    text = habit.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Ô thống kê
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Chuỗi hiện tại", "${item.currentStreak} ngày", Modifier.weight(1f))
                StatTile("Kỷ lục", "${item.bestStreak} ngày", Modifier.weight(1f))
                StatTile(
                    "$DETAIL_DAYS ngày qua",
                    "${(stats.completionRate * 100).roundToInt()}%",
                    Modifier.weight(1f)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LinearProgressIndicator(
                    progress = { stats.completionRate },
                    color = habitColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
                Text(
                    text = "Hoàn thành ${stats.completedScheduledDays}/${stats.scheduledDays} ngày mục tiêu · " +
                        "Tổng ${stats.totalCompletions} lần tick",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Lịch 30 ngày
            Text("$DETAIL_DAYS ngày gần nhất", style = MaterialTheme.typography.titleSmall)
            HabitCalendarGrid(
                completedIsoDates = item.completedIsoDates,
                targetDaysMask = habit.targetDaysMask,
                trackingStart = trackingStart,
                habitColor = habitColor,
                today = today
            )
            CalendarLegend(habitColor)

            // Lịch lặp & nhắc nhở
            Text(
                text = "Lặp lại: ${repeatDaysLabel(habit.targetDaysMask)}",
                style = MaterialTheme.typography.bodyMedium
            )
            val remindHour = habit.reminderHour
            val remindMinute = habit.reminderMinute
            if (habit.isReminderEnabled && remindHour != null && remindMinute != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Notifications,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Nhắc lúc " +
                            String.format(Locale.getDefault(), "%02d:%02d", remindHour, remindMinute),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            // Hành động
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sửa")
                }
                OutlinedButton(
                    onClick = onDelete,
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Xóa")
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** Lưới lịch theo tuần (T2 -> CN) phủ 30 ngày gần nhất. */
@Composable
private fun HabitCalendarGrid(
    completedIsoDates: Set<String>,
    targetDaysMask: String,
    trackingStart: LocalDate,
    habitColor: Color,
    today: LocalDate
) {
    val firstDay = today.minusDays((DETAIL_DAYS - 1).toLong())
    val gridStart = firstDay.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val gridEnd = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
    val weeks = generateSequence(gridStart) { it.plusWeeks(1) }
        .takeWhile { !it.isAfter(gridEnd) }
        .toList()

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            dayHeaders.forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        weeks.forEach { monday ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (offset in 0L until 7L) {
                    val date = monday.plusDays(offset)
                    val inWindow = !date.isBefore(firstDay) && !date.isAfter(today)
                    val status = if (inWindow) {
                        HabitStatsCalculator.dayStatus(
                            date, completedIsoDates, targetDaysMask, trackingStart, today
                        )
                    } else {
                        null
                    }
                    CalendarCell(
                        date = date,
                        status = status,
                        isToday = date == today,
                        habitColor = habitColor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarCell(
    date: LocalDate,
    status: HabitDayStatus?,
    isToday: Boolean,
    habitColor: Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(6.dp)
    val background = when (status) {
        HabitDayStatus.DONE -> habitColor
        HabitDayStatus.MISSED -> MaterialTheme.colorScheme.errorContainer
        HabitDayStatus.PENDING -> MaterialTheme.colorScheme.surfaceVariant
        HabitDayStatus.OFF, HabitDayStatus.INACTIVE -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        null -> Color.Transparent
    }
    val textColor = when (status) {
        HabitDayStatus.DONE -> Color.White
        HabitDayStatus.MISSED -> MaterialTheme.colorScheme.onErrorContainer
        HabitDayStatus.PENDING -> MaterialTheme.colorScheme.onSurface
        HabitDayStatus.OFF, HabitDayStatus.INACTIVE -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        null -> Color.Transparent
    }
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(background)
            .then(
                if (isToday) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        if (status != null) {
            Text(
                text = date.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = textColor
            )
        }
    }
}

@Composable
private fun CalendarLegend(habitColor: Color) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LegendItem(habitColor, "Đã xong")
        LegendItem(MaterialTheme.colorScheme.errorContainer, "Bỏ lỡ")
        LegendItem(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), "Ngày nghỉ")
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun repeatDaysLabel(mask: String): String {
    if (mask.length != 7 || mask == "1111111") return "Hằng ngày"
    if (!mask.contains('1')) return "Chưa chọn ngày"
    return dayHeaders.filterIndexed { index, _ -> mask[index] == '1' }.joinToString(", ")
}
