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
import com.homecare.app.feature_scan_domain.ai.AiMode
import com.homecare.app.feature_scan_domain.ai.AiRequest
import com.homecare.app.feature_scan_domain.ai.AiTask
import com.homecare.app.feature_scan_domain.ai.DownloadProgress
import com.homecare.app.feature_scan_domain.ai.OnDeviceStatus
import com.homecare.app.feature_scan_domain.model.AiResult
import com.homecare.app.feature_scan_domain.model.AiSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.withContext
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.JsonSchema
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.milliseconds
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

    override suspend fun generate(request: AiRequest): AiResult<String> =
        withContext(Dispatchers.IO) {
            val mode = request.mode.toInferenceMode()
            if (mode == InferenceMode.ONLY_ON_DEVICE && onDeviceStatus() != OnDeviceStatus.AVAILABLE) {
                throw AiError.OnDeviceUnavailable()
            }
            val bitmap = request.image?.let { decodeScaled(it) }
            val model = model(mode, request.temperature)
            // Single-turn prompt; the system instruction is inlined so it also works on-device.
            val prompt = content {
                bitmap?.let { image(it) }
                text(request.system + "\n\n" + request.prompt)
            }
            val started = TimeSource.Monotonic.markNow()
            val (json, response) = withBusyBackoff {
                try {
                    when (request.task) {
                        AiTask.DIAGNOSIS -> generate(model, DiagnosisSchema.firebaseAISchema(), prompt, DiagnosisSchema.serializer())
                        AiTask.LABEL -> generate(model, LabelSchema.firebaseAISchema(), prompt, LabelSchema.serializer())
                        AiTask.PLAN -> generate(model, PlanSchema.firebaseAISchema(), prompt, PlanSchema.serializer())
                        AiTask.PRIVACY -> generate(model, PrivacySchema.firebaseAISchema(), prompt, PrivacySchema.serializer())
                        AiTask.REPAIR_OR_REPLACE -> generate(model, RepairSchema.firebaseAISchema(), prompt, RepairSchema.serializer())
                        AiTask.SEASON -> generate(model, SeasonSchema.firebaseAISchema(), prompt, SeasonSchema.serializer())
                    }
                } catch (e: FirebaseAIOnDeviceNotAvailableException) {
                    throw AiError.OnDeviceUnavailable(e)
                } catch (e: SerializationException) {
                    throw AiError.InvalidResponse(e.message)
                }
            }
            AiResult(
                value = json,
                source = response.inferenceSource.toAiSource(mode),
                latencyMs = started.elapsedNow().inWholeMilliseconds,
            )
        }

    private suspend fun <T : Any> generate(
        model: GenerativeModel,
        schema: JsonSchema<T>,
        prompt: Content,
        serializer: KSerializer<T>,
    ): Pair<String, GenerateContentResponse> {
        val response = model.generateObject(schema, prompt)
        val obj = runCatching { response.getObject() }.getOrNull()
            ?: throw AiError.InvalidResponse(response.response.text)
        return json.encodeToString(serializer, obj) to response.response
    }

    private fun AiMode.toInferenceMode() = when (this) {
        AiMode.PREFER_ON_DEVICE -> InferenceMode.PREFER_ON_DEVICE
        AiMode.ONLY_ON_DEVICE -> InferenceMode.ONLY_ON_DEVICE
        AiMode.PREFER_IN_CLOUD -> InferenceMode.PREFER_IN_CLOUD
        AiMode.ONLY_IN_CLOUD -> InferenceMode.ONLY_IN_CLOUD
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
                delay(delayMs.milliseconds); delayMs *= 2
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
        private val json = Json { encodeDefaults = true }
    }
}
