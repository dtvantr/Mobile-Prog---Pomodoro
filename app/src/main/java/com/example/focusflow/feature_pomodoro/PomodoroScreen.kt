package com.example.focusflow.feature_pomodoro

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.focusflow.core.data.local.PomodoroMode
import com.example.focusflow.core.data.preferences.AmbientSound
import com.example.focusflow.core.di.AppContainer

@Composable
fun PomodoroScreen(
    appContainer: AppContainer,
    viewModel: PomodoroViewModel = viewModel(
        factory = PomodoroViewModel.Factory(
            repository = appContainer.repository,
            preferencesRepository = appContainer.preferencesRepository
        )
    )
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val animatedProgress by animateFloatAsState(
        targetValue = state.progress,
        animationSpec = tween(durationMillis = 400),
        label = "timer_progress"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Phiên Tập Trung",
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = "Hôm nay đã hoàn thành: ${state.todayFocusSessions} phiên",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Chọn chế độ Focus / Nghỉ ngắn / Nghỉ dài
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PomodoroMode.entries.forEach { mode ->
                FilterChip(
                    selected = state.mode == mode,
                    onClick = { viewModel.selectMode(mode) },
                    label = { Text(mode.labelVi) }
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Vòng tròn tiến trình Canvas (TV1 có thể nâng cấp thêm gradient/hiệu ứng nhịp thở)
        val trackColor = MaterialTheme.colorScheme.surfaceVariant
        val activeColor = when (state.mode) {
            PomodoroMode.FOCUS -> MaterialTheme.colorScheme.primary
            PomodoroMode.SHORT_BREAK -> MaterialTheme.colorScheme.secondary
            PomodoroMode.LONG_BREAK -> MaterialTheme.colorScheme.tertiary
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(230.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 14.dp.toPx()
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                drawArc(
                    color = activeColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = formatSeconds(state.remainingSeconds),
                    style = MaterialTheme.typography.displayLarge
                )
                Text(
                    text = state.mode.labelVi,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Nút điều khiển Timer
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = viewModel::toggleStartPause,
                modifier = Modifier.height(48.dp)
            ) {
                Icon(
                    imageVector = if (state.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(if (state.isRunning) "Tạm dừng" else "Bắt đầu")
            }

            OutlinedButton(
                onClick = viewModel::resetTimer,
                modifier = Modifier.height(48.dp)
            ) {
                Icon(imageVector = Icons.Rounded.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.size(6.dp))
                Text("Đặt lại")
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Chọn thói quen gắn với phiên Focus
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Gắn với thói quen",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = state.selectedHabitId == null,
                    onClick = { viewModel.selectHabit(null) },
                    label = { Text("Tự do") }
                )
                state.habits.forEach { habit ->
                    FilterChip(
                        selected = state.selectedHabitId == habit.id,
                        onClick = { viewModel.selectHabit(habit.id) },
                        label = { Text(habit.name) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Khung Ambient Sound (TV1 gắn MediaPlayer + file res/raw)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = "Âm thanh tập trung (White Noise)",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AmbientSound.entries.forEach { sound ->
                        FilterChip(
                            selected = state.ambientSound == sound,
                            onClick = { viewModel.updateAmbientSound(sound, state.ambientVolume) },
                            label = { Text(sound.labelVi) }
                        )
                    }
                }
                if (state.ambientSound != AmbientSound.NONE) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Âm lượng: ${(state.ambientVolume * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = state.ambientVolume,
                        onValueChange = { viewModel.updateAmbientSound(state.ambientSound, it) }
                    )
                }
            }
        }
    }
}

private fun formatSeconds(totalSeconds: Int): String {
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    return "%02d:%02d".format(mins, secs)
}
