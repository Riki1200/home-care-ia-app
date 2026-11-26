package com.homecare.app.feature_scan_domain.settings

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
enum class InferencePreference {
    /** On-device first; ask before any text goes to the cloud. */
    AUTO,

    /** Never use the cloud. */
    ON_DEVICE_ONLY,

    /** Text the Privacy Router marks safe may go to the cloud without asking each time. */
    CLOUD_ALLOWED,
}

@Serializable
data class AppSettings(
    val inference: InferencePreference = InferencePreference.AUTO,
    /** Default OFF: photos never leave the device. */
    val allowPhotosToCloud: Boolean = false,
    val languageCode: String = "en",
    val currency: String = "USD",
    val showDebug: Boolean = false,
    val onboarded: Boolean = false,
)

/** Persists settings (DataStore in the data module). */
interface SettingsBackend {
    suspend fun load(): AppSettings?
    suspend fun save(settings: AppSettings)
}

/** App settings, loaded once at startup and saved on every change. */
class SettingsStore(private val backend: SettingsBackend) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()
    val current: AppSettings get() = _settings.value

    private val _loaded = MutableStateFlow(false)

    /** False until persisted settings are read (avoids flashing onboarding). */
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    init {
        scope.launch {
            runCatching { backend.load() }.getOrNull()?.let { saved -> _settings.value = saved }
            _loaded.value = true
        }
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        _settings.update(transform)
        val snapshot = _settings.value
        scope.launch { runCatching { backend.save(snapshot) } }
    }
}
