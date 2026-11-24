package com.homecare.app.feature_scan_domain.privacy

import com.homecare.app.feature_scan_domain.ai.AiMode
import com.homecare.app.feature_scan_domain.ai.AiRequest
import com.homecare.app.feature_scan_domain.ai.AiTask
import com.homecare.app.feature_scan_domain.logics.StructuredAi
import com.homecare.app.feature_scan_domain.model.PrivacyVerdict
import com.homecare.app.feature_scan_domain.model.SensitiveReason
import com.homecare.app.feature_scan_domain.model.wireOf
import com.homecare.app.feature_scan_domain.prompts.Prompts
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

/**
 * Privacy Router: before any text goes to the cloud, the ON-DEVICE model classifies it
 * (ONLY_ON_DEVICE — the text being checked never leaves the device). If the classifier is
 * unavailable, the text is treated as sensitive ([PrivacyVerdict.Unverified]) unless the user
 * overrides. Callers must always ask for consent before sending.
 */
class PrivacyRouter(private val ai: StructuredAi) {

    suspend fun check(text: String): PrivacyVerdict {
        if (text.isBlank()) return PrivacyVerdict.Safe(text)
        val result = ai.run(
            FEATURE,
            AiRequest(
                task = AiTask.PRIVACY,
                system = Prompts.PRIVACY_SYSTEM,
                prompt = Prompts.privacyUser(text),
                mode = AiMode.ONLY_ON_DEVICE,
                temperature = Prompts.TEMPERATURE_EXTRACTION,
            ),
        ) { raw -> parse(text, raw) }
        // Any failure (model unavailable, busy, invalid output) => unverified => treated as sensitive.
        return result.map { it.value }.getOrElse { PrivacyVerdict.Unverified(text) }
    }

    internal fun parse(original: String, raw: String): PrivacyVerdict? {
        val dto = StructuredAi.json.decodeFromString<PrivacyJson>(raw)
        if (!dto.sensitive) return PrivacyVerdict.Safe(original)
        val sanitized = dto.sanitizedText.trim().ifEmpty { "[REDACTED]" }
        return PrivacyVerdict.Sensitive(
            text = original,
            reasons = dto.reasons.map { wireOf(it, SensitiveReason.OTHER) }.distinct(),
            sanitizedText = sanitized,
        )
    }

    @OptIn(ExperimentalSerializationApi::class)
    @Serializable
    private data class PrivacyJson(
        val sensitive: Boolean = true,
        val reasons: List<String> = emptyList(),
        @JsonNames("sanitized_text", "sanitizedText") val sanitizedText: String = "",
    )

    companion object {
        const val FEATURE = "privacy"
    }
}
