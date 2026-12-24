package com.example.focusflow.feature_pomodoro

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.focusflow.core.data.local.HabitEntity
import com.example.focusflow.core.data.local.PomodoroMode
import com.example.focusflow.core.data.preferences.AmbientSound
import com.example.focusflow.core.di.AppContainer
import com.example.focusflow.feature_pomodoro.service.PomodoroTimerMath

@Composable
fun PomodoroScreen(
    appContainer: AppContainer,
    contextForVm: Context = LocalContext.current.applicationContext,
    viewModel: PomodoroViewModel = viewModel(
        factory = PomodoroViewModel.Factory(
            appContext = contextForVm,
            repository = appContainer.repository,
            preferencesRepository = appContainer.preferencesRepository
        )
    )
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var hasNotificationPermission by remember {
        mutableStateOf(checkNotificationPermission(context))
    }
    var dismissPermissionBanner by rememberSaveable { mutableStateOf(false) }

    // Cập nhật lại quyền thông báo ngay khi user quay lại từ Cài đặt hệ thống
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasNotificationPermission = checkNotificationPermission(context)
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    LaunchedEffect(state.completedEventId, state.completedMessage) {
        val message = state.completedMessage
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearCompletedMessage()
        }
    }

    val activeColor by animateColorAsState(
        targetValue = when (state.mode) {
            PomodoroMode.FOCUS -> MaterialTheme.colorScheme.primary
            PomodoroMode.SHORT_BREAK -> MaterialTheme.colorScheme.secondary
            PomodoroMode.LONG_BREAK -> MaterialTheme.colorScheme.tertiary
        },
        animationSpec = tween(durationMillis = 350),
        label = "mode_primary_color"
    )

    val selectedHabit = remember(state.habits, state.selectedHabitId) {
        state.habits.firstOrNull { it.id == state.selectedHabitId }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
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

            if (!hasNotificationPermission &&
                !dismissPermissionBanner &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            ) {
                Spacer(modifier = Modifier.height(12.dp))
                NotificationPermissionBanner(
                    onRequestPermission = {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    },
                    onDismiss = { dismissPermissionBanner = true }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            PomodoroModeChips(
                selectedMode = state.mode,
                onSelectMode = viewModel::selectMode
            )

            Spacer(modifier = Modifier.height(22.dp))

            PomodoroDial(
                modeLabel = state.mode.labelVi,
                formattedClock = PomodoroTimerMath.formatMmSs(state.remainingSeconds),
                progress = state.progress,
                isRunning = state.isRunning,
                activeColor = activeColor
            )

            Spacer(modifier = Modifier.height(12.dp))

            AttachedHabitBadge(
                habitName = selectedHabit?.name ?: state.selectedHabitName,
                habitColorHex = selectedHabit?.colorHex,
                activeColor = activeColor
            )

            if (state.hasActiveSession) {
                Spacer(modifier = Modifier.height(8.dp))
                BackgroundStatusHint(
                    isRunning = state.isRunning,
                    activeColor = activeColor
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            PomodoroControlsRow(
                isRunning = state.isRunning,
                hasActiveSession = state.hasActiveSession,
                onToggleStartPause = viewModel::toggleStartPause,
                onReset = viewModel::resetTimer
            )

            Spacer(modifier = Modifier.height(20.dp))

            HabitSelectorRow(
                habits = state.habits,
                selectedHabitId = state.selectedHabitId,
                onSelectHabit = viewModel::selectHabit
            )

            Spacer(modifier = Modifier.height(20.dp))

            AmbientSoundCard(
                ambientSound = state.ambientSound,
                ambientVolume = state.ambientVolume,
                isRunning = state.isRunning,
                onSelectSound = viewModel::selectAmbientSound,
                onPreviewVolume = viewModel::previewAmbientVolume,
                onCommitVolume = viewModel::commitAmbientVolume
            )

            Spacer(modifier = Modifier.height(24.dp))
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }
}

private fun checkNotificationPermission(context: Context): Boolean {
    return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
}

@Composable
private fun NotificationPermissionBanner(
    onRequestPermission: () -> Unit,
    onDismiss: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Chưa bật quyền thông báo",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Text(
                    text = "Cho phép thông báo để xem đồng hồ đếm ngược khi thu nhỏ app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            TextButton(onClick = onRequestPermission) {
                Text("Bật")
            }
            TextButton(onClick = onDismiss) {
                Text("Ẩn")
            }
        }
    }
}

@Composable
private fun PomodoroModeChips(
    selectedMode: PomodoroMode,
    onSelectMode: (PomodoroMode) -> Unit
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PomodoroMode.entries.forEach { mode ->
            key(mode.name) {
                FilterChip(
                    selected = selectedMode == mode,
                    onClick = { onSelectMode(mode) },
                    label = { Text(mode.labelVi, maxLines = 1) }
                )
            }
        }
    }
}

