package com.homecare.app.feature_scan_presentation.session

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

/**
 * Foreground/background signal, fed by the app shell. The OS can pause or cut network work while
 * the app is in the background; work that failed during that time is retried when it returns.
 */
object AppLifecycle {
    private val _foreground = MutableStateFlow(true)
    val foreground: StateFlow<Boolean> = _foreground.asStateFlow()

    /** Incremented every time the app goes to the background. */
    var backgrounds: Int = 0
        private set

    fun onForeground() {
        _foreground.value = true
    }

    fun onBackground() {
        backgrounds++
        _foreground.value = false
    }
}

/**
 * Runs [block]. If it fails and the app went to the background meanwhile, waits until the app is
 * back in the foreground and tries once more, so leaving the app never loses the operation.
 */
suspend fun <T> retryAfterBackground(block: suspend () -> Result<T>): Result<T> {
    val mark = AppLifecycle.backgrounds
    val first = block()
    if (first.isSuccess || AppLifecycle.backgrounds == mark) return first
    AppLifecycle.foreground.first { it }
    return block()
}
