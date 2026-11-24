package com.homecare.app.feature_scan_domain.ai

import com.homecare.app.feature_scan_domain.model.AiResult
import com.homecare.app.feature_scan_domain.model.Diagnosis
import kotlinx.coroutines.flow.Flow

/**
 * Platform AI engine backed by Firebase AI Logic hybrid inference.
 *
 * - Android: Gemini Nano (firebase-ai + firebase-ai-ondevice), implemented in androidApp.
 * - iOS: Apple Foundation Models via the Firebase AI Logic Swift SDK, implemented in Swift and
 *   injected at startup (Kotlin/Native cannot call Swift-only APIs).
 *
 * Implementations must NEVER send a photo to the cloud unless [DiagnoseRequest.allowPhotoToCloud].
 */
interface AiEngine {
    suspend fun onDeviceStatus(): OnDeviceStatus

    /** Starts (or resumes) the on-device model download. Emits progress in 0f..1f. */
    fun downloadOnDeviceModel(): Flow<DownloadProgress>

    /** Returns the raw JSON text produced by the model (validated by the caller). */
    suspend fun diagnose(request: DiagnoseRequest): AiResult<String>
}

class DiagnoseRequest(
    /** JPEG/PNG bytes, or null for a text-only description. */
    val image: ByteArray?,
    val note: String,
    val language: String,
    val allowPhotoToCloud: Boolean,
    /** Appended on the retry after an invalid JSON response. */
    val strictJson: Boolean = false,
)

enum class OnDeviceStatus { AVAILABLE, DOWNLOADABLE, DOWNLOADING, UNAVAILABLE }

sealed interface DownloadProgress {
    data class InProgress(val fraction: Float) : DownloadProgress
    data object Completed : DownloadProgress
    data class Failed(val message: String) : DownloadProgress
}

sealed class AiError(message: String, cause: Throwable? = null) : Exception(message, cause) {
    /** The photo cannot be processed on-device and sending it to the cloud is not allowed. */
    class OnDeviceUnavailable(cause: Throwable? = null) :
        AiError("On-device model unavailable", cause)

    /** On-device quota (AICore BUSY / battery quota). Retried with backoff by the engine. */
    class Busy(cause: Throwable? = null) : AiError("On-device model is busy", cause)

    class InvalidResponse(raw: String?) : AiError("Model returned invalid JSON: ${raw?.take(200)}")

    class Failure(message: String, cause: Throwable? = null) : AiError(message, cause)
}
