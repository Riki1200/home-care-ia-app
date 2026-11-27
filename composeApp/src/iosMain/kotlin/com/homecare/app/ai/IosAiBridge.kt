package com.homecare.app.ai

import platform.Foundation.NSData

/**
 * Implemented in Swift by `SwiftAiEngine` (iosApp) using the Firebase AI Logic Swift SDK
 * (hybrid: Apple Foundation Models on-device + Gemini in the cloud) and Apple Vision.
 *
 * Swift can't implement Kotlin `suspend` functions, so this bridge uses callbacks;
 * [IosAiEngine] adapts it to the shared [com.homecare.app.feature_scan_domain.ai.AiEngine].
 */
interface IosAiBridge {
    /** Calls back with "AVAILABLE", "DOWNLOADING" or "UNAVAILABLE". */
    fun onDeviceStatus(completion: (String) -> Unit)

    fun generate(request: IosAiRequest, completion: (IosAiResponse) -> Unit)
}

class IosAiRequest(
    /** DIAGNOSIS, LABEL, PLAN, PRIVACY, REPAIR_OR_REPLACE, SEASON. */
    val task: String,
    val system: String,
    val prompt: String,
    /** Photo bytes. On iOS the photo is turned into text with Apple Vision ON DEVICE; it is never uploaded. */
    val image: NSData?,
    /** PREFER_ON_DEVICE, ONLY_ON_DEVICE, PREFER_IN_CLOUD or ONLY_IN_CLOUD. */
    val mode: String,
    val temperature: Float,
    /** Cloud model name for Firebase AI Logic (from Remote Config). */
    val cloudModel: String,
)

class IosAiResponse(
    val text: String?,
    val onDevice: Boolean,
    val latencyMs: Long,
    /** null on success; otherwise ON_DEVICE_UNAVAILABLE, INVALID_RESPONSE or FAILURE. */
    val errorCode: String?,
    val errorMessage: String?,
)
