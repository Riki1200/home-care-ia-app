package com.homecare.app.androidapp.ai

import com.google.firebase.ai.annotations.Generable
import com.google.firebase.ai.annotations.Guide
import kotlinx.serialization.Serializable

// Structured-output schemas for hybrid inference. On Android, on-device structured output
// requires @Generable + KSP (manual JsonSchema is cloud-only). Enums are String fields with
// `enumValues` (direct enum annotations are not supported on-device). Keep flat and small,
// in sync with the shared prompts (features/scan/domain/.../prompts/Prompts.kt).

@Serializable
@Generable(description = "Appliance label reading")
data class LabelSchema(
    @Guide(description = "Short name of the appliance") val name: String,
    @Guide(description = "Brand if visible, empty otherwise") val brand: String,
    @Guide(description = "Model number if visible, empty otherwise") val model: String,
    @Guide(
        description = "Category",
        enumValues = ["appliance", "plumbing", "electrical", "hvac", "structure", "roof", "furniture", "vehicle", "garden", "other"],
    ) val category: String,
    @Guide(description = "Manufacture year if visible, 0 otherwise", minimum = 0.0, maximum = 2100.0) val manufactureYear: Int,
    @Guide(description = "Voltage/power/capacity if visible, empty otherwise") val powerInfo: String,
) {
    companion object
}

@Serializable
@Generable(description = "One recurring maintenance task")
data class PlanTaskSchema(
    @Guide(description = "Short task title") val title: String,
    @Guide(description = "Repeat interval in days", minimum = 1.0, maximum = 3650.0) val intervalDays: Int,
    @Guide(description = "True if a non-expert can do it safely") val diy: Boolean,
    @Guide(description = "One-line reason") val why: String,
) {
    companion object
}

@Serializable
@Generable(description = "Maintenance plan")
data class PlanSchema(
    @Guide(description = "Tasks", minItems = 1, maxItems = 6) val tasks: List<PlanTaskSchema>,
) {
    companion object
}

@Serializable
@Generable(description = "Privacy classification of a text")
data class PrivacySchema(
    @Guide(description = "True if the text contains sensitive household information") val sensitive: Boolean,
    @Guide(description = "Reasons", maxItems = 7) val reasons: List<String>,
    @Guide(description = "Same text with sensitive parts replaced by [REDACTED]") val sanitizedText: String,
) {
    companion object
}

@Serializable
@Generable(description = "Upgrade idea")
data class UpgradeSchema(
    @Guide(description = "Upgrade") val title: String,
    @Guide(description = "Benefit") val benefit: String,
) {
    companion object
}

@Serializable
@Generable(description = "Repair vs replace advice")
data class RepairSchema(
    @Guide(description = "Recommendation", enumValues = ["repair", "replace", "monitor"]) val recommendation: String,
    @Guide(description = "Estimated repair cost range") val repairCostRange: String,
    @Guide(description = "Estimated replacement cost range") val replaceCostRange: String,
    @Guide(description = "Reasoning, max 40 words") val reasoning: String,
    @Guide(description = "Upgrades", maxItems = 3) val upgrades: List<UpgradeSchema>,
    @Guide(description = "Safety concerns") val safety: String,
) {
    companion object
}

@Serializable
@Generable(description = "Checklist entry")
data class ChecklistItemSchema(
    @Guide(description = "Action") val title: String,
    @Guide(description = "Priority", enumValues = ["high", "medium", "low"]) val priority: String,
    @Guide(description = "Related home item name, empty if none") val itemRef: String,
) {
    companion object
}

@Serializable
@Generable(description = "Season preparation checklist")
data class SeasonSchema(
    @Guide(description = "Checklist", minItems = 1, maxItems = 12) val checklist: List<ChecklistItemSchema>,
) {
    companion object
}