@Composable
private fun PomodoroDial(
    modeLabel: String,
    formattedClock: String,
    progress: Float,
    isRunning: Boolean,
    activeColor: Color
) {
    val animatedProgressState = animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 350),
        label = "timer_progress"
    )

    // Chỉ chạy infinite pulse khi đồng hồ thực sự đang đếm ngược
    val pulseState = if (isRunning) {
        val pulseTransition = rememberInfiniteTransition(label = "dial_pulse")
        pulseTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse_value"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val gradientGlowColor = activeColor.copy(alpha = 0.55f)
    val sweepBrush = remember(activeColor, gradientGlowColor) {
        Brush.sweepGradient(
            colors = listOf(gradientGlowColor, activeColor, activeColor)
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(236.dp)
    ) {
        // Đọc animation State bên trong lambda Canvas (Draw phase) -> 0 recomposition/frame!
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 15.dp.toPx()
            val currentProgress = animatedProgressState.value
            if (isRunning) {
                val pulse = pulseState.value
                val haloRadius = (size.minDimension / 2f) * (0.93f + 0.07f * pulse)
                val haloAlpha = 0.08f + 0.14f * pulse
                drawCircle(
                    color = activeColor.copy(alpha = haloAlpha),
                    radius = haloRadius
                )
            }
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            // Xoay -90 độ để điểm bắt đầu SweepGradient khớp đỉnh 12 giờ, tránh vệt gãy màu
            rotate(degrees = -90f) {
                drawArc(
                    brush = sweepBrush,
                    startAngle = 0f,
                    sweepAngle = 360f * currentProgress,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = formattedClock,
                style = MaterialTheme.typography.displayLarge
            )
            Text(
                text = modeLabel,
                style = MaterialTheme.typography.labelLarge,
                color = activeColor,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun AttachedHabitBadge(
    habitName: String?,
    habitColorHex: Long?,
    activeColor: Color
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val dotColor = habitColorHex?.let { Color(it) } ?: activeColor
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (!habitName.isNullOrBlank()) "Đang gắn: $habitName" else "Chế độ: Tập trung tự do",
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BackgroundStatusHint(
    isRunning: Boolean,
    activeColor: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Rounded.NotificationsActive,
            contentDescription = null,
            tint = activeColor,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = if (isRunning) {
                "Đang đếm nền trên thanh thông báo"
            } else {
                "Đang tạm dừng — bấm Tiếp tục hoặc điều khiển trên thông báo"
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PomodoroControlsRow(
    isRunning: Boolean,
    hasActiveSession: Boolean,
    onToggleStartPause: () -> Unit,
    onReset: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(
            onClick = onToggleStartPause,
            modifier = Modifier.height(48.dp)
        ) {
            Icon(
                imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = null
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                when {
                    isRunning -> "Tạm dừng"
                    hasActiveSession -> "Tiếp tục"
                    else -> "Bắt đầu"
                }
            )
        }

        OutlinedButton(
            onClick = onReset,
            modifier = Modifier.height(48.dp)
        ) {
            Icon(imageVector = Icons.Rounded.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.size(6.dp))
            Text("Đặt lại")
        }
    }
}

@Composable
private fun HabitSelectorRow(
    habits: List<HabitEntity>,
    selectedHabitId: Long?,
    onSelectHabit: (Long?) -> Unit
) {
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
                selected = selectedHabitId == null,
                onClick = { onSelectHabit(null) },
                label = { Text("Tự do") }
            )
            habits.forEach { habit ->
                key(habit.id) {
                    FilterChip(
                        selected = selectedHabitId == habit.id,
                        onClick = { onSelectHabit(habit.id) },
                        label = { Text(habit.name, maxLines = 1) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AmbientSoundCard(
    ambientSound: AmbientSound,
    ambientVolume: Float,
    isRunning: Boolean,
    onSelectSound: (AmbientSound) -> Unit,
    onPreviewVolume: (Float) -> Unit,
    onCommitVolume: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        )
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
                    key(sound.name) {
                        FilterChip(
                            selected = ambientSound == sound,
                            onClick = { onSelectSound(sound) },
                            label = { Text(sound.labelVi, maxLines = 1) }
                        )
                    }
                }
            }
            if (ambientSound != AmbientSound.NONE) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Âm lượng: ${(ambientVolume * 100).toInt()}%" +
                        if (isRunning) " (Đang phát nền)" else " (Sẽ tự phát khi bấm Bắt đầu)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = ambientVolume,
                    onValueChange = onPreviewVolume,
                    onValueChangeFinished = onCommitVolume
                )
            }
        }
    }
}
