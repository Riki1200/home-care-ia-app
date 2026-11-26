package com.homecare.app.feature_scan_presentation.shell

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import com.homecare.app.feature_scan_domain.settings.SettingsStore
import com.homecare.app.feature_scan_presentation.onboarding.OnboardingScreen
import org.koin.compose.koinInject
import androidx.compose.runtime.LaunchedEffect
import com.homecare.app.feature_scan_domain.logics.HomeLogics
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
@Composable
fun HomeCareShell(settingsStore: SettingsStore = koinInject(), homeLogics: HomeLogics = koinInject()) {
    val loaded by settingsStore.loaded.collectAsState()
    val settings by settingsStore.settings.collectAsState()
    LaunchedEffect(loaded) {
        if (loaded && ScreenshotMode.enabled) {
            settingsStore.update { it.copy(onboarded = !ScreenshotMode.showOnboarding) }
            homeLogics.loadDemoHome()
        }
    }
    AnimatedContent(
        targetState = when {
            !loaded -> 0
            !settings.onboarded -> 1
            else -> 2
        },
        transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(250)) },
    ) { stage ->
        when (stage) {
            0 -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
            1 -> OnboardingScreen(onFinished = { settingsStore.update { it.copy(onboarded = true) } })
            else -> MainTabs()
        }
    }
}

@OptIn(ExperimentalCalfUiApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun MainTabs() {
    var selected by rememberSaveable {
        mutableIntStateOf(ScreenshotMode.value("-hcTab")?.let { name -> HomeCareTab.entries.indexOfFirst { it.name == name } }?.takeIf { it >= 0 } ?: 0)
    }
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
        Box(Modifier.fillMaxSize()) {
        // Crossfade between tabs.
        AnimatedContent(
            targetState = tab,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
        ) { current ->
            when (current) {
                HomeCareTab.SCAN -> ScanScreen(contentPadding = padding)
                HomeCareTab.HOME -> MyHomeScreen(contentPadding = padding, addItemRequests = addItemRequests)
                HomeCareTab.TASKS -> TasksScreen(contentPadding = padding)
                HomeCareTab.SEASONS -> SeasonsScreen(contentPadding = padding)
                HomeCareTab.SETTINGS -> SettingsScreen(contentPadding = padding)
            }
        }
        // Content fades out under the top bar (the native iOS 26 bar has no background of its own).
        Box(
            Modifier
                .fillMaxWidth()
                .height(padding.calculateTopPadding() + 16.dp)
                .background(
                    Brush.verticalGradient(
                        0f to background,
                        0.82f to background,
                        1f to background.copy(alpha = 0f),
                    ),
                ),
        )
        }
    }
}
