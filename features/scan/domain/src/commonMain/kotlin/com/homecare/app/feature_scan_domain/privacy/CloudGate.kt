package com.homecare.app.feature_scan_domain.privacy

import com.homecare.app.feature_scan_domain.ai.AiConfig
import com.homecare.app.feature_scan_domain.ai.AiEngine
import com.homecare.app.feature_scan_domain.ai.OnDeviceStatus
import com.homecare.app.feature_scan_domain.model.PrivacyVerdict
import com.homecare.app.feature_scan_domain.settings.InferencePreference
import com.homecare.app.feature_scan_domain.settings.SettingsStore

sealed interface GateDecision {
    /** On-device model is available: run on-device, nothing leaves the device. */
    data object RunOnDevice : GateDecision

    /** Cloud use is allowed for this exact text (Privacy Router said safe + user preference). */
    data class SendToCloud(val text: String) : GateDecision

    /** Ask the user; show reasons and offer the sanitized text when sensitive. */
    data class NeedsConsent(val verdict: PrivacyVerdict) : GateDecision

    /** User chose "On-device only" and the on-device model can't run. */
    data object Blocked : GateDecision
}

/**
 * Decides whether a TEXT request may use the cloud. Photos are never routed here: they follow
 * the "photos to cloud" setting. The Privacy Router always runs on-device before cloud use.
 */
class CloudGate(
    private val engine: AiEngine,
    private val router: PrivacyRouter,
    private val settings: SettingsStore,
    private val config: AiConfig,
) {
    /**
     * @param preferCloud true for PREFER_IN_CLOUD features (Repair or Replace, Season Mode):
     * the cloud is wanted even when on-device works.
     */
    suspend fun decide(text: String, preferCloud: Boolean = false): GateDecision {
        val onDevice = engine.onDeviceStatus() == OnDeviceStatus.AVAILABLE
        val pref = settings.current.inference
        // The Remote Config kill switch behaves like the user's "On-device only" setting.
        if (pref == InferencePreference.ON_DEVICE_ONLY || !config.cloudEnabled) {
            return if (onDevice) GateDecision.RunOnDevice else GateDecision.Blocked
        }
        if (onDevice && !preferCloud) return GateDecision.RunOnDevice
        val verdict = router.check(text)
        return if (pref == InferencePreference.CLOUD_ALLOWED && verdict is PrivacyVerdict.Safe) {
            GateDecision.SendToCloud(verdict.text)
        } else {
            GateDecision.NeedsConsent(verdict)
        }
    }
}
