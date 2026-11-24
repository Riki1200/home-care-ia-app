package com.homecare.app.androidapp.ai

import com.google.firebase.ai.annotations.Generable
import com.google.firebase.ai.annotations.Guide
import kotlinx.serialization.Serializable

/**
 * Structured-output schema for hybrid inference. On Android, on-device structured output
 * requires @Generable + KSP (manual JsonSchema is cloud-only). Enums are expressed with
 * `enumValues` on String fields because direct enum annotations are not supported on-device.
 * Keep in sync with Prompts / the shared JSON schema.
 */
@Serializable
@Generable(description = "Home maintenance diagnosis of one object")
data class DiagnosisSchema(
    @Guide(description = "Name of the object, without brand")
    val item: String,
    @Guide(
        description = "Category",
        enumValues = ["appliance", "plumbing", "electrical", "hvac", "structure", "roof", "furniture", "vehicle", "garden", "other"],
    )
    val category: String,
    @Guide(description = "Condition", enumValues = ["good", "worn", "dirty", "damaged", "failing", "unknown"])
    val condition: String,
    @Guide(description = "Severity", enumValues = ["low", "medium", "high", "urgent"])
    val severity: String,
    @Guide(description = "The ONE recommended action", enumValues = ["monitor", "clean", "repair", "replace", "call_pro"])
    val action: String,
    @Guide(description = "Days until the action should be done", minimum = 0.0, maximum = 365.0)
    val urgencyDays: Int,
    @Guide(description = "True if a non-expert can do it safely")
    val diy: Boolean,
    @Guide(description = "Short DIY steps, max 12 words each", maxItems = 5)
    val steps: List<String>,
    @Guide(description = "Safety note, empty if none")
    val safetyNote: String,
    @Guide(description = "Summary, max 20 words")
    val summary: String,
) {
    companion object
}
