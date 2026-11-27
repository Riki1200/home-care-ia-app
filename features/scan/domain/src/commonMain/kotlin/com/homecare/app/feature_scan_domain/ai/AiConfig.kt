package com.homecare.app.feature_scan_domain.ai

/**
 * Server-side switches for the AI features, backed by Firebase Remote Config in the app layer
 * (keys below). Defaults apply when Remote Config is unreachable or a key is not set.
 */
interface AiConfig {
    /** Cloud model used by Firebase AI Logic (Gemini Developer API). */
    val cloudModelName: String

    /** Kill switch: false makes every feature run on-device only (e.g. during a quota problem). */
    val cloudEnabled: Boolean

    companion object {
        const val KEY_CLOUD_MODEL = "cloud_model_name"
        const val KEY_CLOUD_ENABLED = "cloud_enabled"
        const val DEFAULT_CLOUD_MODEL = "gemini-3.5-flash-lite"
    }
}

/** Fixed values, for tests and when Remote Config is not wired. */
class StaticAiConfig(
    override val cloudModelName: String = AiConfig.DEFAULT_CLOUD_MODEL,
    override val cloudEnabled: Boolean = true,
) : AiConfig

/** Reads raw Remote Config strings; blank means "not set" and falls back to the default. */
class RemoteAiConfig(private val read: (String) -> String?) : AiConfig {
    override val cloudModelName: String
        get() = value(AiConfig.KEY_CLOUD_MODEL) ?: AiConfig.DEFAULT_CLOUD_MODEL

    override val cloudEnabled: Boolean
        get() = value(AiConfig.KEY_CLOUD_ENABLED)?.lowercase() != "false"

    private fun value(key: String): String? = runCatching { read(key) }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }
}
