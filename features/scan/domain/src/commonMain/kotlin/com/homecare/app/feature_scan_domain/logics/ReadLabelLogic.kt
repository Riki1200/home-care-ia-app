package com.homecare.app.feature_scan_domain.logics

import com.homecare.app.feature_scan_domain.ai.AiMode
import com.homecare.app.feature_scan_domain.ai.AiRequest
import com.homecare.app.feature_scan_domain.ai.AiTask
import com.homecare.app.feature_scan_domain.model.AiResult
import com.homecare.app.feature_scan_domain.model.ItemCategory
import com.homecare.app.feature_scan_domain.model.LabelReading
import com.homecare.app.feature_scan_domain.model.wireOf
import com.homecare.app.feature_scan_domain.prompts.Prompts
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

/** Label/nameplate -> inventory item (PREFER_ON_DEVICE; same photo rule as Scan). */
class ReadLabelLogic(private val ai: StructuredAi) {

    suspend operator fun invoke(
        image: ByteArray?,
        note: String,
        allowPhotoToCloud: Boolean,
        textCloudConsent: Boolean,
    ): Result<AiResult<LabelReading>> {
        val mode = when {
            image != null && !allowPhotoToCloud -> AiMode.ONLY_ON_DEVICE
            image == null && !textCloudConsent -> AiMode.ONLY_ON_DEVICE
            else -> AiMode.PREFER_ON_DEVICE
        }
        return ai.run(
            FEATURE,
            AiRequest(
                task = AiTask.LABEL,
                system = Prompts.LABEL_SYSTEM,
                prompt = Prompts.labelUser(image != null, note),
                image = image,
                mode = mode,
                temperature = Prompts.TEMPERATURE_EXTRACTION,
            ),
            ::parse,
        )
    }

    internal fun parse(raw: String): LabelReading? {
        val dto = StructuredAi.json.decodeFromString<LabelJson>(raw)
        val name = dto.name.cleanOrNull() ?: return null
        return LabelReading(
            name = name,
            brand = dto.brand.cleanOrNull(),
            model = dto.model.cleanOrNull(),
            category = wireOf(dto.category, ItemCategory.APPLIANCE),
            manufactureYear = dto.manufactureYear?.takeIf { it in 1950..2100 },
            powerInfo = dto.powerInfo.cleanOrNull(),
        )
    }

    @OptIn(ExperimentalSerializationApi::class)
    @Serializable
    private data class LabelJson(
        val name: String? = null,
        val brand: String? = null,
        val model: String? = null,
        val category: String? = null,
        @JsonNames("manufacture_year", "manufactureYear") val manufactureYear: Int? = null,
        @JsonNames("power_info", "powerInfo") val powerInfo: String? = null,
    )

    companion object {
        const val FEATURE = "label"
    }
}
