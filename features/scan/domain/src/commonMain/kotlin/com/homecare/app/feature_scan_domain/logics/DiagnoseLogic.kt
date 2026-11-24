package com.homecare.app.feature_scan_domain.logics

import com.homecare.app.feature_scan_domain.ai.AiEngine
import com.homecare.app.feature_scan_domain.ai.AiError
import com.homecare.app.feature_scan_domain.ai.DiagnoseRequest
import com.homecare.app.feature_scan_domain.debug.AiDebugEntry
import com.homecare.app.feature_scan_domain.debug.AiDebugLog
import com.homecare.app.feature_scan_domain.model.AiResult
import com.homecare.app.feature_scan_domain.model.CareAction
import com.homecare.app.feature_scan_domain.model.Diagnosis
import com.homecare.app.feature_scan_domain.model.ItemCategory
import com.homecare.app.feature_scan_domain.model.ItemCondition
import com.homecare.app.feature_scan_domain.model.Severity
import com.homecare.app.feature_scan_domain.model.wireOf
import com.homecare.app.feature_scan_domain.prompts.Prompts
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Runs a diagnosis, validates the JSON against the schema, retries once with
 * "Return valid JSON only." and logs source + latency.
 */
class DiagnoseLogic(
    private val engine: AiEngine,
    private val debugLog: AiDebugLog,
) {
    suspend operator fun invoke(
        image: ByteArray?,
        note: String,
        languageCode: String,
        allowPhotoToCloud: Boolean,
    ): Result<AiResult<Diagnosis>> {
        val language = Prompts.languageName(languageCode)
        var lastError: Throwable? = null
        for (attempt in 0..1) {
            val request = DiagnoseRequest(
                image = image,
                note = note,
                language = language,
                allowPhotoToCloud = allowPhotoToCloud,
                strictJson = attempt > 0,
            )
            val result = runCatching { engine.diagnose(request) }
            val raw = result.getOrElse { err ->
                debugLog.add(AiDebugEntry(FEATURE, null, 0, err.message ?: "error"))
                // Only invalid JSON is retried here; availability/quota errors are final.
                if (err is AiError.InvalidResponse) {
                    lastError = err; continue
                }
                return Result.failure(err)
            }
            val parsed = parse(raw.value)
            if (parsed != null) {
                debugLog.add(AiDebugEntry(FEATURE, raw.source, raw.latencyMs, "ok"))
                return Result.success(AiResult(parsed, raw.source, raw.latencyMs))
            }
            debugLog.add(AiDebugEntry(FEATURE, raw.source, raw.latencyMs, "invalid JSON"))
            lastError = AiError.InvalidResponse(raw.value)
        }
        return Result.failure(lastError ?: AiError.Failure("Unknown error"))
    }

    internal fun parse(raw: String): Diagnosis? = runCatching {
        val dto = json.decodeFromString<DiagnosisJson>(raw.stripCodeFence())
        if (dto.item.isBlank()) return null
        Diagnosis(
            item = dto.item.trim(),
            category = wireOf(dto.category, ItemCategory.OTHER),
            condition = wireOf(dto.condition, ItemCondition.UNKNOWN),
            severity = wireOf(dto.severity, Severity.MEDIUM),
            action = wireOf(dto.action, CareAction.MONITOR),
            urgencyDays = dto.urgencyDays.coerceIn(0, 365),
            diy = dto.diy,
            steps = dto.steps.map { it.trim() }.filter { it.isNotEmpty() }.take(Prompts.MAX_STEPS),
            safetyNote = dto.safetyNote.trim(),
            summary = dto.summary.trim(),
        )
    }.getOrNull()

    @Serializable
    private data class DiagnosisJson(
        val item: String = "",
        val category: String? = null,
        val condition: String? = null,
        val severity: String? = null,
        val action: String? = null,
        @SerialName("urgency_days") val urgencyDays: Int = 30,
        val diy: Boolean = false,
        val steps: List<String> = emptyList(),
        @SerialName("safety_note") val safetyNote: String = "",
        val summary: String = "",
    )

    private fun String.stripCodeFence(): String =
        trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()

    companion object {
        const val FEATURE = "scan"
        private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }
    }
}
