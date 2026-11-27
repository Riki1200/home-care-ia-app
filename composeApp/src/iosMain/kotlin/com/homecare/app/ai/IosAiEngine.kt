package com.homecare.app.ai

import com.homecare.app.feature_scan_domain.ai.AiEngine
import com.homecare.app.feature_scan_domain.ai.AiError
import com.homecare.app.feature_scan_domain.ai.AiRequest
import com.homecare.app.feature_scan_domain.ai.DownloadProgress
import com.homecare.app.feature_scan_domain.ai.OnDeviceStatus
import com.homecare.app.feature_scan_domain.model.AiResult
import com.homecare.app.feature_scan_domain.model.AiSource
import com.homecare.app.feature_scan_domain.prompts.Prompts
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSData
import platform.Foundation.dataWithBytes
import kotlin.coroutines.resume

/** Shared [AiEngine] backed by the Swift [IosAiBridge]. */
class IosAiEngine(private val bridge: IosAiBridge) : AiEngine {

    override suspend fun onDeviceStatus(): OnDeviceStatus = suspendCancellableCoroutine { cont ->
        bridge.onDeviceStatus { status ->
            if (cont.isActive) cont.resume(
                when (status) {
                    "AVAILABLE" -> OnDeviceStatus.AVAILABLE
                    "DOWNLOADING" -> OnDeviceStatus.DOWNLOADING
                    else -> OnDeviceStatus.UNAVAILABLE
                },
            )
        }
    }

    /** Apple Intelligence models are managed by the OS: the app can't trigger a download. */
    override fun downloadOnDeviceModel(): Flow<DownloadProgress> =
        flowOf(DownloadProgress.Failed("On iOS the model is downloaded by the system when Apple Intelligence is on."))

    override suspend fun generate(request: AiRequest): AiResult<String> {
        val response = suspendCancellableCoroutine { cont ->
            bridge.generate(
                IosAiRequest(
                    task = request.task.name,
                    system = request.system,
                    // No structured output for hybrid on iOS yet: describe the JSON shape in the prompt.
                    prompt = request.prompt + "\n" + Prompts.jsonShape(request.task),
                    image = request.image?.toNSData(),
                    mode = request.mode.name,
                    temperature = request.temperature,
                    cloudModel = request.cloudModel,
                ),
            ) { if (cont.isActive) cont.resume(it) }
        }
        when (response.errorCode) {
            null -> Unit
            "ON_DEVICE_UNAVAILABLE" -> throw AiError.OnDeviceUnavailable()
            "INVALID_RESPONSE" -> throw AiError.InvalidResponse(response.errorMessage)
            else -> throw AiError.Failure(response.errorMessage ?: "AI request failed")
        }
        val text = response.text ?: throw AiError.InvalidResponse(null)
        return AiResult(
            value = text,
            source = if (response.onDevice) AiSource.ON_DEVICE else AiSource.CLOUD,
            latencyMs = response.latencyMs,
        )
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun ByteArray.toNSData(): NSData = usePinned { pinned ->
    NSData.dataWithBytes(pinned.addressOf(0), size.toULong())
}
