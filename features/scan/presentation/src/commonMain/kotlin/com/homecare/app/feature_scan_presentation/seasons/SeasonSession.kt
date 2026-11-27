package com.homecare.app.feature_scan_presentation.seasons

import com.homecare.app.feature_scan_domain.ai.AiEngine
import com.homecare.app.feature_scan_domain.ai.OnDeviceStatus
import com.homecare.app.feature_scan_domain.logics.HomeLogics
import com.homecare.app.feature_scan_domain.logics.SeasonChecklistLogic
import com.homecare.app.feature_scan_domain.model.AiSource
import com.homecare.app.feature_scan_domain.model.ChecklistItem
import com.homecare.app.feature_scan_domain.model.PrivacyVerdict
import com.homecare.app.feature_scan_domain.model.Season
import com.homecare.app.feature_scan_domain.privacy.CloudGate
import com.homecare.app.feature_scan_domain.privacy.GateDecision
import com.homecare.app.feature_scan_domain.scheduling.TaskScheduler
import com.homecare.app.feature_scan_domain.session.SessionStore
import com.homecare.app.feature_scan_domain.settings.SettingsStore
import com.homecare.app.feature_scan_presentation.repair.adviceMessage
import com.homecare.app.feature_scan_presentation.session.retryAfterBackground
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** A generated checklist and what the user did with it. */
@Serializable
data class SavedChecklist(
    val items: List<ChecklistItem>,
    val source: AiSource,
    val latencyMs: Long,
    /** ISO date (yyyy-mm-dd). */
    val createdOn: String,
    val done: Set<Int> = emptySet(),
    /** Steps already added to Tasks. */
    val added: Set<Int> = emptySet(),
)

/** A checklist request that started and has not finished. */
@Serializable
data class PendingSeason(val season: Season, val text: String, val cloud: Boolean, val routed: Boolean)

@Serializable
data class SeasonState(
    val selected: Season = Season.HURRICANE,
    val checklists: Map<Season, SavedChecklist> = emptyMap(),
    val pending: PendingSeason? = null,
    val consent: PrivacyVerdict? = null,
    val consentSeason: Season? = null,
    val error: String? = null,
    val itemCount: Int = 0,
)

/**
 * App-scoped owner of Season Mode. The checklist is personalized from the inventory (item names
 * and categories only), cloud preferred with on-device fallback. Checklists, progress and any
 * request in flight are persisted, so nothing is lost when the user leaves.
 */
class SeasonSession(
    private val logic: SeasonChecklistLogic,
    private val homeLogics: HomeLogics,
    private val gate: CloudGate,
    private val engine: AiEngine,
    private val settings: SettingsStore,
    private val sessionStore: SessionStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _state = MutableStateFlow(SeasonState())
    val state: StateFlow<SeasonState> = _state.asStateFlow()

    init {
        scope.launch {
            homeLogics.items.collect { items -> _state.update { it.copy(itemCount = items.size) } }
        }
        scope.launch {
            sessionStore.load(KEY, SeasonState.serializer())?.let { saved ->
                _state.update { saved.copy(itemCount = it.itemCount) }
                saved.pending?.let { job ->
                    if (job.routed) {
                        run(job.season, job.text, job.cloud)
                    } else {
                        _state.update { it.copy(pending = null) }
                        generate(job.season)
                    }
                }
            }
            _state.collect { sessionStore.save(KEY, SeasonState.serializer(), it) }
        }
    }

    fun select(season: Season) = _state.update { it.copy(selected = season, error = null) }

    fun generate(season: Season = _state.value.selected) {
        if (_state.value.pending != null) return
        _state.update { it.copy(pending = PendingSeason(season, "", cloud = false, routed = false), error = null) }
        scope.launch {
            val text = SeasonChecklistLogic.inventorySummary(homeLogics.items.first(), TaskScheduler.today().year)
            _state.update { it.copy(pending = PendingSeason(season, text, cloud = false, routed = false)) }
            when (val decision = gate.decide(text, preferCloud = true)) {
                GateDecision.RunOnDevice -> run(season, text, cloud = false)
                is GateDecision.SendToCloud -> run(season, decision.text, cloud = true)
                is GateDecision.NeedsConsent -> _state.update {
                    it.copy(pending = null, consent = decision.verdict, consentSeason = season)
                }
                GateDecision.Blocked -> _state.update { it.copy(pending = null, error = BLOCKED) }
            }
        }
    }

    fun consentSend(text: String) {
        val season = _state.value.consentSeason ?: return
        _state.update { it.copy(consent = null, consentSeason = null) }
        run(season, text, cloud = true)
    }

    fun consentKeepOnDevice() {
        val s = _state.value
        val season = s.consentSeason ?: return
        val text = s.consent?.text.orEmpty()
        _state.update { it.copy(consent = null, consentSeason = null) }
        scope.launch {
            if (engine.onDeviceStatus() == OnDeviceStatus.AVAILABLE) {
                run(season, text, cloud = false)
            } else {
                _state.update { it.copy(error = KEPT_NO_ON_DEVICE) }
            }
        }
    }

    fun toggle(season: Season, index: Int) = updateChecklist(season) { c ->
        c.copy(done = if (index in c.done) c.done - index else c.done + index)
    }

    fun addToTasks(season: Season, index: Int) {
        val checklist = _state.value.checklists[season] ?: return
        if (index in checklist.added) return
        val step = checklist.items.getOrNull(index) ?: return
        updateChecklist(season) { it.copy(added = it.added + index) }
        scope.launch { homeLogics.addChecklistTask(step, season) }
    }

    fun dismissError() = _state.update { it.copy(error = null) }

    private fun updateChecklist(season: Season, change: (SavedChecklist) -> SavedChecklist) = _state.update { s ->
        val current = s.checklists[season] ?: return@update s
        s.copy(checklists = s.checklists + (season to change(current)))
    }

    private fun run(season: Season, text: String, cloud: Boolean) {
        val job = PendingSeason(season, text, cloud, routed = true)
        _state.update { it.copy(pending = job, error = null) }
        scope.launch {
            val language = settings.current.languageCode
            val result = retryAfterBackground { logic(season, text, language, cloud) }
            if (_state.value.pending != job) return@launch
            result
                .onSuccess { r ->
                    val saved = SavedChecklist(r.value, r.source, r.latencyMs, TaskScheduler.today().toString())
                    _state.update { it.copy(pending = null, checklists = it.checklists + (season to saved)) }
                }
                .onFailure { e -> _state.update { it.copy(pending = null, error = e.adviceMessage()) } }
        }
    }

    private companion object {
        const val KEY = "seasons"
        const val BLOCKED = "On-device AI isn't available and Settings are set to \"On-device only\"."
        const val KEPT_NO_ON_DEVICE =
            "Kept on device. On-device AI isn't available here, so the checklist can't be created without the cloud."
    }
}
