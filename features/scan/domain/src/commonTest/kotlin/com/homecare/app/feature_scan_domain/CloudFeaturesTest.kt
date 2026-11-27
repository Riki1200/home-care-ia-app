package com.homecare.app.feature_scan_domain

import com.homecare.app.feature_scan_domain.ai.AiMode
import com.homecare.app.feature_scan_domain.ai.RemoteAiConfig
import com.homecare.app.feature_scan_domain.ai.StaticAiConfig
import com.homecare.app.feature_scan_domain.debug.AiDebugLog
import com.homecare.app.feature_scan_domain.logics.RepairOrReplaceLogic
import com.homecare.app.feature_scan_domain.logics.SeasonChecklistLogic
import com.homecare.app.feature_scan_domain.logics.StructuredAi
import com.homecare.app.feature_scan_domain.model.HomeItem
import com.homecare.app.feature_scan_domain.model.ItemCategory
import com.homecare.app.feature_scan_domain.model.ItemCondition
import com.homecare.app.feature_scan_domain.model.Priority
import com.homecare.app.feature_scan_domain.model.RepairRecommendation
import com.homecare.app.feature_scan_domain.model.Season
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CloudFeaturesTest {
    private val repairJson = """{"recommendation":"replace","repair_cost_range":"USD 80-150",
        "replace_cost_range":"USD 400-700","reasoning":"Old unit, repeated failures.",
        "upgrades":[{"title":"Inverter AC","benefit":"Uses about 30% less power"},{"title":"","benefit":"x"},
        {"title":"Smart thermostat","benefit":"b"},{"title":"Solar","benefit":"c"},{"title":"LED","benefit":"d"}],
        "safety":"Turn off the breaker first."}"""

    private val seasonJson = """{"checklist":[
        {"title":"Store 3 days of water","priority":"medium","item_ref":null},
        {"title":"Test the generator","priority":"high","item_ref":"Generator"},
        {"title":"store 3 days of water","priority":"low"},
        {"title":"Clear gutters","priority":"urgent"}]}"""

    private fun ai(vararg responses: String, config: StaticAiConfig = StaticAiConfig()) =
        FakeAiEngine(responses.toMutableList()).let { it to StructuredAi(it, AiDebugLog(), config) }

    @Test
    fun repairAdviceIsParsedAndCapped() = runTest {
        val (engine, ai) = ai(repairJson)
        val advice = RepairOrReplaceLogic(ai)("AC unit; condition failing", "USD", "en", cloudConsent = true).getOrThrow().value
        assertEquals(RepairRecommendation.REPLACE, advice.recommendation)
        assertEquals("USD 80-150", advice.repairCostRange)
        assertEquals(3, advice.upgrades.size) // blank title dropped, capped at maxUpgrades
        assertEquals("Inverter AC", advice.upgrades.first().title)
        val request = engine.requests.single()
        assertEquals(AiMode.PREFER_IN_CLOUD, request.mode)
        assertNull(request.image) // text only
        assertTrue("USD" in request.system)
    }

    @Test
    fun repairWithoutConsentStaysOnDevice() = runTest {
        val (engine, ai) = ai(repairJson)
        RepairOrReplaceLogic(ai)("x", "USD", "en", cloudConsent = false)
        assertEquals(AiMode.ONLY_ON_DEVICE, engine.requests.single().mode)
    }

    @Test
    fun seasonChecklistIsDedupedAndSortedByPriority() = runTest {
        val (engine, ai) = ai(seasonJson)
        val items = SeasonChecklistLogic(ai)(Season.HURRICANE, "Generator (appliance)", "en", cloudConsent = true)
            .getOrThrow().value
        assertEquals(listOf("Test the generator", "Store 3 days of water", "Clear gutters"), items.map { it.title })
        assertEquals(Priority.HIGH, items.first().priority)
        assertEquals("Generator", items.first().itemRef)
        assertEquals(Priority.MEDIUM, items.last().priority) // unknown priority falls back to medium
        assertTrue("hurricane season" in engine.requests.single().system)
    }

    @Test
    fun inventorySummaryUsesNamesAndCategoriesOnly() {
        val item = HomeItem("1", "Water heater", "Acme", "WH-123", ItemCategory.PLUMBING, 2018, "240 V", ItemCondition.WORN)
        val summary = SeasonChecklistLogic.inventorySummary(listOf(item), 2026)
        assertEquals("Water heater (plumbing, 8 years old)", summary)
        assertEquals("no items recorded yet", SeasonChecklistLogic.inventorySummary(emptyList(), 2026))
    }

    @Test
    fun remoteConfigKillSwitchForcesOnDevice() = runTest {
        val (engine, ai) = ai(repairJson, config = StaticAiConfig(cloudModelName = "gemini-test", cloudEnabled = false))
        RepairOrReplaceLogic(ai)("x", "USD", "en", cloudConsent = true)
        assertEquals(AiMode.ONLY_ON_DEVICE, engine.requests.single().mode)
        assertEquals("gemini-test", engine.requests.single().cloudModel)
    }

    @Test
    fun remoteConfigDefaultsWhenBlank() {
        val blank = RemoteAiConfig { "" }
        assertEquals("gemini-3.5-flash-lite", blank.cloudModelName)
        assertTrue(blank.cloudEnabled)
        val set = RemoteAiConfig { key -> if (key == "cloud_enabled") "false" else "gemini-x" }
        assertFalse(set.cloudEnabled)
        assertEquals("gemini-x", set.cloudModelName)
    }
}
