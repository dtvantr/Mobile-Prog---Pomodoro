package com.example.focusflow.feature_pomodoro

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.focusflow.core.data.local.PomodoroMode
import com.example.focusflow.core.data.preferences.AmbientSound
import com.example.focusflow.core.di.AppContainer
import com.example.focusflow.core.dnd.FocusDndManager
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
    val dndManager = remember(context) { FocusDndManager(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    var showDurationDialog by remember { mutableStateOf(false) }
    var hasDndPermission by remember { mutableStateOf(dndManager.hasPolicyAccess()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasDndPermission = dndManager.hasPolicyAccess()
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

            Spacer(modifier = Modifier.height(14.dp))

            PomodoroModeChips(
                selectedMode = state.mode,
                onSelectMode = viewModel::selectMode
            )

            Spacer(modifier = Modifier.height(8.dp))

            AssistChip(
                onClick = { showDurationDialog = true },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                label = {
                    Text(
                        "Chỉnh giờ: ${PomodoroTimerMath.formatDurationSummary(state.focusSeconds)} • " +
                            "${PomodoroTimerMath.formatDurationSummary(state.shortBreakSeconds)} • " +
                            PomodoroTimerMath.formatDurationSummary(state.longBreakSeconds)
                    )
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            PomodoroDial(
                modeLabel = state.mode.labelVi,
                formattedClock = PomodoroTimerMath.formatMmSs(state.remainingSeconds),
                progress = state.progress,
                isRunning = state.isRunning,
                activeColor = activeColor,
                onTapWhenIdle = {
                    if (!state.hasActiveSession) {
                        showDurationDialog = true
                    }
                }
            )

            if (state.autoDndEnabled && state.mode == PomodoroMode.FOCUS) {
                Spacer(modifier = Modifier.height(12.dp))
                DndStatusBadge(
                    isRunning = state.isRunning,
                    hasDndPermission = hasDndPermission,
                    onRequestPermission = {
                        context.startActivity(FocusDndManager.createPolicySettingsIntent())
                    }
                )
            }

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

            Spacer(modifier = Modifier.height(22.dp))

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

    if (showDurationDialog) {
        DurationEditorDialog(
            initialFocusSeconds = state.focusSeconds,
            initialShortBreakSeconds = state.shortBreakSeconds,
            initialLongBreakSeconds = state.longBreakSeconds,
            hasActiveSession = state.hasActiveSession,
            onDismiss = { showDurationDialog = false },
            onSave = { focusSec, shortSec, longSec ->
                viewModel.updateDurationsSeconds(focusSec, shortSec, longSec)
                showDurationDialog = false
            }
        )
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
    activeColor: Color,
    onTapWhenIdle: () -> Unit
) {
    val animatedProgressState = animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 350),
        label = "timer_progress"
    )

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
        modifier = Modifier
            .size(236.dp)
            .clip(RoundedCornerShape(118.dp))
            .clickable(enabled = !isRunning, onClick = onTapWhenIdle)
    ) {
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DurationEditorDialog(
    initialFocusSeconds: Int,
    initialShortBreakSeconds: Int,
    initialLongBreakSeconds: Int,
    hasActiveSession: Boolean,
    onDismiss: () -> Unit,
    onSave: (focusSeconds: Int, shortBreakSeconds: Int, longBreakSeconds: Int) -> Unit
) {
    var focusSec by remember { mutableIntStateOf(initialFocusSeconds.coerceIn(1, 120 * 60)) }
    var shortSec by remember { mutableIntStateOf(initialShortBreakSeconds.coerceIn(1, 60 * 60)) }
    var longSec by remember { mutableIntStateOf(initialLongBreakSeconds.coerceIn(1, 90 * 60)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chỉnh thời lượng Pomodoro") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Chọn nhanh:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AssistChip(
                        onClick = {
                            focusSec = 10
                            shortSec = 5
                            longSec = 8
                        },
                        label = { Text("Demo (10s / 5s / 8s)") }
                    )
                    AssistChip(
                        onClick = {
                            focusSec = 25 * 60
                            shortSec = 5 * 60
                            longSec = 15 * 60
                        },
                        label = { Text("Chuẩn (25p / 5p / 15p)") }
                    )
                    AssistChip(
                        onClick = {
                            focusSec = 50 * 60
                            shortSec = 10 * 60
                            longSec = 20 * 60
                        },
                        label = { Text("Học sâu (50p / 10p / 20p)") }
                    )
                }

                DurationInputRow(
                    title = "Tập trung",
                    totalSeconds = focusSec,
                    maxMinutes = 120,
                    onSecondsChange = { focusSec = it }
                )
                DurationInputRow(
                    title = "Nghỉ ngắn",
                    totalSeconds = shortSec,
                    maxMinutes = 60,
                    onSecondsChange = { shortSec = it }
                )
                DurationInputRow(
                    title = "Nghỉ dài",
                    totalSeconds = longSec,
                    maxMinutes = 90,
                    onSecondsChange = { longSec = it }
                )

                if (focusSec < 1 || shortSec < 1 || longSec < 1) {
                    Text(
                        text = "Thời lượng mỗi chế độ tối thiểu 1 giây.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (hasActiveSession) {
                    Text(
                        text = "Phiên đang chạy sẽ giữ nguyên; thời lượng mới áp dụng sau khi Đặt lại hoặc xong phiên.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = focusSec >= 1 && shortSec >= 1 && longSec >= 1,
                onClick = { onSave(focusSec, shortSec, longSec) }
            ) {
                Text("Áp dụng")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        }
    )
}

@Composable
private fun DurationInputRow(
    title: String,
    totalSeconds: Int,
    maxMinutes: Int,
    onSecondsChange: (Int) -> Unit
) {
    val maxTotalSeconds = maxMinutes * 60
    var minText by remember { mutableStateOf((totalSeconds / 60).toString()) }
    var secText by remember { mutableStateOf((totalSeconds % 60).toString()) }

    LaunchedEffect(totalSeconds) {
        val currentParsed = ((minText.toIntOrNull() ?: 0) * 60 + (secText.toIntOrNull() ?: 0))
            .coerceAtMost(maxTotalSeconds)
        if (currentParsed != totalSeconds) {
            minText = (totalSeconds / 60).toString()
            secText = (totalSeconds % 60).toString()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = PomodoroTimerMath.formatMmSs(totalSeconds),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = {
                    val step = if (totalSeconds <= 60) 5 else 60
                    val next = (totalSeconds - step).coerceAtLeast(1)
                    minText = (next / 60).toString()
                    secText = (next % 60).toString()
                    onSecondsChange(next)
                },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Giảm $title")
            }

            OutlinedTextField(
                value = minText,
                onValueChange = { raw ->
                    val digits = raw.filter(Char::isDigit).take(3)
                    val m = (digits.toIntOrNull() ?: 0).coerceIn(0, maxMinutes)
                    minText = if (digits.isEmpty()) "" else m.toString()
                    val s = (secText.toIntOrNull() ?: 0).coerceIn(0, 59)
                    onSecondsChange((m * 60 + s).coerceAtMost(maxTotalSeconds))
                },
                label = { Text("Phút") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )

            OutlinedTextField(
                value = secText,
                onValueChange = { raw ->
                    val digits = raw.filter(Char::isDigit).take(2)
                    val s = (digits.toIntOrNull() ?: 0).coerceIn(0, 59)
                    secText = if (digits.isEmpty()) "" else s.toString()
                    val m = (minText.toIntOrNull() ?: 0).coerceIn(0, maxMinutes)
                    onSecondsChange((m * 60 + s).coerceAtMost(maxTotalSeconds))
                },
                label = { Text("Giây") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )

            IconButton(
                onClick = {
                    val step = if (totalSeconds < 60) 5 else 60
                    val next = (totalSeconds + step).coerceAtMost(maxTotalSeconds)
                    minText = (next / 60).toString()
                    secText = (next % 60).toString()
                    onSecondsChange(next)
                },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Tăng $title")
            }
        }
    }
}

@Composable
private fun DndStatusBadge(
    isRunning: Boolean,
    hasDndPermission: Boolean,
    onRequestPermission: () -> Unit
) {
    val containerColor = if (!hasDndPermission) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val contentColor = if (!hasDndPermission) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }
    val label = when {
        !hasDndPermission -> "Chưa cấp quyền Không làm phiền — chạm để bật"
        isRunning -> "Không làm phiền: Đang bật"
        else -> "Không làm phiền: Tự bật khi tập trung"
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .then(if (!hasDndPermission) Modifier.clickable(onClick = onRequestPermission) else Modifier)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.DoNotDisturbOn,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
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
