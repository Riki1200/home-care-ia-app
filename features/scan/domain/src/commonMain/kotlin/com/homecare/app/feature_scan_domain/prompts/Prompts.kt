package com.homecare.app.feature_scan_domain.prompts

import com.homecare.app.feature_scan_domain.ai.AiTask

/**
 * In-app prompts. The text lives in `prompts/prompts.json` at the repo root (shared with the web
 * app) and is compiled into [PromptTemplates] by the `generatePrompts` Gradle task.
 *
 * Keep system instructions short: the on-device token budget is ~4,000 tokens on Android and
 * ~4,096 on iOS. JSON keys are snake_case; parsers also accept camelCase.
 */
object Prompts {
    private fun t(key: String): String =
        PromptTemplates.values[key] ?: error("Missing prompt '$key' in prompts/prompts.json")

    private fun fill(key: String, vararg args: Pair<String, Any>): String =
        args.fold(t(key)) { acc, (name, value) -> acc.replace("{$name}", value.toString()) }

    val TEMPERATURE_EXTRACTION: Float = t("temperatures.extraction").toFloat()
    val TEMPERATURE_SUGGESTIONS: Float = t("temperatures.suggestions").toFloat()
    val STRICT_JSON_SUFFIX: String = t("strictJsonSuffix")

    val MAX_STEPS: Int = t("limits.maxSteps").toInt()
    val MAX_PLAN_TASKS: Int = t("limits.maxPlanTasks").toInt()
    val MAX_CHECKLIST: Int = t("limits.maxChecklist").toInt()
    val MAX_UPGRADES: Int = t("limits.maxUpgrades").toInt()

    // 5.1 Scan diagnosis
    fun diagnosisSystem(language: String): String =
        fill("diagnosis.system", "maxSteps" to MAX_STEPS, "lang" to language)

    fun diagnosisUser(hasPhoto: Boolean, note: String): String =
        fill(if (hasPhoto) "diagnosis.userPhoto" else "diagnosis.userText", "note" to note.trim())

    // 5.2 Label -> inventory
    val LABEL_SYSTEM: String get() = t("label.system")

    fun labelUser(hasPhoto: Boolean, note: String): String =
        fill(if (hasPhoto) "label.userPhoto" else "label.userText", "note" to note.trim())

    // 5.3 Maintenance plan
    val PLAN_SYSTEM: String get() = fill("plan.system", "maxPlanTasks" to MAX_PLAN_TASKS)

    fun planUser(name: String, category: String, age: String, condition: String, language: String): String =
        fill("plan.user", "name" to name, "category" to category, "age" to age, "condition" to condition, "lang" to language)

    // 5.4 Privacy Router (ONLY_ON_DEVICE)
    val PRIVACY_SYSTEM: String get() = t("privacy.system")

    fun privacyUser(text: String): String = fill("privacy.user", "text" to text.trim())

    // 5.5 Repair or Replace (PREFER_IN_CLOUD, text only)
    fun repairSystem(currency: String): String =
        fill("repair.system", "currency" to currency, "maxUpgrades" to MAX_UPGRADES)

    fun repairUser(diagnosis: String, language: String): String =
        fill("repair.user", "diagnosis" to diagnosis, "lang" to language)

    // 5.6 Season Mode
    fun seasonSystem(season: String, inventorySummary: String): String =
        fill("season.system", "season" to season, "inventory" to inventorySummary, "maxChecklist" to MAX_CHECKLIST)

    fun seasonUser(language: String): String = fill("season.user", "lang" to language)

    /**
     * Compact JSON shape per task, appended to the prompt where the hybrid SDK has no structured
     * output yet (iOS). Android uses @Generable schemas; Web uses prompts/schemas.json.
     */
    fun jsonShape(task: AiTask): String = "JSON shape: " + t("shapes.${task.name}")

    fun withStrictJson(prompt: String, strict: Boolean) = if (strict) "$prompt\n$STRICT_JSON_SUFFIX" else prompt

    /** Human-readable language name (models follow names better than codes). */
    fun languageName(code: String): String = when (code.lowercase().take(2)) {
        "es" -> "Spanish"
        else -> "English"
    }
}
