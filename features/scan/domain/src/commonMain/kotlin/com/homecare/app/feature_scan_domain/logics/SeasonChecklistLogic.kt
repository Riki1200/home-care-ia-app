package com.homecare.app.feature_scan_domain.logics

import com.homecare.app.feature_scan_domain.ai.AiMode
import com.homecare.app.feature_scan_domain.ai.AiRequest
import com.homecare.app.feature_scan_domain.ai.AiTask
import com.homecare.app.feature_scan_domain.model.AiResult
import com.homecare.app.feature_scan_domain.model.ChecklistItem
import com.homecare.app.feature_scan_domain.model.HomeItem
import com.homecare.app.feature_scan_domain.model.Priority
import com.homecare.app.feature_scan_domain.model.Season
import com.homecare.app.feature_scan_domain.model.wireOf
import com.homecare.app.feature_scan_domain.prompts.Prompts
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

/**
 * 5.6 Season Mode: a preparation checklist personalized from the inventory. PREFER_IN_CLOUD,
 * falling back to on-device; without cloud consent it runs on-device only.
 */
class SeasonChecklistLogic(private val ai: StructuredAi) {

    suspend operator fun invoke(
        season: Season,
        inventorySummary: String,
        languageCode: String,
        cloudConsent: Boolean,
    ): Result<AiResult<List<ChecklistItem>>> = ai.run(
        FEATURE,
        AiRequest(
            task = AiTask.SEASON,
            system = Prompts.seasonSystem(season.wire, inventorySummary),
            prompt = Prompts.seasonUser(Prompts.languageName(languageCode)),
            mode = if (cloudConsent) AiMode.PREFER_IN_CLOUD else AiMode.ONLY_ON_DEVICE,
            temperature = Prompts.TEMPERATURE_SUGGESTIONS,
        ),
        ::parse,
    )

    internal fun parse(raw: String): List<ChecklistItem>? {
        val dto = StructuredAi.json.decodeFromString<ChecklistJson>(raw)
        return dto.checklist
            .mapNotNull { c ->
                val title = c.title.cleanOrNull() ?: return@mapNotNull null
                ChecklistItem(title, wireOf(c.priority, Priority.MEDIUM), c.itemRef.cleanOrNull())
            }
            .distinctBy { it.title.lowercase() }
            .sortedBy { it.priority.ordinal }
            .take(Prompts.MAX_CHECKLIST)
            .takeIf { it.isNotEmpty() }
    }

    @OptIn(ExperimentalSerializationApi::class)
    @Serializable
    private data class ChecklistJson(val checklist: List<EntryJson> = emptyList())

    @OptIn(ExperimentalSerializationApi::class)
    @Serializable
    private data class EntryJson(
        val title: String? = null,
        val priority: String? = null,
        @JsonNames("item_ref", "itemRef") val itemRef: String? = null,
    )

    companion object {
        const val FEATURE = "season"

        /** Short, non-identifying inventory description: names and categories only. */
        fun inventorySummary(items: List<HomeItem>, currentYear: Int): String =
            if (items.isEmpty()) {
                "no items recorded yet"
            } else {
                items.take(20).joinToString("; ") { item ->
                    listOfNotNull(item.category.wire, item.ageYears(currentYear)?.let { "$it years old" })
                        .joinToString(", ", prefix = "${item.name} (", postfix = ")")
                }
            }
    }
}
