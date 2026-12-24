package com.example.focusflow.feature_habits

import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.focusflow.core.data.local.HabitEntity
import com.example.focusflow.core.di.AppContainer
import com.example.focusflow.core.util.DateUtils
import com.example.focusflow.feature_habits.reminder.HabitReminderScheduler
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Số ngày hiển thị mỗi tuần, bắt đầu từ Thứ Hai. Đổi thành 5 để chỉ hiện T2 -> T6. */
private const val WEEK_DAYS_SHOWN = 7
private const val WEEK_PAGE_COUNT = 1000
private const val WEEK_CENTER_PAGE = WEEK_PAGE_COUNT / 2
private val weekRangeFormatter = DateTimeFormatter.ofPattern("dd/MM")

@Composable
fun HabitsScreen(
    appContainer: AppContainer,
    viewModel: HabitsViewModel = viewModel(
        factory = HabitsViewModel.Factory(
            appContainer.repository,
            HabitReminderScheduler(LocalContext.current)
        )
    )
) {
    val
            state by viewModel.uiState.collectAsStateWithLifecycle()
    var editingHabit by remember { mutableStateOf<HabitEntity?>(null) }
    var showAddEditDialog by remember { mutableStateOf(false) }
    var habitPendingDelete by remember { mutableStateOf<HabitEntity?>(null) }
    var detailHabitId by remember { mutableStateOf<Long?>(null) }

    Scaffold(
        floatingActionButton = {
            // Không cho tạo thói quen mới khi đang xem một ngày trong quá khứ
            if (!state.selectedDate.isBefore(DateUtils.today())) {
                FloatingActionButton(
                    onClick = {
                        editingHabit = null
                        showAddEditDialog = true
                    }
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Thêm thói quen")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text = "Thói Quen Hằng Ngày",
                style = MaterialTheme.typography.headlineSmall
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Thanh Lịch tuần: T2 -> CN, vuốt ngang để xem tuần trước / tuần sau
            WeekPager(
                selectedDate = state.selectedDate,
                onSelectDate = viewModel::selectDate
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::updateSearchQuery,
                placeholder = { Text("Tìm thói quen...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HabitFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = state.filter == filter,
                        onClick = { viewModel.updateFilter(filter) },
                        label = { Text(filter.labelVi) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (state.items.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (state.hasAnyHabit) {
                            "Không có thói quen nào cho ngày này."
                        } else {
                            "Chưa có thói quen nào.\nBấm dấu + để tạo thói quen mới!"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    items(state.items, key = { it.habit.id }) { item ->
                        HabitCard(
                            item = item,
                            canToggle = !state.selectedDate.isAfter(DateUtils.today()),
                            onToggle = { viewModel.toggleHabitCompletion(item.habit.id) },
                            onOpenDetail = { detailHabitId = item.habit.id },
                            onEdit = {
                                editingHabit = item.habit
                                showAddEditDialog = true
                            },
                            onDelete = { habitPendingDelete = item.habit }
                        )
                    }
                }
            }
        }
    }

    if (showAddEditDialog) {
        HabitFormDialog(
            initialHabit = editingHabit,
            canScheduleExactAlarms = viewModel.canScheduleExactAlarms(),
            onDismiss = { showAddEditDialog = false },
            onSave = { name, desc, colorHex, mask, reminderOn, hour, minute ->
                viewModel.saveHabit(editingHabit, name, desc, colorHex, mask, reminderOn, hour, minute)
                showAddEditDialog = false
            }
        )
    }

    // Bottom sheet chi tiết: lấy item mới nhất từ state để số liệu tự cập nhật
    val detailItem = detailHabitId?.let { id -> state.items.firstOrNull { it.habit.id == id } }
    if (detailItem != null) {
        HabitDetailSheet(
            item = detailItem,
            onDismiss = { detailHabitId = null },
            onEdit = {
                detailHabitId = null
                editingHabit = detailItem.habit
                showAddEditDialog = true
            },
            onDelete = {
                detailHabitId = null
                habitPendingDelete = detailItem.habit
            }
        )
    }

    habitPendingDelete?.let { habit ->
        AlertDialog(
            onDismissRequest = { habitPendingDelete = null },
            title = { Text("Xử lý \"${habit.name}\"?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "• Lưu trữ: Ẩn khỏi danh sách hằng ngày và tắt nhắc nhở, nhưng vẫn giữ toàn bộ dữ liệu trên Thống kê (dùng khi đã hoàn thành mục tiêu).\n" +
                            "• Xóa vĩnh viễn: Xóa sạch khỏi hệ thống (dùng khi tạo nhầm hoặc tạo thừa).",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                        onClick = {
                            viewModel.archiveHabit(habit)
                            habitPendingDelete = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Lưu trữ (giữ thống kê)")
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.deleteHabit(habit)
                            habitPendingDelete = null
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Xóa vĩnh viễn")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { habitPendingDelete = null }) {
                    Text("Hủy")
                }
            }
        )
    }
}

@Composable
private fun HabitCard(
    item: HabitItemUi,
    canToggle: Boolean,
    onToggle: () -> Unit,
    onOpenDetail: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val habit = item.habit
    Card(
        onClick = onOpenDetail,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = item.isCompletedOnSelectedDate,
                onCheckedChange = { onToggle() },
                enabled = canToggle // Không cho tick trước các ngày tương lai
            )
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(Color(habit.colorHex))
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = habit.name,
                    style = MaterialTheme.typography.titleMedium,
                    textDecoration = if (item.isCompletedOnSelectedDate) TextDecoration.LineThrough else null
                )
                if (habit.description.isNotBlank()) {
                    Text(
                        text = habit.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = Color(0xFFEA580C),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Chuỗi ${item.currentStreak} ngày (Kỷ lục ${item.bestStreak})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium
                    )
                    val remindHour = habit.reminderHour
                    val remindMinute = habit.reminderMinute
                    if (habit.isReminderEnabled && remindHour != null && remindMinute != null) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Icon(
                            imageVector = Icons.Rounded.Notifications,
                            contentDescription = "Giờ nhắc",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = formatTime(remindHour, remindMinute),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Rounded.Edit, contentDescription = "Sửa")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.Delete, contentDescription = "Xóa")
            }
        }
    }
}

@Composable
private fun HabitFormDialog(
    initialHabit: HabitEntity?,
    canScheduleExactAlarms: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        description: String,
        colorHex: Long,
        mask: String,
        reminderEnabled: Boolean,
        reminderHour: Int,
        reminderMinute: Int
    ) -> Unit
) {
    var name by remember { mutableStateOf(initialHabit?.name ?: "") }
    var description by remember { mutableStateOf(initialHabit?.description ?: "") }
    var selectedColor by remember { mutableLongStateOf(initialHabit?.colorHex ?: 0xFF4F46E5) }
    var daysMask by remember { mutableStateOf(initialHabit?.targetDaysMask ?: "1111111") }
    var showError by remember { mutableStateOf(false) }
    var reminderEnabled by remember { mutableStateOf(initialHabit?.isReminderEnabled ?: false) }
    var reminderHour by remember { mutableIntStateOf(initialHabit?.reminderHour ?: 20) }
    var reminderMinute by remember { mutableIntStateOf(initialHabit?.reminderMinute ?: 0) }
    val context = LocalContext.current

    val palette = listOf(0xFF4F46E5, 0xFF059669, 0xFF0284C7, 0xFFD97706, 0xFFE11D48)
    val dayLabels = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialHabit == null) "Thói quen mới" else "Sửa thói quen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        showError = false
                    },
                    label = { Text("Tên thói quen *") },
                    isError = showError,
                    supportingText = if (showError) {
                        { Text("Vui lòng nhập tên thói quen") }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Ghi chú / Mục tiêu") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Màu đại diện", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    palette.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .clickable { selectedColor = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selectedColor == hex) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                }
                Text("Ngày mục tiêu", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    dayLabels.forEachIndexed { idx, label ->
                        val active = daysMask.getOrNull(idx) == '1'
                        Surface(
                            shape = CircleShape,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable {
                                    val chars = daysMask.padEnd(7, '1').toCharArray()
                                    chars[idx] = if (active) '0' else '1'
                                    daysMask = String(chars)
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Notifications,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Nhắc nhở",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = reminderEnabled,
                        onCheckedChange = { reminderEnabled = it }
                    )
                }
                if (reminderEnabled) {
                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, hour, minute ->
                                    reminderHour = hour
                                    reminderMinute = minute
                                },
                                reminderHour,
                                reminderMinute,
                                true
                            ).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Giờ nhắc: ${formatTime(reminderHour, reminderMinute)}")
                    }
                    if (!daysMask.contains('1')) {
                        Text(
                            text = "Chưa chọn ngày mục tiêu nào nên sẽ không có nhắc nhở.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (!canScheduleExactAlarms && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Text(
                            text = "Chưa cấp quyền báo thức chính xác, nhắc nhở có thể trễ vài phút.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                )
                            }
                        ) {
                            Text("Cấp quyền")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isBlank()) {
                        showError = true
                    } else {
                        onSave(
                            name,
                            description,
                            selectedColor,
                            daysMask,
                            reminderEnabled,
                            reminderHour,
                            reminderMinute
                        )
                    }
                }
            ) {
                Text("Lưu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        }
    )
}

