package com.example.focusflow.feature_settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.focusflow.core.data.preferences.AccentColor
import com.example.focusflow.core.data.preferences.ThemeMode
import com.example.focusflow.core.di.AppContainer
import com.example.focusflow.core.util.DateUtils
import kotlinx.coroutines.launch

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
    val scope = rememberCoroutineScope()

    var focusSlider by remember(prefs.focusMinutes) { mutableFloatStateOf(prefs.focusMinutes.toFloat()) }
    var shortSlider by remember(prefs.shortBreakMinutes) { mutableFloatStateOf(prefs.shortBreakMinutes.toFloat()) }
    var longSlider by remember(prefs.longBreakMinutes) { mutableFloatStateOf(prefs.longBreakMinutes.toFloat()) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = viewModel.buildBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Không thể mở file để ghi")
                }.onSuccess {
                    viewModel.notifyMessage("Đã xuất file sao lưu JSON thành công!")
                }.onFailure { err ->
                    viewModel.notifyMessage("Lỗi xuất JSON: ${err.message}", isError = true)
                }
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val csv = viewModel.buildCsvReport()
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: error("Không thể mở file để ghi")
                }.onSuccess {
                    viewModel.notifyMessage("Đã xuất báo cáo CSV thành công!")
                }.onFailure { err ->
                    viewModel.notifyMessage("Lỗi xuất CSV: ${err.message}", isError = true)
                }
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Không đọc được file")
                }.onSuccess { json ->
                    viewModel.prepareRestoreFromJson(json)
                }.onFailure { err ->
                    viewModel.notifyMessage("Lỗi đọc file: ${err.message}", isError = true)
                }
            }
        }
    }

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
            text = "Cài Đặt & Sao Lưu",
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

        // Tùy chỉnh thời lượng Pomodoro
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Thời lượng Pomodoro", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))

                Text("Tập trung: ${focusSlider.toInt()} phút", style = MaterialTheme.typography.bodyMedium)
                Slider(value = focusSlider, onValueChange = { focusSlider = it }, valueRange = 5f..60f)

                Text("Nghỉ ngắn: ${shortSlider.toInt()} phút", style = MaterialTheme.typography.bodyMedium)
                Slider(value = shortSlider, onValueChange = { shortSlider = it }, valueRange = 1f..15f)

                Text("Nghỉ dài: ${longSlider.toInt()} phút", style = MaterialTheme.typography.bodyMedium)
                Slider(value = longSlider, onValueChange = { longSlider = it }, valueRange = 5f..30f)

                Button(
                    onClick = {
                        viewModel.updatePomodoroDurations(
                            focus = focusSlider.toInt(),
                            shortBreak = shortSlider.toInt(),
                            longBreak = longSlider.toInt()
                        )
                    },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Lưu thời lượng")
                }
            }
        }

        // Sao lưu JSON, Xuất báo cáo CSV & Dữ liệu Demo
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Dữ liệu & Sao lưu", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { exportJsonLauncher.launch("focusflow_backup_${DateUtils.todayIso()}.json") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Xuất JSON")
                    }
                    OutlinedButton(
                        onClick = { importJsonLauncher.launch(arrayOf("application/json", "text/plain")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Nhập JSON")
                    }
                }
                OutlinedButton(
                    onClick = { exportCsvLauncher.launch("focusflow_report_${DateUtils.todayIso()}.csv") },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Xuất báo cáo CSV (Excel)")
                }
                OutlinedButton(
                    onClick = viewModel::seedDemoData,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Nạp dữ liệu Demo (kiểm thử biểu đồ)")
                }
                TextButton(
                    onClick = { showClearConfirmDialog = true },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text(
                        text = "Xóa toàn bộ dữ liệu",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }

    state.pendingRestore?.let { preview ->
        AlertDialog(
            onDismissRequest = viewModel::cancelRestore,
            title = { Text("Xác nhận khôi phục dữ liệu") },
            text = {
                Text(
                    "File sao lưu gồm ${preview.habitsCount} thói quen, " +
                        "${preview.logsCount} lượt hoàn thành và ${preview.sessionsCount} phiên Pomodoro.\n\n" +
                        "Dữ liệu hiện tại sẽ bị thay thế hoàn toàn. Bạn có muốn tiếp tục?"
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmRestore) {
                    Text("Khôi phục")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelRestore) {
                    Text("Hủy")
                }
            }
        )
    }

    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            title = { Text("Xóa toàn bộ dữ liệu?") },
            text = {
                Text("Tất cả thói quen, chuỗi Streak và lịch sử phiên Pomodoro sẽ bị xóa vĩnh viễn. Bạn nên Xuất JSON trước khi xóa.")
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
