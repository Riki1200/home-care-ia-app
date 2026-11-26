package com.homecare.app.feature_scan_presentation.shell

import platform.Foundation.NSProcessInfo

actual fun launchArguments(): List<String> = NSProcessInfo.processInfo.arguments.map { it.toString() }