private fun formatTime(hour: Int, minute: Int): String =
    String.format(Locale.getDefault(), "%02d:%02d", hour, minute)

private fun mondayOf(date: LocalDate): LocalDate =
    date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

@Composable
private fun WeekPager(
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit
) {
    val today = remember { DateUtils.today() }
    val thisMonday = remember(today) { mondayOf(today) }
    val pagerState = rememberPagerState(
        initialPage = WEEK_CENTER_PAGE +
            ChronoUnit.WEEKS.between(thisMonday, mondayOf(selectedDate)).toInt()
    ) { WEEK_PAGE_COUNT }
    val scope = rememberCoroutineScope()

    val visibleMonday = thisMonday.plusWeeks((pagerState.currentPage - WEEK_CENTER_PAGE).toLong())
    val visibleEnd = visibleMonday.plusDays((WEEK_DAYS_SHOWN - 1).toLong())

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${visibleMonday.format(weekRangeFormatter)} - ${visibleEnd.format(weekRangeFormatter)}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        if (pagerState.currentPage != WEEK_CENTER_PAGE || selectedDate != today) {
            TextButton(
                onClick = {
                    onSelectDate(today)
                    scope.launch { pagerState.animateScrollToPage(WEEK_CENTER_PAGE) }
                }
            ) {
                Text("Hôm nay")
            }
        }
    }

    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxWidth()
    ) { page ->
        val monday = thisMonday.plusWeeks((page - WEEK_CENTER_PAGE).toLong())
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            for (offset in 0 until WEEK_DAYS_SHOWN) {
                val date = monday.plusDays(offset.toLong())
                DayChip(
                    date = date,
                    isSelected = date == selectedDate,
                    isToday = date == today,
                    onClick = { onSelectDate(date) }
                )
            }
        }
    }
}

@Composable
private fun DayChip(
    date: LocalDate,
    isSelected: Boolean,
    isToday: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = DateUtils.formatDayOfWeekVi(date),
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    isSelected -> Color.White
                    isToday -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Text(
                text = date.dayOfMonth.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (isToday) FontWeight.Bold else null,
                color = when {
                    isSelected -> Color.White
                    isToday -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}
