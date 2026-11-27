package com.homecare.app.feature_scan_presentation.repair

import com.homecare.app.feature_scan_domain.ai.AiEngine
import com.homecare.app.feature_scan_domain.ai.AiError
import com.homecare.app.feature_scan_domain.ai.OnDeviceStatus
import com.homecare.app.feature_scan_domain.logics.RepairOrReplaceLogic
import com.homecare.app.feature_scan_domain.model.AiResult
import com.homecare.app.feature_scan_domain.model.PrivacyVerdict
import com.homecare.app.feature_scan_domain.model.RepairAdvice
import com.homecare.app.feature_scan_domain.model.RepairSubject
import com.homecare.app.feature_scan_domain.privacy.CloudGate
import com.homecare.app.feature_scan_domain.privacy.GateDecision
import com.homecare.app.feature_scan_domain.session.SessionStore
import com.homecare.app.feature_scan_domain.settings.SettingsStore
import com.homecare.app.feature_scan_presentation.scan.isCloudSetupProblem
import com.homecare.app.feature_scan_presentation.session.retryAfterBackground
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** An advice request that started and has not finished. */
@Serializable
data class PendingAdvice(val text: String, val cloud: Boolean, val routed: Boolean)

/** Repair or Replace? state. Everything is persisted, so it survives leaving the app. */
@Serializable
data class RepairState(
    /** What the last advice is about (kept after closing, so reopening shows it again). */
    val subject: RepairSubject? = null,
    /** The sheet is visible. */
    val open: Boolean = false,
    val pending: PendingAdvice? = null,
    val consent: PrivacyVerdict? = null,
    val advice: AiResult<RepairAdvice>? = null,
    val error: String? = null,
) {
    val working: Boolean get() = pending != null
}

/**
 * App-scoped owner of "Repair or Replace?". Cloud preferred (PREFER_IN_CLOUD) with text only:
 * the subject's short description goes through the Privacy Router and the user's consent; the
 * photo never leaves the device. If the user keeps it on device, it runs on-device when possible.
 */
class RepairSession(
    private val logic: RepairOrReplaceLogic,
    private val gate: CloudGate,
    private val engine: AiEngine,
    private val settings: SettingsStore,
    private val sessionStore: SessionStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _state = MutableStateFlow(RepairState())
    val state: StateFlow<RepairState> = _state.asStateFlow()

    init {
        scope.launch {
            sessionStore.load(KEY, RepairState.serializer())?.let { saved ->
                if (_state.value.subject == null) {
                    _state.value = saved
                    saved.pending?.let { job -> if (job.routed) run(job.text, job.cloud) else route(job.text) }
                }
            }
            _state.collect { sessionStore.save(KEY, RepairState.serializer(), it) }
        }
    }

    /** Opens the sheet for [subject]; reuses the last advice if it is about the same thing. */
    fun open(subject: RepairSubject) {
        val current = _state.value
        if (current.subject?.text == subject.text && (current.advice != null || current.working || current.consent != null)) {
            _state.update { it.copy(subject = subject, open = true) }
            return
        }
        _state.value = RepairState(subject = subject, open = true)
        route(subject.text)
    }

    /** Hides the sheet. A request still running finishes in the background and is kept. */
    fun close() {
        _state.update { it.copy(open = false) }
    }

    fun retry() {
        val subject = _state.value.subject ?: return
        _state.update { it.copy(advice = null, error = null) }
        route(subject.text)
    }

    fun consentSend(text: String) {
        _state.update { it.copy(consent = null) }
        run(text, cloud = true)
    }

    fun consentKeepOnDevice() {
        val text = _state.value.consent?.text ?: _state.value.subject?.text ?: return
        _state.update { it.copy(consent = null) }
        scope.launch {
            if (engine.onDeviceStatus() == OnDeviceStatus.AVAILABLE) {
                run(text, cloud = false)
            } else {
                _state.update { it.copy(error = KEPT_NO_ON_DEVICE) }
            }
        }
    }

    private fun route(text: String) {
        _state.update { it.copy(pending = PendingAdvice(text, cloud = false, routed = false), error = null) }
        scope.launch {
            when (val decision = gate.decide(text, preferCloud = true)) {
                GateDecision.RunOnDevice -> run(text, cloud = false)
                is GateDecision.SendToCloud -> run(decision.text, cloud = true)
                is GateDecision.NeedsConsent -> _state.update { it.copy(pending = null, consent = decision.verdict) }
                GateDecision.Blocked -> _state.update { it.copy(pending = null, error = BLOCKED) }
            }
        }
    }

    private fun run(text: String, cloud: Boolean) {
        val job = PendingAdvice(text, cloud, routed = true)
        _state.update { it.copy(pending = job, error = null) }
        scope.launch {
            val s = settings.current
            val result = retryAfterBackground { logic(text, s.currency, s.languageCode, cloud) }
            if (_state.value.pending != job) return@launch
            result
                .onSuccess { advice -> _state.update { it.copy(pending = null, advice = advice) } }
                .onFailure { e -> _state.update { it.copy(pending = null, error = e.adviceMessage()) } }
        }
    }

    private companion object {
        const val KEY = "repair"
        const val BLOCKED = "On-device AI isn't available and Settings are set to \"On-device only\"."
        const val KEPT_NO_ON_DEVICE =
            "Kept on device. On-device AI isn't available here, so this advice can't be generated without the cloud."
    }
}

/** Friendly message for the cloud-preferred features. */
internal fun Throwable.adviceMessage(): String = when {
    this is AiError.OnDeviceUnavailable -> "On-device AI isn't available on this device, and the cloud wasn't used."
    this is AiError.Busy -> "The on-device AI is busy. Try again in a few seconds."
    this is AiError.InvalidResponse -> "The AI couldn't produce a valid answer. Please try again."
    isCloudSetupProblem() -> "The cloud model isn't available right now (service setup, quota or billing)."
    else -> "Something went wrong. Check your connection and try again."
}
