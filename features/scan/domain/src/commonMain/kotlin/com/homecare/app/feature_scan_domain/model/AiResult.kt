package com.homecare.app.feature_scan_domain.model

import kotlinx.serialization.Serializable

/** Which model produced an answer. Shown in the UI as "On-device" / "Cloud". */
@Serializable
enum class AiSource { ON_DEVICE, CLOUD }

@Serializable
data class AiResult<T>(
    val value: T,
    val source: AiSource,
    val latencyMs: Long,
)
