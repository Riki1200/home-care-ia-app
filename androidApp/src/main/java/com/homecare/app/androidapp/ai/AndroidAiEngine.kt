package com.homecare.app.androidapp.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.InferenceSource
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.ai
import com.google.firebase.ai.ondevice.DownloadStatus
import com.google.firebase.ai.ondevice.FirebaseAIOnDevice
import com.google.firebase.ai.ondevice.OnDeviceModelStatus
import com.google.firebase.ai.type.FirebaseAIOnDeviceNotAvailableException
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.SerializationException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.homecare.app.feature_scan_domain.ai.AiEngine
import com.homecare.app.feature_scan_domain.ai.AiError
import com.homecare.app.feature_scan_domain.ai.DiagnoseRequest
import com.homecare.app.feature_scan_domain.ai.DownloadProgress
import com.homecare.app.feature_scan_domain.ai.OnDeviceStatus
import com.homecare.app.feature_scan_domain.model.AiResult
import com.homecare.app.feature_scan_domain.model.AiSource
import com.homecare.app.feature_scan_domain.prompts.Prompts
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlin.time.TimeSource

/**
 * Firebase AI Logic hybrid engine for Android: Gemini Nano on-device (AICore) with Gemini
 * in the cloud as fallback, depending on the [InferenceMode] chosen per request.
 *
 * Privacy rule: a photo is only processed with [InferenceMode.ONLY_ON_DEVICE] unless the user
 * explicitly allowed photos to the cloud, so it can never silently fall back to the cloud.
 */
