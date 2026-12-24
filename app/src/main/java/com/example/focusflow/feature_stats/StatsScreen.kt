package com.example.focusflow.feature_stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.focusflow.core.data.local.PomodoroMode
import com.example.focusflow.core.di.AppContainer
import com.example.focusflow.core.util.DateUtils
import com.example.focusflow.feature_stats.domain.StatsCalculator
import kotlin.math.roundToInt

@Composable
fun StatsScreen(
    appContainer: AppContainer,
    viewModel: StatsViewModel = viewModel(
        factory = StatsViewModel.Factory(appContainer.repository)
    )
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Thống Kê & Phân Tích",
            style = MaterialTheme.typography.headlineSmall
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SummaryCard(
                title = "Tập trung hôm nay",
                value = "${state.todayFocusMinutes} phút",
                subtitle = "${state.todayFocusSessions} phiên • Tuần: ${state.weeklyFocusMinutes}p",
                modifier = Modifier.weight(1f)
            )
            SummaryCard(
                title = "Thói quen hôm nay",
                value = "${state.todayHabitsCompleted}/${state.todayHabitsTotal}",
                subtitle = "Đạt 7 ngày: ${state.weeklyHabitCompletionPercent}%",
                modifier = Modifier.weight(1f)
            )
        }

        // Biểu đồ cột 7 ngày tương tác bằng Compose Canvas
        WeeklyFocusChartCard(
            bars = state.weeklyBars,
            selectedIndex = state.selectedBarIndex,
            onSelectBar = viewModel::selectBar
        )

        // Biểu đồ nhiệt 12 tuần tương tác + chú thích màu
        HabitHeatmapCard(
            cells = state.heatmapCells,
            selectedIndex = state.selectedHeatmapIndex,
            onSelectCell = viewModel::selectHeatmapCell
        )

        // Lịch sử phiên tập trung có bộ lọc chế độ & thói quen
        SessionHistoryCard(
            state = state,
            onModeFilterChange = viewModel::updateModeFilter,
            onHabitFilterChange = viewModel::updateHabitFilter,
            onToggleExpand = viewModel::toggleHistoryExpanded
        )
    }
}

