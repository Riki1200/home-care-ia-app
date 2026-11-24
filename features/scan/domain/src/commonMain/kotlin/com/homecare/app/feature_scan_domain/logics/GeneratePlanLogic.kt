package com.homecare.app.feature_scan_domain.logics

import com.homecare.app.feature_scan_domain.ai.AiMode
import com.homecare.app.feature_scan_domain.ai.AiRequest
import com.homecare.app.feature_scan_domain.ai.AiTask
import com.homecare.app.feature_scan_domain.model.AiResult
import com.homecare.app.feature_scan_domain.model.HomeItem
import com.homecare.app.feature_scan_domain.model.PlannedTask
import com.homecare.app.feature_scan_domain.prompts.Prompts
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

/** Recurring maintenance plan for an item (PREFER_ON_DEVICE, text only). */
class GeneratePlanLogic(private val ai: StructuredAi) {

    suspend operator fun invoke(
        item: HomeItem,
        currentYear: Int,
        languageCode: String,
        textCloudConsent: Boolean,
    ): Result<AiResult<List<PlannedTask>>> {
        val age = item.ageYears(currentYear)?.let { "$it years" } ?: "unknown"
        return ai.run(
            FEATURE,
            AiRequest(
                task = AiTask.PLAN,
                system = Prompts.PLAN_SYSTEM,
                prompt = Prompts.planUser(
                    name = item.name,
                    category = item.category.wire,
                    age = age,
                    condition = item.lastCondition.wire,
                    language = Prompts.languageName(languageCode),
                ),
                mode = if (textCloudConsent) AiMode.PREFER_ON_DEVICE else AiMode.ONLY_ON_DEVICE,
                temperature = Prompts.TEMPERATURE_SUGGESTIONS,
            ),
            ::parse,
        )
    }

    internal fun parse(raw: String): List<PlannedTask>? {
        val dto = StructuredAi.json.decodeFromString<PlanJson>(raw)
        return dto.tasks
            .mapNotNull { t ->
                val title = t.title.cleanOrNull() ?: return@mapNotNull null
                PlannedTask(
                    title = title,
                    intervalDays = t.intervalDays.coerceIn(1, 3650),
                    diy = t.diy,
                    why = t.why.trim(),
                )
            }
            .take(Prompts.MAX_PLAN_TASKS)
            .takeIf { it.isNotEmpty() }
    }

    @OptIn(ExperimentalSerializationApi::class)
    @Serializable
    private data class PlanJson(val tasks: List<TaskJson> = emptyList())

    @OptIn(ExperimentalSerializationApi::class)
    @Serializable
    private data class TaskJson(
        val title: String? = null,
        @JsonNames("interval_days", "intervalDays") val intervalDays: Int = 30,
        val diy: Boolean = true,
        val why: String = "",
    )

    companion object {
        const val FEATURE = "plan"
    }
}
