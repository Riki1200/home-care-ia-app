package com.homecare.app.feature_scan_domain.prompts

/**
 * Single source of truth for in-app prompts (exported to prompts/prompts.json for the web app).
 * Keep system instructions short: the on-device token budget is ~4,000 tokens on Android and
 * ~4,096 on iOS. JSON keys are snake_case; parsers also accept camelCase.
 */
object Prompts {
    const val TEMPERATURE_EXTRACTION = 0.2f
    const val TEMPERATURE_SUGGESTIONS = 0.6f
    const val STRICT_JSON_SUFFIX = "Return valid JSON only."

    const val MAX_STEPS = 5
    const val MAX_PLAN_TASKS = 6
    const val MAX_CHECKLIST = 12
    const val MAX_UPGRADES = 3

    // 5.1 Scan diagnosis
    fun diagnosisSystem(language: String): String =
        "You are Home Care, a careful home-maintenance assistant. Look at the photo (or description) " +
            "of something in a home. Identify the object, assess its condition, and decide ONE action: " +
            "monitor, clean, repair, replace, or call_pro. Be conservative: if there is any risk involving " +
            "electricity, gas, structural damage, mold over a large area, or water near electrical items, " +
            "choose call_pro and add a safety note. Never guess brands. Answer only with JSON matching the " +
            "schema. Keep steps short (max $MAX_STEPS, max 12 words each). Language: $language."

    fun diagnosisUser(hasPhoto: Boolean, note: String): String =
        if (hasPhoto) "Photo attached. Optional user note: \"${note.trim()}\""
        else "No photo. Description from the user: \"${note.trim()}\""

    // 5.2 Label -> inventory
    const val LABEL_SYSTEM =
        "Extract appliance information from the label/nameplate photo or text. Only report what is " +
            "visible; use null (or an empty string / 0) when unsure. Answer only with JSON."

    fun labelUser(hasPhoto: Boolean, note: String): String =
        if (hasPhoto) "Label photo attached. Optional note: \"${note.trim()}\""
        else "Label text: \"${note.trim()}\""

    // 5.3 Maintenance plan
    const val PLAN_SYSTEM =
        "Create a practical recurring maintenance plan for this home item in a tropical, hurricane-prone " +
            "climate with frequent power outages. Max $MAX_PLAN_TASKS tasks. Each task: short title, " +
            "interval in days, whether DIY, and one-line why. Answer only with JSON."

    fun planUser(name: String, category: String, age: String, condition: String, language: String): String =
        "Item: $name, category: $category, age: $age, last condition: $condition. Language: $language."

    // 5.4 Privacy Router (ONLY_ON_DEVICE)
    const val PRIVACY_SYSTEM =
        "Classify whether this text is safe to send to a cloud service. It is SENSITIVE if it contains: " +
            "a home address or location, names of people, phone/ID/account numbers, descriptions of " +
            "valuables or where they are kept, alarm/lock/security details, health information, or anything " +
            "that identifies the household. Answer only with JSON."

    fun privacyUser(text: String): String = "Text: \"${text.trim()}\""

    // 5.5 Repair or Replace (PREFER_IN_CLOUD, text only)
    fun repairSystem(currency: String): String =
        "You are a home-maintenance advisor. Given a text diagnosis (no photo), compare repairing vs " +
            "replacing. Give cost ranges in $currency as rough estimates and clearly label them as estimates. " +
            "Suggest up to $MAX_UPGRADES upgrades that save energy, water or money, and note safety concerns. " +
            "Answer only with JSON."

    // 5.6 Season Mode
    fun seasonSystem(season: String, inventorySummary: String): String =
        "Create a preparation checklist for $season for a home that has these items: $inventorySummary. " +
            "Prioritize safety, water, power and food. Max $MAX_CHECKLIST items, each with a priority " +
            "(high/medium/low). Answer only with JSON."

    /**
     * Compact JSON shape per task, appended to the prompt on platforms where the hybrid SDK has no
     * structured output yet (iOS). Android uses @Generable schemas; Web uses responseSchema.
     */
    fun jsonShape(task: com.homecare.app.feature_scan_domain.ai.AiTask): String = "JSON shape: " + when (task) {
        com.homecare.app.feature_scan_domain.ai.AiTask.DIAGNOSIS ->
            "{\"item\":string,\"category\":\"${categories.joinToString("|")}\",\"condition\":\"good|worn|dirty|damaged|failing|unknown\"," +
                "\"severity\":\"low|medium|high|urgent\",\"action\":\"monitor|clean|repair|replace|call_pro\",\"urgency_days\":int," +
                "\"diy\":bool,\"steps\":[string],\"safety_note\":string,\"summary\":string}"
        com.homecare.app.feature_scan_domain.ai.AiTask.LABEL ->
            "{\"name\":string,\"brand\":string|null,\"model\":string|null,\"category\":\"${categories.joinToString("|")}\"," +
                "\"manufacture_year\":int|null,\"power_info\":string|null}"
        com.homecare.app.feature_scan_domain.ai.AiTask.PLAN ->
            "{\"tasks\":[{\"title\":string,\"interval_days\":int,\"diy\":bool,\"why\":string}]}"
        com.homecare.app.feature_scan_domain.ai.AiTask.PRIVACY ->
            "{\"sensitive\":bool,\"reasons\":[\"address|person|id_number|valuables|security|health|other\"],\"sanitized_text\":string}"
        com.homecare.app.feature_scan_domain.ai.AiTask.REPAIR_OR_REPLACE ->
            "{\"recommendation\":\"repair|replace|monitor\",\"repair_cost_range\":string,\"replace_cost_range\":string," +
                "\"reasoning\":string,\"upgrades\":[{\"title\":string,\"benefit\":string}],\"safety\":string}"
        com.homecare.app.feature_scan_domain.ai.AiTask.SEASON ->
            "{\"checklist\":[{\"title\":string,\"priority\":\"high|medium|low\",\"item_ref\":string|null}]}"
    }

    val categories = listOf(
        "appliance", "plumbing", "electrical", "hvac", "structure",
        "roof", "furniture", "vehicle", "garden", "other",
    )

    fun withStrictJson(prompt: String, strict: Boolean) = if (strict) "$prompt\n$STRICT_JSON_SUFFIX" else prompt

    /** Human-readable language name (models follow names better than codes). */
    fun languageName(code: String): String = when (code.lowercase().take(2)) {
        "es" -> "Spanish"
        else -> "English"
    }
}