@OptIn(PublicPreviewAPI::class)
class AndroidAiEngine(
    private val cloudModelName: () -> String,
) : AiEngine {

    private val ai by lazy { Firebase.ai(backend = GenerativeBackend.googleAI()) }
    private val models = mutableMapOf<Pair<InferenceMode, String>, GenerativeModel>()

    private fun model(mode: InferenceMode, temperature: Float): GenerativeModel {
        val name = cloudModelName()
        return synchronized(models) {
            models.getOrPut(mode to name) {
                ai.generativeModel(
                    modelName = name,
                    generationConfig = generationConfig { this.temperature = temperature },
                    onDeviceConfig = OnDeviceConfig(
                        mode = mode,
                        maxOutputTokens = ON_DEVICE_MAX_OUTPUT_TOKENS,
                        temperature = temperature,
                    ),
                )
            }
        }
    }

    override suspend fun onDeviceStatus(): OnDeviceStatus = try {
        when (FirebaseAIOnDevice.checkStatus()) {
            OnDeviceModelStatus.AVAILABLE -> OnDeviceStatus.AVAILABLE
            OnDeviceModelStatus.DOWNLOADABLE -> OnDeviceStatus.DOWNLOADABLE
            OnDeviceModelStatus.DOWNLOADING -> OnDeviceStatus.DOWNLOADING
            else -> OnDeviceStatus.UNAVAILABLE
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        OnDeviceStatus.UNAVAILABLE
    }

    override fun downloadOnDeviceModel(): Flow<DownloadProgress> {
        var total = 0L
        return FirebaseAIOnDevice.download()
            .mapNotNull { status ->
                when (status) {
                    is DownloadStatus.DownloadStarted -> {
                        total = status.bytesToDownload; DownloadProgress.InProgress(0f)
                    }
                    is DownloadStatus.DownloadInProgress -> DownloadProgress.InProgress(
                        if (total > 0) (status.totalBytesDownloaded.toFloat() / total).coerceIn(0f, 1f) else 0f,
                    )
                    is DownloadStatus.DownloadCompleted -> DownloadProgress.Completed
                    is DownloadStatus.DownloadFailed -> DownloadProgress.Failed("Download failed")
                    else -> null
                }
            }
            .catch { emit(DownloadProgress.Failed(it.message ?: "Download failed")) }
    }

    override suspend fun diagnose(request: DiagnoseRequest): AiResult<String> =
        withContext(Dispatchers.IO) {
            val bitmap = request.image?.let { decodeScaled(it) }
            val photoMustStayOnDevice = bitmap != null && !request.allowPhotoToCloud
            if (photoMustStayOnDevice && onDeviceStatus() != OnDeviceStatus.AVAILABLE) {
                throw AiError.OnDeviceUnavailable()
            }
            val mode = if (photoMustStayOnDevice) InferenceMode.ONLY_ON_DEVICE else InferenceMode.PREFER_ON_DEVICE
            val model = model(mode, Prompts.TEMPERATURE_EXTRACTION)
            // Single-turn prompt; the system instruction is inlined to work on-device too.
            val prompt = content {
                bitmap?.let { image(it) }
                text(
                    Prompts.diagnosisSystem(request.language) + "\n\n" +
                        Prompts.diagnosisUser(bitmap != null, request.note, request.strictJson),
                )
            }
            val started = TimeSource.Monotonic.markNow()
            val response = withBusyBackoff {
                try {
                    model.generateObject(DiagnosisSchema.firebaseAISchema(), prompt)
                } catch (e: FirebaseAIOnDeviceNotAvailableException) {
                    throw AiError.OnDeviceUnavailable(e)
                } catch (e: SerializationException) {
                    throw AiError.InvalidResponse(e.message)
                }
            }
            val latency = started.elapsedNow().inWholeMilliseconds
            val dto = runCatching { response.getObject() }.getOrNull()
                ?: throw AiError.InvalidResponse(response.response.text)
            AiResult(
                value = dto.toJson(),
                source = response.response.inferenceSource.toAiSource(mode),
                latencyMs = latency,
            )
        }

    /** AICore enforces a per-app quota and returns BUSY: retry with exponential backoff. */
    private suspend fun <T> withBusyBackoff(block: suspend () -> T): T {
        var delayMs = 500L
        repeat(3) {
            try {
                return block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: AiError) {
                throw e
            } catch (e: Exception) {
                if (!e.isBusy()) throw AiError.Failure(e.message ?: "AI request failed", e)
                delay(delayMs); delayMs *= 2
            }
        }
        return try {
            block()
        } catch (e: Exception) {
            if (e.isBusy()) throw AiError.Busy(e) else throw e
        }
    }

    private fun Throwable.isBusy(): Boolean {
        val text = generateSequence(this) { it.cause }.joinToString(" ") { "${it::class.simpleName} ${it.message}" }
        return text.contains("BUSY", ignoreCase = true) || text.contains("QUOTA", ignoreCase = true)
    }

    private fun InferenceSource?.toAiSource(mode: InferenceMode): AiSource = when (this) {
        InferenceSource.ON_DEVICE -> AiSource.ON_DEVICE
        InferenceSource.IN_CLOUD -> AiSource.CLOUD
        // Not reported: infer from the mode used.
        else -> if (mode == InferenceMode.ONLY_ON_DEVICE) AiSource.ON_DEVICE else AiSource.CLOUD
    }

    private fun DiagnosisSchema.toJson(): String = buildJsonObject {
        put("item", item)
        put("category", category)
        put("condition", condition)
        put("severity", severity)
        put("action", action)
        put("urgency_days", urgencyDays)
        put("diy", diy)
        putJsonArray("steps") { steps.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } }
        put("safety_note", safetyNote)
        put("summary", summary)
    }.toString()

    /** Gemini Nano takes ONE Bitmap; downscale to keep memory and tokens low. */
    private fun decodeScaled(bytes: ByteArray): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_IMAGE_SIDE) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: throw AiError.Failure("Could not read the image. Use a JPEG or PNG photo.")
    }

    companion object {
        /** Default cloud model; overridable through Remote Config. */
        const val DEFAULT_CLOUD_MODEL = "gemini-3.5-flash-lite"
        private const val ON_DEVICE_MAX_OUTPUT_TOKENS = 384
        private const val MAX_IMAGE_SIDE = 768
    }
}
