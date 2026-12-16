package com.example.focusflow.feature_settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    appContainer: AppContainer,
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

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = viewModel.buildBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    }
                }.onSuccess {
                    viewModel.notifyMessage("Đã xuất file sao lưu JSON thành công!")
                }.onFailure { err ->
                    viewModel.notifyMessage("Lỗi xuất file: ${err.message}")
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Không đọc được file")
                }.onSuccess { json ->
                    viewModel.restoreFromBackupJson(json)
                }.onFailure { err ->
                    viewModel.notifyMessage("Lỗi đọc file: ${err.message}")
                }
            }
        }
    }

    LaunchedEffect(state.statusMessage) {
        if (state.statusMessage != null) {
            kotlinx.coroutines.delay(3000)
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
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = msg,
                    modifier = Modifier.padding(12.dp),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Giao diện Sáng / Tối & Accent Color
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Giao diện", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

        // Sao lưu, Khôi phục & Nạp dữ liệu Demo
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Dữ liệu & Sao lưu", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { exportLauncher.launch("focusflow_backup.json") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Xuất JSON")
                    }
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/json")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Nhập JSON")
                    }
                }
                OutlinedButton(
                    onClick = viewModel::seedDemoData,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Nạp dữ liệu Demo (kiểm thử biểu đồ)")
                }
            }
        }
    }
}