@Composable
private fun SummaryCard(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WeeklyFocusChartCard(
    bars: List<DailyFocusBar>,
    selectedIndex: Int?,
    onSelectBar: (Int?) -> Unit
) {
    val selectedBar = selectedIndex?.let { bars.getOrNull(it) }
    val maxMinutes = (bars.maxOfOrNull { it.minutes } ?: 0).coerceAtLeast(30)

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Thời gian tập trung 7 ngày qua",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Max ${maxMinutes}p",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (selectedBar != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${selectedBar.label} (${selectedBar.shortDate}): ${selectedBar.minutes} phút • ${selectedBar.sessionCount} phiên Focus",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            } else {
                Text(
                    text = "Chạm vào từng cột để xem chi tiết ngày đó",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            WeeklyFocusBarChart(
                bars = bars,
                maxMinutes = maxMinutes,
                selectedIndex = selectedIndex,
                onSelectBar = onSelectBar,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                bars.forEachIndexed { index, bar ->
                    val isSelected = selectedIndex == index
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${bar.minutes}p",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Text(
                            text = bar.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyFocusBarChart(
    bars: List<DailyFocusBar>,
    maxMinutes: Int,
    selectedIndex: Int?,
    onSelectBar: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val barColor = MaterialTheme.colorScheme.primary
    val emptyBarColor = MaterialTheme.colorScheme.surfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val highlightColor = MaterialTheme.colorScheme.onSurface

    Canvas(
        modifier = modifier.pointerInput(bars) {
            detectTapGestures { offset ->
                if (bars.isEmpty() || size.width <= 0) return@detectTapGestures
                val slotWidth = size.width.toFloat() / bars.size
                val tappedIndex = (offset.x / slotWidth).toInt().coerceIn(0, bars.lastIndex)
                onSelectBar(tappedIndex)
            }
        }
    ) {
        if (bars.isEmpty()) return@Canvas

        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
        listOf(0.5f, 1f).forEach { level ->
            val y = size.height * (1f - level)
            drawLine(
                color = gridColor.copy(alpha = 0.55f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dashEffect
            )
        }
        drawLine(
            color = gridColor,
            start = Offset(0f, size.height),
            end = Offset(size.width, size.height),
            strokeWidth = 1.dp.toPx()
        )

        val slotWidth = size.width / bars.size
        val barWidth = slotWidth * 0.48f

        bars.forEachIndexed { index, bar ->
            val left = index * slotWidth + (slotWidth - barWidth) / 2f
            val ratio = (bar.minutes.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f)
            val barHeight = (size.height * ratio).coerceAtLeast(8.dp.toPx())
            val top = size.height - barHeight
            val isSelected = selectedIndex == index
            val dimOthers = selectedIndex != null && !isSelected

            val fillColor = when {
                bar.minutes > 0 && dimOthers -> barColor.copy(alpha = 0.4f)
                bar.minutes > 0 -> barColor
                dimOthers -> emptyBarColor.copy(alpha = 0.5f)
                else -> emptyBarColor
            }

            drawRoundRect(
                color = fillColor,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
            )

            if (isSelected) {
                drawRoundRect(
                    color = highlightColor,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun HabitHeatmapCard(
    cells: List<HeatmapCell>,
    selectedIndex: Int?,
    onSelectCell: (Int?) -> Unit
) {
    val selectedCell = selectedIndex?.let { cells.getOrNull(it) }
    val activeColor = MaterialTheme.colorScheme.secondary
    val baseColor = MaterialTheme.colorScheme.surfaceVariant

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Mức độ duy trì thói quen (12 tuần)",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(6.dp))

            if (selectedCell != null) {
                val percent = (selectedCell.completionRatio * 100f).roundToInt()
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${DateUtils.formatFullDate(selectedCell.date)}: Hoàn thành ${selectedCell.completedCount}/${selectedCell.totalHabits} thói quen ($percent%)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            } else {
                Text(
                    text = "Chạm vào từng ô để xem ngày và tỉ lệ hoàn thành",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            HabitHeatmapGrid(
                cells = cells,
                selectedIndex = selectedIndex,
                onSelectCell = onSelectCell,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ít",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(6.dp))
                listOf(
                    baseColor,
                    activeColor.copy(alpha = 0.3f),
                    activeColor.copy(alpha = 0.65f),
                    activeColor
                ).forEach { color ->
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(color)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = "Nhiều",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun HabitHeatmapGrid(
    cells: List<HeatmapCell>,
    selectedIndex: Int?,
    onSelectCell: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeColor = MaterialTheme.colorScheme.secondary
    val baseColor = MaterialTheme.colorScheme.surfaceVariant
    val borderColor = MaterialTheme.colorScheme.onSurface

    val columns = 12
    val rows = 7

    Canvas(
        modifier = modifier.pointerInput(cells) {
            detectTapGestures { offset ->
                if (cells.isEmpty()) return@detectTapGestures
                val spacing = 4.dp.toPx()
                val cellWidth = (size.width.toFloat() - spacing * (columns - 1)) / columns
                val cellHeight = (size.height.toFloat() - spacing * (rows - 1)) / rows
                val cellSize = minOf(cellWidth, cellHeight)
                if (cellSize <= 0f) return@detectTapGestures

                val gridWidth = columns * cellSize + (columns - 1) * spacing
                val startX = (size.width - gridWidth) / 2f
                val relX = offset.x - startX
                val relY = offset.y

                if (relX < 0f || relX > gridWidth || relY < 0f) return@detectTapGestures
                val step = cellSize + spacing
                val col = (relX / step).toInt()
                val row = (relY / step).toInt()
                if (col in 0 until columns && row in 0 until rows) {
                    val tappedIndex = col * rows + row
                    if (tappedIndex in cells.indices) {
                        onSelectCell(tappedIndex)
                    }
                }
            }
        }
    ) {
        if (cells.isEmpty()) return@Canvas
        val spacing = 4.dp.toPx()
        val cellWidth = (size.width - spacing * (columns - 1)) / columns
        val cellHeight = (size.height - spacing * (rows - 1)) / rows
        val cellSize = minOf(cellWidth, cellHeight)
        val gridWidth = columns * cellSize + (columns - 1) * spacing
        val startX = (size.width - gridWidth) / 2f

        cells.take(columns * rows).forEachIndexed { index, cell ->
            val col = index / rows
            val row = index % rows
            val x = startX + col * (cellSize + spacing)
            val y = row * (cellSize + spacing)
            val color = when {
                cell.completionRatio <= 0f -> baseColor
                cell.completionRatio < 0.34f -> activeColor.copy(alpha = 0.3f)
                cell.completionRatio < 0.67f -> activeColor.copy(alpha = 0.65f)
                else -> activeColor
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(cellSize, cellSize),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
            if (selectedIndex == index) {
                drawRoundRect(
                    color = borderColor,
                    topLeft = Offset(x, y),
                    size = Size(cellSize, cellSize),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun SessionHistoryCard(
    state: StatsUiState,
    onModeFilterChange: (HistoryModeFilter) -> Unit,
    onHabitFilterChange: (Long?) -> Unit,
    onToggleExpand: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Lịch sử phiên tập trung",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "${state.totalMatchedSessions} phiên",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Lọc theo chế độ
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HistoryModeFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = state.modeFilter == filter,
                        onClick = { onModeFilterChange(filter) },
                        label = { Text(filter.labelVi) }
                    )
                }
            }

            // Lọc theo thói quen
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = state.selectedHabitFilterId == null,
                    onClick = { onHabitFilterChange(null) },
                    label = { Text("Mọi thói quen") }
                )
                FilterChip(
                    selected = state.selectedHabitFilterId == StatsCalculator.HABIT_FILTER_FREE,
                    onClick = { onHabitFilterChange(StatsCalculator.HABIT_FILTER_FREE) },
                    label = { Text("Tự do") }
                )
                state.availableHabits.forEach { habit ->
                    FilterChip(
                        selected = state.selectedHabitFilterId == habit.id,
                        onClick = { onHabitFilterChange(habit.id) },
                        label = { Text(habit.name) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (state.visibleSessions.isEmpty()) {
                val emptyText = if (state.modeFilter == HistoryModeFilter.ALL && state.selectedHabitFilterId == null) {
                    "Chưa có phiên nào được ghi nhận. Bạn có thể nạp dữ liệu Demo ở tab Cài đặt."
                } else {
                    "Không có phiên nào khớp với bộ lọc đang chọn."
                }
                Text(
                    text = emptyText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                state.visibleSessions.forEachIndexed { idx, item ->
                    val modeLabel = PomodoroMode.entries
                        .firstOrNull { it.name == item.session.mode }
                        ?.labelVi ?: item.session.mode
                    val timeText = DateUtils.formatTimeFromMillis(item.session.completedAt)
                    val dateText = runCatching {
                        DateUtils.formatShortDate(DateUtils.parseIsoDate(item.session.date))
                    }.getOrDefault(item.session.date)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.habitName ?: "Tập trung tự do",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "$dateText • $timeText • $modeLabel",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${item.session.durationMinutes} phút",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (idx < state.visibleSessions.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }

                if (state.totalMatchedSessions > StatsViewModel.DEFAULT_HISTORY_LIMIT) {
                    TextButton(
                        onClick = onToggleExpand,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(
                            if (state.isHistoryExpanded) {
                                "Thu gọn"
                            } else {
                                "Xem tất cả (${state.totalMatchedSessions} phiên)"
                            }
                        )
                    }
                }
            }
        }
    }
}
