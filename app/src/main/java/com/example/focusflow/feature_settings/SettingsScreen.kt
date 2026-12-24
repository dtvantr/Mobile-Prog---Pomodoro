package com.example.focusflow.feature_settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.focusflow.core.data.preferences.AccentColor
import com.example.focusflow.core.data.preferences.ThemeMode
import com.example.focusflow.core.di.AppContainer
import com.example.focusflow.core.dnd.FocusDndManager

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    appContainer: AppContainer,
    hasNotificationPermission: Boolean = true,
    onOpenNotificationSettings: () -> Unit = {},
    viewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(
            repository = appContainer.repository,
            preferencesRepository = appContainer.preferencesRepository
        )
    )
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs = state.preferences
    val context = LocalContext.current
    val dndManager = remember(context) { FocusDndManager(context) }

    var hasDndPermission by remember { mutableStateOf(dndManager.hasPolicyAccess()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasDndPermission = dndManager.hasPolicyAccess()
    }

    var showClearConfirmDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.statusMessage) {
        if (state.statusMessage != null) {
            kotlinx.coroutines.delay(3500)
            viewModel.clearMessage()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Cài Đặt",
            style = MaterialTheme.typography.headlineSmall
        )

        state.statusMessage?.let { msg ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (state.isErrorMessage) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    }
                )
            ) {
                Text(
                    text = msg,
                    modifier = Modifier.padding(12.dp),
                    color = if (state.isErrorMessage) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    }
                )
            }
        }

        // Giao diện Sáng / Tối & Accent Color
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Giao diện", style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = prefs.themeMode == mode,
                            onClick = { viewModel.updateThemeMode(mode) },
                            label = { Text(mode.labelVi) }
                        )
                    }
                }
                Text("Màu chủ đạo", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AccentColor.entries.forEach { accent ->
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(accent.primaryHex))
                                .clickable { viewModel.updateAccentColor(accent) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (prefs.accentColor == accent) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Chế độ Không làm phiền khi chạy Pomodoro
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("Chế độ Không làm phiền (DND)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Tự động tắt thông báo gây xao nhãng khi chạy phiên Tập trung; tự mở lại khi tạm dừng hoặc hết giờ.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.autoDndEnabled,
                        onCheckedChange = { enabled ->
                            viewModel.updateAutoDndEnabled(enabled)
                            if (enabled && !hasDndPermission) {
                                context.startActivity(FocusDndManager.createPolicySettingsIntent())
                            }
                        }
                    )
                }

                if (hasDndPermission) {
                    Text(
                        text = "Đã cấp quyền truy cập Không làm phiền",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Chưa cấp quyền Không làm phiền",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                context.startActivity(FocusDndManager.createPolicySettingsIntent())
                            }
                        ) {
                            Text("Cấp quyền DND")
                        }
                    }
                }
            }
        }

        // Trạng thái quyền thông báo Android 13+
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Quyền thông báo", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (hasNotificationPermission) {
                            "Đã bật — nhận được nhắc nhở thói quen & Pomodoro"
                        } else {
                            "Đang tắt — app không thể hiện nhắc nhở"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!hasNotificationPermission) {
                    TextButton(onClick = onOpenNotificationSettings) {
                        Text("Cài đặt")
                    }
                }
            }
        }

        // Xóa dữ liệu cá nhân
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Dữ liệu ứng dụng", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Xóa toàn bộ thói quen, chuỗi Streak và lịch sử phiên.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { showClearConfirmDialog = true }) {
                    Text(
                        text = "Xóa hết",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }

    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            title = { Text("Xóa toàn bộ dữ liệu?") },
            text = {
                Text("Tất cả thói quen, chuỗi Streak và lịch sử phiên Pomodoro sẽ bị xóa vĩnh viễn.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearAllData()
                        showClearConfirmDialog = false
                    }
                ) {
                    Text("Xóa hết", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmDialog = false }) {
                    Text("Hủy")
                }
            }
        )
    }
}
