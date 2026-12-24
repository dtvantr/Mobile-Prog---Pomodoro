package com.example.focusflow.core.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.focusflow.core.di.AppContainer
import com.example.focusflow.feature_habits.HabitsScreen
import com.example.focusflow.feature_pomodoro.PomodoroScreen
import com.example.focusflow.feature_settings.SettingsScreen
import com.example.focusflow.feature_stats.StatsScreen

enum class FocusFlowTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    POMODORO("pomodoro", "Tập trung", Icons.Rounded.Timer),
    HABITS("habits", "Thói quen", Icons.Rounded.CheckCircle),
    STATS("stats", "Thống kê", Icons.Rounded.BarChart),
    SETTINGS("settings", "Cài đặt", Icons.Rounded.Settings)
}

@Composable
fun FocusFlowNavHost(
    appContainer: AppContainer,
    hasNotificationPermission: Boolean = true,
    onOpenNotificationSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    var bannerDismissed by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        bottomBar = {
            NavigationBar {
                FocusFlowTab.entries.forEach { tab ->
                    val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(tab.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding)) {
            if (!hasNotificationPermission && !bannerDismissed) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Bạn đang tắt thông báo nhắc thói quen & Pomodoro.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onOpenNotificationSettings) {
                            Text("Bật")
                        }
                        IconButton(onClick = { bannerDismissed = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Đóng cảnh báo",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            NavHost(
                navController = navController,
                startDestination = FocusFlowTab.POMODORO.route,
                modifier = Modifier.weight(1f)
            ) {
                composable(FocusFlowTab.POMODORO.route) {
                    PomodoroScreen(appContainer = appContainer)
                }
                composable(FocusFlowTab.HABITS.route) {
                    HabitsScreen(appContainer = appContainer)
                }
                composable(FocusFlowTab.STATS.route) {
                    StatsScreen(appContainer = appContainer)
                }
                composable(FocusFlowTab.SETTINGS.route) {
                    SettingsScreen(
                        appContainer = appContainer,
                        hasNotificationPermission = hasNotificationPermission,
                        onOpenNotificationSettings = onOpenNotificationSettings
                    )
                }
            }
        }
    }
}
