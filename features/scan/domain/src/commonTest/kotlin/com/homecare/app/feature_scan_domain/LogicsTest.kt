package com.homecare.app.feature_scan_domain

import com.homecare.app.feature_scan_domain.ai.AiMode
import com.homecare.app.feature_scan_domain.ai.StaticAiConfig
import com.homecare.app.feature_scan_domain.ai.OnDeviceStatus
import com.homecare.app.feature_scan_domain.debug.AiDebugLog
import com.homecare.app.feature_scan_domain.logics.DiagnoseLogic
import com.homecare.app.feature_scan_domain.logics.ReadLabelLogic
import com.homecare.app.feature_scan_domain.logics.StructuredAi
import com.homecare.app.feature_scan_domain.model.CareAction
import com.homecare.app.feature_scan_domain.model.PrivacyVerdict
import com.homecare.app.feature_scan_domain.model.SensitiveReason
import com.homecare.app.feature_scan_domain.model.Severity
import com.homecare.app.feature_scan_domain.privacy.PrivacyRouter
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LogicsTest {
    private val snake = """{"item":"AC filter","category":"hvac","condition":"dirty","severity":"medium",
        "action":"clean","urgency_days":7,"diy":true,"steps":["Turn off AC","Remove filter"],
        "safety_note":"","summary":"Dirty filter."}"""
    private val camel = """{"item":"AC filter","category":"HVAC","condition":"dirty","severity":"urgent",
        "action":"call_pro","urgencyDays":1,"diy":false,"steps":[],"safetyNote":"Water near wiring","summary":"x"}"""

    private fun ai(vararg responses: String, status: OnDeviceStatus = OnDeviceStatus.AVAILABLE) =
        FakeAiEngine(responses.toMutableList(), status).let { it to StructuredAi(it, AiDebugLog(), StaticAiConfig()) }

    @Test
    fun parsesSnakeAndCamelCaseDiagnosis() = runTest {
        val (_, ai) = ai(snake, camel)
        val logic = DiagnoseLogic(ai)
        val a = logic(null, "x", "en", allowPhotoToCloud = false, textCloudConsent = false).getOrThrow().value
        assertEquals(CareAction.CLEAN, a.action)
        assertEquals(7, a.urgencyDays)
        val b = logic(null, "x", "en", allowPhotoToCloud = false, textCloudConsent = false).getOrThrow().value
        assertEquals(CareAction.CALL_PRO, b.action)
        assertEquals(Severity.URGENT, b.severity)
        assertEquals("Water near wiring", b.safetyNote)
    }

    @Test
    fun retriesOnceWithStrictJson() = runTest {
        val (engine, ai) = ai("not json", snake)
        val result = DiagnoseLogic(ai)(null, "x", "en", false, false)
        assertTrue(result.isSuccess)
        assertEquals(2, engine.requests.size)
        assertTrue(engine.requests[1].prompt.endsWith("Return valid JSON only."))
    }

    @Test
    fun photoStaysOnDeviceUnlessAllowed() = runTest {
        val (engine, ai) = ai(snake, snake)
        val logic = DiagnoseLogic(ai)
        logic(byteArrayOf(1), "", "en", allowPhotoToCloud = false, textCloudConsent = true)
        logic(byteArrayOf(1), "", "en", allowPhotoToCloud = true, textCloudConsent = false)
        assertEquals(AiMode.ONLY_ON_DEVICE, engine.requests[0].mode)
        assertEquals(AiMode.PREFER_ON_DEVICE, engine.requests[1].mode)
    }

    @Test
    fun labelUsesNullForUnknowns() = runTest {
        val (_, ai) = ai("""{"name":"Refrigerator","brand":"","model":"null","category":"appliance","manufactureYear":0,"powerInfo":"115 V"}""")
        val r = ReadLabelLogic(ai)(null, "x", false, false).getOrThrow().value
        assertNull(r.brand)
        assertNull(r.model)
        assertNull(r.manufactureYear)
        assertEquals("115 V", r.powerInfo)
    }

    @Test
    fun privacyRouterRunsOnlyOnDeviceAndRedacts() = runTest {
        val (engine, ai) = ai("""{"sensitive":true,"reasons":["address"],"sanitized_text":"Heater at [REDACTED] leaks"}""")
        val verdict = PrivacyRouter(ai).check("Heater at 12 Oak Street leaks")
        assertEquals(AiMode.ONLY_ON_DEVICE, engine.requests.single().mode)
        assertIs<PrivacyVerdict.Sensitive>(verdict)
        assertEquals(listOf(SensitiveReason.ADDRESS), verdict.reasons)
        assertEquals("Heater at [REDACTED] leaks", verdict.sanitizedText)
    }

    @Test
    fun privacyRouterUnverifiedWhenClassifierFails() = runTest {
        val (_, ai) = ai("garbage", "garbage")
        assertIs<PrivacyVerdict.Unverified>(PrivacyRouter(ai).check("anything"))
    }
}
