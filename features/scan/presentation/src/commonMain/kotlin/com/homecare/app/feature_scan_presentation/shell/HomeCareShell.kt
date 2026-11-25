package com.homecare.app.feature_scan_presentation.shell

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import com.homecare.app.feature_scan_presentation.home.MyHomeScreen
import com.homecare.app.feature_scan_presentation.scan.ScanScreen
import com.homecare.app.feature_scan_presentation.seasons.SeasonsScreen
import com.homecare.app.feature_scan_presentation.settings.SettingsScreen
import com.homecare.app.feature_scan_presentation.tasks.TasksScreen
import com.mohamedrejeb.calf.ui.ExperimentalCalfUiApi
import com.mohamedrejeb.calf.ui.navigation.AdaptiveNavigationBar
import com.mohamedrejeb.calf.ui.navigation.AdaptiveScaffold
import com.mohamedrejeb.calf.ui.navigation.AdaptiveTopBar
import com.mohamedrejeb.calf.ui.navigation.UIKitNavigationBarConfiguration
import com.mohamedrejeb.calf.ui.navigation.UIKitTabBarConfiguration
import com.mohamedrejeb.calf.ui.navigation.UIKitUIBarButtonItem
import com.mohamedrejeb.calf.ui.navigation.UIKitUITabBarItem
import com.mohamedrejeb.calf.ui.uikit.UIKitImage
import com.mohamedrejeb.calf.sf.symbols.SFSymbol

/**
 * [iosSymbol]/[iosSelectedSymbol] are SF Symbols used only by the native iOS tab bar
 * (UITabBar is laid out around a symbol). Android tabs are text only.
 */
enum class HomeCareTab(val title: String, val iosSymbol: String, val iosSelectedSymbol: String) {
    SCAN("Scan", SFSymbol.cameraViewfinder, SFSymbol.cameraViewfinder),
    HOME("My Home", SFSymbol.house, SFSymbol.houseFill),
    TASKS("Tasks", SFSymbol.checklist, SFSymbol.checklist),
    SEASONS("Seasons", SFSymbol.cloudSun, SFSymbol.cloudSunFill),
    SETTINGS("Settings", SFSymbol.gearshape, SFSymbol.gearshapeFill),
}

/**
 * Main shell. Navigation is adaptive (Calf):
 * - iOS: native UINavigationBar with large titles and native UITabBar (Liquid Glass on iOS 26+).
 * - Android: Material 3 top app bar and navigation bar.
 * Android tabs are text only; the iOS tab bar uses SF Symbols, as native tab bars do.
 */
@OptIn(ExperimentalCalfUiApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeCareShell() {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var addItemRequests by rememberSaveable { mutableIntStateOf(0) }
    val tab = HomeCareTab.entries[selected]
    val primary = MaterialTheme.colorScheme.primary
    val background = MaterialTheme.colorScheme.background

    AdaptiveScaffold(
        containerColor = background,
        topBar = {
            AdaptiveTopBar(
                title = { Text(tab.title, fontWeight = FontWeight.Bold) },
                actions = {
                    if (tab == HomeCareTab.HOME) {
                        TextButton(onClick = { addItemRequests++ }) { Text("Add item", fontWeight = FontWeight.SemiBold) }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = background, titleContentColor = primary),
                iosTitle = tab.title,
                iosTrailingItems = if (tab == HomeCareTab.HOME) {
                    listOf(UIKitUIBarButtonItem.title(title = "Add", onClick = { addItemRequests++ }))
                } else {
                    emptyList()
                },
                iosConfiguration = UIKitNavigationBarConfiguration(prefersLargeTitles = true),
            )
        },
        bottomBar = {
            AdaptiveNavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                iosItems = HomeCareTab.entries.map {
                    UIKitUITabBarItem(
                        title = it.title,
                        image = UIKitImage.SystemName(it.iosSymbol),
                        selectedImage = UIKitImage.SystemName(it.iosSelectedSymbol),
                    )
                },
                iosSelectedIndex = selected,
                iosOnItemSelected = { selected = it },
                iosConfiguration = UIKitTabBarConfiguration(selectedItemColor = primary),
            ) {
                HomeCareTab.entries.forEachIndexed { index, t ->
                    NavigationBarItem(
                        selected = selected == index,
                        onClick = { selected = index },
                        // Text-only tabs: the label sits inside the selection indicator.
                        icon = {
                            Text(
                                t.title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected == index) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        when (tab) {
            HomeCareTab.SCAN -> ScanScreen(contentPadding = padding)
            HomeCareTab.HOME -> MyHomeScreen(contentPadding = padding, addItemRequests = addItemRequests)
            HomeCareTab.TASKS -> TasksScreen(contentPadding = padding)
            HomeCareTab.SEASONS -> SeasonsScreen(contentPadding = padding)
            HomeCareTab.SETTINGS -> SettingsScreen(contentPadding = padding)
        }
    }
}
