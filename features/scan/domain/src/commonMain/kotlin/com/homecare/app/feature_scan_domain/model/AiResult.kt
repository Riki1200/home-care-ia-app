package com.homecare.app.feature_scan_domain.model

/** Which model produced an answer. Shown in the UI as 🔒 On-device / ☁️ Cloud. */
enum class AiSource { ON_DEVICE, CLOUD }

data class AiResult<T>(
    val value: T,
    val source: AiSource,
    val latencyMs: Long,
)
