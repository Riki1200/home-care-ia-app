package com.homecare.app.feature_scan_domain.prompts

/**
 * Single source of truth for in-app prompts. Keep system instructions short: the on-device
 * token budget is ~4,000 tokens on Android and ~4,096 on iOS.
 */
object Prompts {
    const val TEMPERATURE_EXTRACTION = 0.2f
    const val TEMPERATURE_SUGGESTIONS = 0.6f
    const val STRICT_JSON_SUFFIX = "Return valid JSON only."

    val categories = listOf(
        "appliance", "plumbing", "electrical", "hvac", "structure",
        "roof", "furniture", "vehicle", "garden", "other",
    )
    val conditions = listOf("good", "worn", "dirty", "damaged", "failing", "unknown")
    val severities = listOf("low", "medium", "high", "urgent")
    val actions = listOf("monitor", "clean", "repair", "replace", "call_pro")

    const val MAX_STEPS = 5

    fun diagnosisSystem(language: String): String =
        "You are Home Care, a careful home-maintenance assistant. Look at the photo (or description) " +
            "of something in a home. Identify the object, assess its condition, and decide ONE action: " +
            "monitor, clean, repair, replace, or call_pro. Be conservative: if there is any risk involving " +
            "electricity, gas, structural damage, mold over a large area, or water near electrical items, " +
            "choose call_pro and add a safety note. Never guess brands. Answer only with JSON matching the " +
            "schema. Keep steps short (max $MAX_STEPS, max 12 words each). Language: $language."

    fun diagnosisUser(hasPhoto: Boolean, note: String, strictJson: Boolean): String {
        val base = if (hasPhoto) {
            "Photo attached. Optional user note: \"${note.trim()}\""
        } else {
            "No photo. Description from the user: \"${note.trim()}\""
        }
        return if (strictJson) "$base\n$STRICT_JSON_SUFFIX" else base
    }

    /** Human-readable language name for the prompt (models follow names better than codes). */
    fun languageName(code: String): String = when (code.lowercase().take(2)) {
        "es" -> "Spanish"
        else -> "English"
    }
}
