package com.homecare.app.feature_scan_domain.ai

import com.homecare.app.feature_scan_domain.model.AiResult
import kotlinx.coroutines.flow.Flow

/**
 * Platform AI engine backed by Firebase AI Logic hybrid inference.
 *
 * - Android: Gemini Nano (firebase-ai + firebase-ai-ondevice), implemented in androidApp.
 * - iOS: Apple Foundation Models via the Firebase AI Logic Swift SDK, implemented in Swift and
 *   injected at startup (Kotlin/Native cannot call Swift-only APIs).
 *
 * The engine is a thin transport: prompts, modes and privacy rules are decided in shared code.
 */
interface AiEngine {
    suspend fun onDeviceStatus(): OnDeviceStatus

    /** Starts (or resumes) the on-device model download. Emits progress in 0f..1f. */
    fun downloadOnDeviceModel(): Flow<DownloadProgress>

    /**
     * Runs one single-turn structured request and returns the model's JSON text.
     * Implementations must use the structured-output schema for [AiRequest.task]
     * and must throw [AiError.OnDeviceUnavailable] for [AiMode.ONLY_ON_DEVICE] when the
     * on-device model can't run (never fall back to the cloud in that mode).
     */
    suspend fun generate(request: AiRequest): AiResult<String>
}

/** Which structured-output schema to use. One per feature. */
enum class AiTask { DIAGNOSIS, LABEL, PLAN, PRIVACY, REPAIR_OR_REPLACE, SEASON }

/** Mirrors Firebase AI Logic's InferenceMode. */
enum class AiMode { PREFER_ON_DEVICE, ONLY_ON_DEVICE, PREFER_IN_CLOUD, ONLY_IN_CLOUD }

class AiRequest(
    val task: AiTask,
    /** System instruction (kept short for the on-device token budget). */
    val system: String,
    val prompt: String,
    /** JPEG/PNG bytes. Only allowed with ONLY_ON_DEVICE unless the user enabled photos to cloud. */
    val image: ByteArray? = null,
    val mode: AiMode,
    val temperature: Float,
    /** Cloud model for the cloud side of hybrid inference (from [AiConfig]). */
    val cloudModel: String = AiConfig.DEFAULT_CLOUD_MODEL,
)

enum class OnDeviceStatus { AVAILABLE, DOWNLOADABLE, DOWNLOADING, UNAVAILABLE }

sealed interface DownloadProgress {
    data class InProgress(val fraction: Float) : DownloadProgress
    data object Completed : DownloadProgress
    data class Failed(val message: String) : DownloadProgress
}

sealed class AiError(message: String, cause: Throwable? = null) : Exception(message, cause) {
    /** The request must stay on-device but the on-device model can't run. */
    class OnDeviceUnavailable(cause: Throwable? = null) :
        AiError("On-device model unavailable", cause)

    /** On-device quota (AICore BUSY / battery quota). Retried with backoff by the engine. */
    class Busy(cause: Throwable? = null) : AiError("On-device model is busy", cause)

    class InvalidResponse(raw: String?) : AiError("Model returned invalid JSON: ${raw?.take(200)}")

    /** The user declined to send text to the cloud. */
    class ConsentRequired(val verdict: com.homecare.app.feature_scan_domain.model.PrivacyVerdict) :
        AiError("User consent required before using the cloud")

    class Failure(message: String, cause: Throwable? = null) : AiError(message, cause)
}
