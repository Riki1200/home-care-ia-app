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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusWeak
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CenterFocusWeak
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WbCloudy
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import com.homecare.app.feature_scan_domain.settings.SettingsStore
import com.homecare.app.feature_scan_presentation.onboarding.OnboardingScreen
import org.koin.compose.koinInject
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.homecare.app.feature_scan_presentation.session.AppLifecycle
import com.homecare.app.feature_scan_presentation.session.TabMemory
import com.homecare.app.feature_scan_presentation.repair.RepairDialogHost
import com.homecare.app.feature_scan_presentation.repair.RepairSession
import com.homecare.app.feature_scan_presentation.seasons.SeasonSession
import com.homecare.app.feature_scan_domain.model.RepairSubject
import com.homecare.app.feature_scan_domain.model.Season
import com.homecare.app.feature_scan_domain.scheduling.TaskScheduler
import com.homecare.app.feature_scan_domain.settings.InferencePreference
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.LaunchedEffect
import com.homecare.app.feature_scan_domain.logics.HomeLogics
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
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
 * Navigation symbols: SF Symbols in the native iOS tab bar, Material outlined icons on Android.
 * They are the only icons in the app (navigation bars are designed around them).
 */
enum class HomeCareTab(
    val title: String,
    val iosSymbol: String,
    val iosSelectedSymbol: String,
    val androidIcon: ImageVector,
    val androidSelectedIcon: ImageVector,
) {
    SCAN("Scan", SFSymbol.cameraViewfinder, SFSymbol.cameraViewfinder, Icons.Outlined.CenterFocusWeak, Icons.Filled.CenterFocusWeak),
    HOME("My Home", SFSymbol.house, SFSymbol.houseFill, Icons.Outlined.Home, Icons.Filled.Home),
    TASKS("Tasks", SFSymbol.checklist, SFSymbol.checklist, Icons.Outlined.Checklist, Icons.Filled.Checklist),
    SEASONS("Seasons", SFSymbol.cloudSun, SFSymbol.cloudSunFill, Icons.Outlined.WbCloudy, Icons.Filled.WbCloudy),
    SETTINGS("Settings", SFSymbol.gearshape, SFSymbol.gearshapeFill, Icons.Outlined.Settings, Icons.Filled.Settings),
}

/**
 * Main shell. Navigation is adaptive (Calf):
 * - iOS: native UINavigationBar with large titles and native UITabBar (Liquid Glass on iOS 26+).
 * - Android: Material 3 top app bar and navigation bar.
 * Android tabs are text only; the iOS tab bar uses SF Symbols, as native tab bars do.
 */
@Composable
fun HomeCareShell(
    settingsStore: SettingsStore = koinInject(),
    homeLogics: HomeLogics = koinInject(),
    seasons: SeasonSession = koinInject(),
    repair: RepairSession = koinInject(),
) {
    val loaded by settingsStore.loaded.collectAsState()
    val settings by settingsStore.settings.collectAsState()
    LaunchedEffect(loaded) {
        if (loaded && ScreenshotMode.enabled) {
            settingsStore.update {
                it.copy(
                    onboarded = !ScreenshotMode.showOnboarding,
                    inference = if (ScreenshotMode.flag("-hcOnDeviceOnly")) InferencePreference.ON_DEVICE_ONLY else it.inference,
                )
            }
            homeLogics.loadDemoHome()
            ScreenshotMode.value("-hcSeason")?.let { name ->
                Season.entries.firstOrNull { it.name == name }?.let { season ->
                    seasons.select(season)
                    if (seasons.state.value.checklists[season] == null) seasons.generate(season)
                }
            }
            if (ScreenshotMode.flag("-hcRepair")) {
                homeLogics.items.first().firstOrNull()?.let { repair.open(RepairSubject.from(it, TaskScheduler.today().year)) }
            }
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
    // The open tab is persisted, so reopening the app returns to it.
    val tabMemory = koinInject<TabMemory>()
    val remembered by tabMemory.tab.collectAsState()
    LaunchedEffect(Unit) { ScreenshotMode.value("-hcTab")?.let(tabMemory::select) }
    val selected = HomeCareTab.entries.indexOfFirst { it.name == remembered }.takeIf { it >= 0 } ?: 0
    val select: (Int) -> Unit = { tabMemory.select(HomeCareTab.entries[it].name) }

    // Lets work that failed while the app was in the background retry when it returns.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { AppLifecycle.onBackground() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { AppLifecycle.onForeground() }
    var addItemRequests by rememberSaveable { mutableIntStateOf(0) }
    val tab = HomeCareTab.entries[selected]
    val primary = MaterialTheme.colorScheme.primary
    val background = MaterialTheme.colorScheme.background
    // Android: large title that collapses on scroll (one behavior per tab so each starts expanded).
    val scrollBehavior = key(tab) { TopAppBarDefaults.exitUntilCollapsedScrollBehavior() }

    AdaptiveScaffold(
        modifier = if (isIos) Modifier else Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = background,
        topBar = {
            if (isIos) {
                AdaptiveTopBar(
                    iosTitle = tab.title,
                    iosTrailingItems = if (tab == HomeCareTab.HOME) {
                        listOf(UIKitUIBarButtonItem.title(title = "Add", onClick = { addItemRequests++ }))
                    } else {
                        emptyList()
                    },
                    iosConfiguration = UIKitNavigationBarConfiguration(prefersLargeTitles = true),
                )
            } else {
                LargeTopAppBar(
                    title = { Text(tab.title, fontWeight = FontWeight.ExtraBold) },
                    actions = {
                        if (tab == HomeCareTab.HOME) {
                            FilledTonalButton(onClick = { addItemRequests++ }, modifier = Modifier.padding(end = 8.dp)) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add item")
                            }
                        }
                    },
                    scrollBehavior = scrollBehavior,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = background,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                )
            }
        },
        bottomBar = {
            AdaptiveNavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 0.dp,
                iosItems = HomeCareTab.entries.map {
                    UIKitUITabBarItem(
                        title = it.title,
                        image = UIKitImage.SystemName(it.iosSymbol),
                        selectedImage = UIKitImage.SystemName(it.iosSelectedSymbol),
                    )
                },
                iosSelectedIndex = selected,
                iosOnItemSelected = select,
                iosConfiguration = UIKitTabBarConfiguration(selectedItemColor = primary),
            ) {
                HomeCareTab.entries.forEachIndexed { index, t ->
                    val isSelected = selected == index
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { select(index) },
                        icon = { Icon(if (isSelected) t.androidSelectedIcon else t.androidIcon, contentDescription = null) },
                        label = {
                            Text(
                                t.title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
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
            if (isIos) {
                // Content fades out under the native iOS 26 bar, which has no background of its own.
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
    // "Repair or replace?" can be opened from Scan and My Home; it stays above any tab.
    RepairDialogHost()
}
