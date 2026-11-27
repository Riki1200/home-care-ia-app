package com.homecare.app.feature_scan_domain.logics

import com.homecare.app.feature_scan_domain.ai.AiConfig
import com.homecare.app.feature_scan_domain.ai.AiEngine
import com.homecare.app.feature_scan_domain.ai.AiMode
import com.homecare.app.feature_scan_domain.ai.AiError
import com.homecare.app.feature_scan_domain.ai.AiRequest
import com.homecare.app.feature_scan_domain.debug.AiDebugEntry
import com.homecare.app.feature_scan_domain.debug.AiDebugLog
import com.homecare.app.feature_scan_domain.model.AiResult
import com.homecare.app.feature_scan_domain.prompts.Prompts
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

/**
 * Runs a structured AI request: validates the JSON with [parse], retries once with
 * "Return valid JSON only." on invalid output, and logs source + latency.
 */
class StructuredAi(
    private val engine: AiEngine,
    private val debugLog: AiDebugLog,
    private val config: AiConfig,
) {
    suspend fun <T : Any> run(
        feature: String,
        request: AiRequest,
        parse: (String) -> T?,
    ): Result<AiResult<T>> {
        var lastError: Throwable = AiError.Failure("Unknown error")
        for (attempt in 0..1) {
            val req = AiRequest(
                task = request.task,
                system = request.system,
                prompt = Prompts.withStrictJson(request.prompt, strict = attempt > 0),
                image = request.image,
                // Remote Config kill switch: nothing goes to the cloud.
                mode = if (config.cloudEnabled) request.mode else AiMode.ONLY_ON_DEVICE,
                temperature = request.temperature,
                cloudModel = config.cloudModelName,
            )
            val raw = try {
                engine.generate(req)
            } catch (e: CancellationException) {
                throw e
            } catch (e: AiError.InvalidResponse) {
                debugLog.add(AiDebugEntry(feature, null, 0, "invalid JSON"))
                lastError = e; continue
            } catch (e: Exception) {
                debugLog.add(AiDebugEntry(feature, null, 0, e.message ?: "error"))
                return Result.failure(e)
            }
            val parsed = runCatching { parse(raw.value.stripCodeFence()) }.getOrNull()
            if (parsed != null) {
                debugLog.add(AiDebugEntry(feature, raw.source, raw.latencyMs, "ok"))
                return Result.success(AiResult(parsed, raw.source, raw.latencyMs))
            }
            debugLog.add(AiDebugEntry(feature, raw.source, raw.latencyMs, "invalid JSON"))
            lastError = AiError.InvalidResponse(raw.value)
        }
        return Result.failure(lastError)
    }

    private fun String.stripCodeFence(): String =
        trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()

    companion object {
        val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }
    }
}

internal fun String?.cleanOrNull(): String? =
    this?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", true) && !it.equals("unknown", true) }
