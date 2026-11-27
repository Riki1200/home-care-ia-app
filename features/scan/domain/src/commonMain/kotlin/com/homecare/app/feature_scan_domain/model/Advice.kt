package com.homecare.app.feature_scan_domain.model

import kotlinx.serialization.Serializable

// ---- Repair or Replace? (cloud preferred, text only) -------------------------------------------

@Serializable
enum class RepairRecommendation(override val wire: String) : WireEnum {
    REPAIR("repair"), REPLACE("replace"), MONITOR("monitor"),
}

@Serializable
data class Upgrade(val title: String, val benefit: String)

@Serializable
data class RepairAdvice(
    val recommendation: RepairRecommendation,
    /** Rough estimate, already in the user's currency (as written by the model). */
    val repairCostRange: String,
    val replaceCostRange: String,
    val reasoning: String,
    val upgrades: List<Upgrade>,
    val safety: String,
)

/**
 * What the advice is about. [text] is the only thing that may leave the device: a short text
 * description of the problem, never a photo.
 */
@Serializable
data class RepairSubject(val title: String, val text: String) {
    companion object {
        fun from(diagnosis: Diagnosis) = RepairSubject(
            title = diagnosis.item.replaceFirstChar { it.uppercase() },
            text = listOf(
                diagnosis.item,
                "category ${diagnosis.category.wire}",
                "condition ${diagnosis.condition.wire}",
                "severity ${diagnosis.severity.wire}",
                "suggested action ${diagnosis.action.wire}",
                diagnosis.summary.trim(),
            ).filter { it.isNotBlank() }.joinToString("; "),
        )

        fun from(item: HomeItem, currentYear: Int) = RepairSubject(
            title = item.name,
            text = listOfNotNull(
                item.name,
                "category ${item.category.wire}",
                item.ageYears(currentYear)?.let { "$it years old" },
                "last condition ${item.lastCondition.wire}",
                item.powerInfo?.let { "power $it" },
            ).joinToString("; "),
        )
    }
}

// ---- Season Mode (cloud preferred, falls back to on-device) -----------------------------------

@Serializable
enum class Season(override val wire: String, val title: String, val blurb: String) : WireEnum {
    HURRICANE("hurricane season", "Hurricane", "Secure the house, store water and protect power before a storm."),
    RAINY("rainy season", "Rainy season", "Keep water out: roof, gutters, drains and damp-prone areas."),
    POWER_OUTAGE("long power outages", "Power outage", "Backup power, food safety and appliances during blackouts."),
}

@Serializable
enum class Priority(override val wire: String) : WireEnum { HIGH("high"), MEDIUM("medium"), LOW("low") }

@Serializable
data class ChecklistItem(
    val title: String,
    val priority: Priority,
    /** Name of the inventory item this step is about, if any. */
    val itemRef: String? = null,
)
