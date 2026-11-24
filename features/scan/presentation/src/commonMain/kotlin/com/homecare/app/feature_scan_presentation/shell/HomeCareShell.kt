package com.homecare.app.feature_scan_presentation.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.homecare.app.feature_scan_presentation.components.HomeCareColors
import com.homecare.app.feature_scan_presentation.home.MyHomeScreen
import com.homecare.app.feature_scan_presentation.scan.ScanScreen
import com.homecare.app.feature_scan_presentation.seasons.SeasonsScreen
import com.homecare.app.feature_scan_presentation.settings.SettingsScreen
import com.homecare.app.feature_scan_presentation.tasks.TasksScreen

enum class HomeCareTab(val label: String, val icon: String) {
    SCAN("Scan", "📷"),
    HOME("My Home", "🏠"),
    TASKS("Tasks", "✅"),
    SEASONS("Seasons", "🌀"),
    SETTINGS("Settings", "⚙️"),
}

/** Main app shell with bottom navigation: Scan · My Home · Tasks · Seasons · Settings. */
@Composable
fun HomeCareShell() {
    var tab by rememberSaveable { mutableStateOf(HomeCareTab.SCAN) }
    Scaffold(
        bottomBar = {
            NavigationBar {
                HomeCareTab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Text(t.icon, style = MaterialTheme.typography.titleLarge) },
                        label = { Text(t.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedTextColor = HomeCareColors.Primary,
                            indicatorColor = HomeCareColors.Primary.copy(alpha = 0.15f),
                        ),
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                HomeCareTab.SCAN -> ScanScreen()
                HomeCareTab.HOME -> MyHomeScreen()
                HomeCareTab.TASKS -> TasksScreen()
                HomeCareTab.SEASONS -> SeasonsScreen()
                HomeCareTab.SETTINGS -> SettingsScreen()
            }
        }
    }
}
