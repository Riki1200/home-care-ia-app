package com.homecare.app.feature_scan_presentation.shell

/** Process launch arguments (iOS: NSProcessInfo; Android: none). */
expect fun launchArguments(): List<String>

/**
 * Screenshot mode for store/hackathon images, driven by launch arguments. Example (iOS):
 *   xcrun simctl launch booted com.remeodev.homecareapp -hcScreenshot -hcTab TASKS
 *   xcrun simctl launch booted com.remeodev.homecareapp -hcScreenshot -hcScanText "AC drips water"
 *   xcrun simctl launch booted com.remeodev.homecareapp -hcScreenshot -hcOnDeviceOnly -hcTab SEASONS -hcSeason RAINY
 *   xcrun simctl launch booted com.remeodev.homecareapp -hcScreenshot -hcOnDeviceOnly -hcTab HOME -hcRepair
 * It skips onboarding, loads the sample home, opens a tab and can auto-run a scan.
 * Without "-hcScreenshot" nothing changes.
 */
object ScreenshotMode {
    private val args by lazy { runCatching { launchArguments() }.getOrDefault(emptyList()) }
    val enabled: Boolean get() = "-hcScreenshot" in args
    val showOnboarding: Boolean get() = "-hcOnboarding" in args

    fun flag(name: String): Boolean = enabled && name in args

    fun value(flag: String): String? = if (!enabled) null else args.indexOf(flag).takeIf { it >= 0 }?.let { args.getOrNull(it + 1) }
}
