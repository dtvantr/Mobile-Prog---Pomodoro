package com.example.focusflow.feature_stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.focusflow.core.di.AppContainer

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
                title = "Hôm nay",
                value = "${state.todayFocusMinutes} phút",
                subtitle = "${state.todayFocusSessions} phiên Focus",
                modifier = Modifier.weight(1f)
            )
            SummaryCard(
                title = "Thói quen",
                value = "${state.todayHabitsCompleted}/${state.todayHabitsTotal}",
                subtitle = "Tuần: ${state.weeklyFocusMinutes}p",
                modifier = Modifier.weight(1f)
            )
        }

        // Biểu đồ cột 7 ngày bằng Jetpack Compose Canvas
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Thời gian tập trung 7 ngày qua",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(12.dp))
                WeeklyFocusBarChart(
                    bars = state.weeklyBars,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    state.weeklyBars.forEach { bar ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${bar.minutes}p",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = bar.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Biểu đồ nhiệt 12 tuần bằng Canvas (TV3 có thể thêm tooltip khi chạm)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Mức độ duy trì thói quen (12 tuần)",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(12.dp))
                HabitHeatmapGrid(
                    cells = state.heatmapCells,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                )
            }
        }

        // Lịch sử các phiên gần đây
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Phiên tập trung gần đây",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (state.recentSessions.isEmpty()) {
                    Text(
                        text = "Chưa có phiên nào được ghi nhận. Bạn có thể nạp dữ liệu Demo ở tab Cài đặt.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    state.recentSessions.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = item.habitName ?: "Tập trung tự do",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "${item.session.date} • ${item.session.mode}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${item.session.durationMinutes} phút",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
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
private fun WeeklyFocusBarChart(
    bars: List<DailyFocusBar>,
    modifier: Modifier = Modifier
) {
    val barColor = MaterialTheme.colorScheme.primary
    val emptyBarColor = MaterialTheme.colorScheme.surfaceVariant

    // TODO (TV3 - Nâng cao): Thêm pointerInput để chạm vào cột và hiển thị Tooltip chi tiết
    Canvas(modifier = modifier) {
        if (bars.isEmpty()) return@Canvas
        val maxMinutes = (bars.maxOfOrNull { it.minutes } ?: 0).coerceAtLeast(30)
        val slotWidth = size.width / bars.size
        val barWidth = slotWidth * 0.48f

        bars.forEachIndexed { index, bar ->
            val left = index * slotWidth + (slotWidth - barWidth) / 2f
            val ratio = (bar.minutes.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f)
            val barHeight = (size.height * ratio).coerceAtLeast(8.dp.toPx())
            val top = size.height - barHeight

            drawRoundRect(
                color = if (bar.minutes > 0) barColor else emptyBarColor,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
            )
        }
    }
}

@Composable
private fun HabitHeatmapGrid(
    cells: List<HeatmapCell>,
    modifier: Modifier = Modifier
) {
    val activeColor = MaterialTheme.colorScheme.secondary
    val baseColor = MaterialTheme.colorScheme.surfaceVariant

    Canvas(modifier = modifier) {
        if (cells.isEmpty()) return@Canvas
        val columns = 12
        val rows = 7
        val spacing = 4.dp.toPx()
        val cellWidth = (size.width - spacing * (columns - 1)) / columns
        val cellHeight = (size.height - spacing * (rows - 1)) / rows
        val cellSize = minOf(cellWidth, cellHeight)

        cells.take(columns * rows).forEachIndexed { index, cell ->
            val col = index / rows
            val row = index % rows
            val x = col * (cellSize + spacing)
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
        }
    }
}
