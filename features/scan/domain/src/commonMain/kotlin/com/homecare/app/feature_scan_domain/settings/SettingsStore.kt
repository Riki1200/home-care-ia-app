package com.homecare.app.feature_scan_domain.settings

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class InferencePreference {
    /** On-device first; ask before any text goes to the cloud. */
    AUTO,

    /** Never use the cloud. */
    ON_DEVICE_ONLY,

    /** Text the Privacy Router marks safe may go to the cloud without asking each time. */
    CLOUD_ALLOWED,
}

data class AppSettings(
    val inference: InferencePreference = InferencePreference.AUTO,
    /** Default OFF: photos never leave the device. */
    val allowPhotosToCloud: Boolean = false,
    val languageCode: String = "en",
    val currency: String = "USD",
    val showDebug: Boolean = false,
)

/** App settings (in memory; persisted with DataStore in a later milestone). */
class SettingsStore {
    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()
    val current: AppSettings get() = _settings.value

    fun update(transform: (AppSettings) -> AppSettings) = _settings.update(transform)
}
