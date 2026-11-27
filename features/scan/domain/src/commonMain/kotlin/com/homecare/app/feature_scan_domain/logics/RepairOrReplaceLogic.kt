package com.homecare.app.feature_scan_domain.logics

import com.homecare.app.feature_scan_domain.ai.AiMode
import com.homecare.app.feature_scan_domain.ai.AiRequest
import com.homecare.app.feature_scan_domain.ai.AiTask
import com.homecare.app.feature_scan_domain.model.AiResult
import com.homecare.app.feature_scan_domain.model.RepairAdvice
import com.homecare.app.feature_scan_domain.model.RepairRecommendation
import com.homecare.app.feature_scan_domain.model.Upgrade
import com.homecare.app.feature_scan_domain.model.wireOf
import com.homecare.app.feature_scan_domain.prompts.Prompts
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

/**
 * 5.5 Repair or Replace? PREFER_IN_CLOUD with text only (the photo is never sent). Without cloud
 * consent it runs on-device only.
 */
class RepairOrReplaceLogic(private val ai: StructuredAi) {

    suspend operator fun invoke(
        diagnosisText: String,
        currency: String,
        languageCode: String,
        cloudConsent: Boolean,
    ): Result<AiResult<RepairAdvice>> = ai.run(
        FEATURE,
        AiRequest(
            task = AiTask.REPAIR_OR_REPLACE,
            system = Prompts.repairSystem(currency),
            prompt = Prompts.repairUser(diagnosisText.trim(), Prompts.languageName(languageCode)),
            mode = if (cloudConsent) AiMode.PREFER_IN_CLOUD else AiMode.ONLY_ON_DEVICE,
            temperature = Prompts.TEMPERATURE_SUGGESTIONS,
        ),
        ::parse,
    )

    internal fun parse(raw: String): RepairAdvice? {
        val dto = StructuredAi.json.decodeFromString<RepairJson>(raw)
        val reasoning = dto.reasoning.cleanOrNull() ?: return null
        return RepairAdvice(
            recommendation = wireOf(dto.recommendation, RepairRecommendation.MONITOR),
            repairCostRange = dto.repairCostRange.cleanOrNull() ?: "Not estimated",
            replaceCostRange = dto.replaceCostRange.cleanOrNull() ?: "Not estimated",
            reasoning = reasoning,
            upgrades = dto.upgrades
                .mapNotNull { u -> u.title.cleanOrNull()?.let { Upgrade(it, u.benefit.trim()) } }
                .take(Prompts.MAX_UPGRADES),
            safety = dto.safety.cleanOrNull().orEmpty(),
        )
    }

    @OptIn(ExperimentalSerializationApi::class)
    @Serializable
    private data class RepairJson(
        val recommendation: String? = null,
        @JsonNames("repair_cost_range", "repairCostRange") val repairCostRange: String? = null,
        @JsonNames("replace_cost_range", "replaceCostRange") val replaceCostRange: String? = null,
        val reasoning: String? = null,
        val upgrades: List<UpgradeJson> = emptyList(),
        val safety: String? = null,
    )

    @Serializable
    private data class UpgradeJson(val title: String? = null, val benefit: String = "")

    companion object {
        const val FEATURE = "repair"
    }
}
