package com.homecare.app.feature_scan_domain.logics

import com.homecare.app.feature_scan_domain.ai.AiMode
import com.homecare.app.feature_scan_domain.ai.AiRequest
import com.homecare.app.feature_scan_domain.ai.AiTask
import com.homecare.app.feature_scan_domain.model.AiResult
import com.homecare.app.feature_scan_domain.model.CareAction
import com.homecare.app.feature_scan_domain.model.Diagnosis
import com.homecare.app.feature_scan_domain.model.ItemCategory
import com.homecare.app.feature_scan_domain.model.ItemCondition
import com.homecare.app.feature_scan_domain.model.Severity
import com.homecare.app.feature_scan_domain.model.wireOf
import com.homecare.app.feature_scan_domain.prompts.Prompts
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

/**
 * Scan diagnosis (PREFER_ON_DEVICE).
 * Privacy: a photo uses ONLY_ON_DEVICE unless [allowPhotoToCloud]; [textCloudConsent] must be
 * true for a text-only request to be allowed to fall back to the cloud (see PrivacyRouter).
 */
class DiagnoseLogic(private val ai: StructuredAi) {

    suspend operator fun invoke(
        image: ByteArray?,
        note: String,
        languageCode: String,
        allowPhotoToCloud: Boolean,
        textCloudConsent: Boolean,
    ): Result<AiResult<Diagnosis>> {
        val mode = when {
            image != null && !allowPhotoToCloud -> AiMode.ONLY_ON_DEVICE
            image == null && !textCloudConsent -> AiMode.ONLY_ON_DEVICE
            else -> AiMode.PREFER_ON_DEVICE
        }
        val request = AiRequest(
            task = AiTask.DIAGNOSIS,
            system = Prompts.diagnosisSystem(Prompts.languageName(languageCode)),
            prompt = Prompts.diagnosisUser(image != null, note),
            image = image,
            mode = mode,
            temperature = Prompts.TEMPERATURE_EXTRACTION,
        )
        return ai.run(FEATURE, request, ::parse)
    }

    internal fun parse(raw: String): Diagnosis? {
        val dto = StructuredAi.json.decodeFromString<DiagnosisJson>(raw)
        if (dto.item.isBlank()) return null
        return Diagnosis(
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
    }

    @OptIn(ExperimentalSerializationApi::class)
    @Serializable
    private data class DiagnosisJson(
        val item: String = "",
        val category: String? = null,
        val condition: String? = null,
        val severity: String? = null,
        val action: String? = null,
        @JsonNames("urgency_days", "urgencyDays") val urgencyDays: Int = 30,
        val diy: Boolean = false,
        val steps: List<String> = emptyList(),
        @JsonNames("safety_note", "safetyNote") val safetyNote: String = "",
        val summary: String = "",
    )

    companion object {
        const val FEATURE = "scan"
    }
}
