package com.homecare.app.feature_scan_presentation.home

import androidx.lifecycle.viewModelScope
import com.homecare.app.feature_scan_domain.ai.AiError
import com.homecare.app.feature_scan_domain.logics.GeneratePlanLogic
import com.homecare.app.feature_scan_domain.logics.HomeLogics
import com.homecare.app.feature_scan_domain.logics.ReadLabelLogic
import com.homecare.app.feature_scan_domain.model.AiSource
import com.homecare.app.feature_scan_domain.model.HomeItem
import com.homecare.app.feature_scan_domain.model.LabelReading
import com.homecare.app.feature_scan_domain.model.PlannedTask
import com.homecare.app.feature_scan_domain.model.PrivacyVerdict
import com.homecare.app.feature_scan_domain.privacy.CloudGate
import com.homecare.app.feature_scan_domain.privacy.GateDecision
import com.homecare.app.feature_scan_domain.scheduling.TaskScheduler
import com.homecare.app.feature_scan_domain.session.SessionStore
import com.homecare.app.feature_scan_domain.settings.SettingsStore
import com.homecare.app.feature_scan_presentation.components.KEPT_ON_DEVICE_MESSAGE
import com.homecare.app.feature_scan_presentation.session.retryAfterBackground
import com.homecare.app.ui_utils.viewmodels.MviViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data class PlanPreview(
    val itemId: String,
    val tasks: List<PlannedTask>,
    val source: AiSource,
    /** Indices of the tasks the user wants to schedule; all start selected. */
    val selected: Set<Int> = tasks.indices.toSet(),
)

@Serializable
data class LabelPreview(val reading: LabelReading, val source: AiSource)

/** Which operation is waiting for the user's consent to use the cloud. */
@Serializable
sealed interface ConsentFor {
    @Serializable
    data object Label : ConsentFor

    @Serializable
    data class Plan(val itemId: String) : ConsentFor
}

/** A label reading that was started and has not finished. */
@Serializable
data class PendingLabel(val text: String, val cloudConsent: Boolean, val routed: Boolean)

/** A maintenance plan that was started and has not finished. */
@Serializable
data class PendingPlan(val itemId: String, val cloudConsent: Boolean, val routed: Boolean)

data class MyHomeState(
    val items: List<HomeItem> = emptyList(),
    val loaded: Boolean = false,
    val showAddSheet: Boolean = false,
    val labelPhoto: ByteArray? = null,
    val labelText: String = "",
    val labelPreview: LabelPreview? = null,
    val planPreview: PlanPreview? = null,
    val consent: PrivacyVerdict? = null,
    val consentFor: ConsentFor? = null,
    val pendingLabel: PendingLabel? = null,
    val pendingPlan: PendingPlan? = null,
    val message: String? = null,
) {
    val busy: Boolean get() = pendingLabel != null || consentFor == ConsentFor.Label
    val busyItemId: String? get() = pendingPlan?.itemId ?: (consentFor as? ConsentFor.Plan)?.itemId
}

sealed class MyHomeAction {
    data object LoadDemoHome : MyHomeAction()
    data object OpenAdd : MyHomeAction()
    data object CloseAdd : MyHomeAction()
    data class LabelPhotoPicked(val bytes: ByteArray?) : MyHomeAction()
    data class LabelTextChanged(val text: String) : MyHomeAction()
    data object ReadLabel : MyHomeAction()
    data class EditLabel(val reading: LabelReading) : MyHomeAction()
    data class SaveLabel(val reading: LabelReading) : MyHomeAction()
    data class GeneratePlan(val item: HomeItem) : MyHomeAction()
    data class TogglePlanTask(val index: Int) : MyHomeAction()
    data object AcceptPlan : MyHomeAction()
    data object DiscardPlan : MyHomeAction()
    data class DeleteItem(val id: String) : MyHomeAction()
    data class ConsentSend(val text: String) : MyHomeAction()
    data object ConsentKeepOnDevice : MyHomeAction()
    data object DismissMessage : MyHomeAction()
}

sealed class MyHomeEvent

/** Saved to disk; the label photo is saved as a file. */
@Serializable
private data class HomeSnapshot(
    val showAddSheet: Boolean = false,
    val labelText: String = "",
    val labelPreview: LabelPreview? = null,
    val planPreview: PlanPreview? = null,
    val consent: PrivacyVerdict? = null,
    val consentFor: ConsentFor? = null,
    val pendingLabel: PendingLabel? = null,
    val pendingPlan: PendingPlan? = null,
)

/** Thin ViewModel: the work lives in [HomeSession] so it keeps running when the screen is left. */
class MyHomeViewModel(private val session: HomeSession) : MviViewModel<MyHomeState, MyHomeAction, MyHomeEvent>() {
    // The base class reads this before [session] is set; the session's state replaces it at once.
    override val initialState get() = MyHomeState()

    init {
        _state.value = session.state.value
        viewModelScope.launch { session.state.collect { s -> _state.value = s } }
    }

    override fun onAction(action: MyHomeAction) = session.onAction(action)
}

/**
 * App-scoped owner of the My Home flows (add from label, maintenance plans). Drafts, pending AI
 * requests and unsaved results are persisted and resumed, like [com.homecare.app.feature_scan_presentation.scan.ScanSession].
 */
class HomeSession(
    private val homeLogics: HomeLogics,
    private val readLabel: ReadLabelLogic,
    private val generatePlan: GeneratePlanLogic,
    private val gate: CloudGate,
    private val settings: SettingsStore,
    private val sessionStore: SessionStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _state = MutableStateFlow(MyHomeState())
    val state: StateFlow<MyHomeState> = _state.asStateFlow()

    init {
        scope.launch {
            homeLogics.items.collect { items -> _state.update { it.copy(items = items, loaded = true) } }
        }
        scope.launch {
            persist(restoredPhoto = restore())
        }
    }

    fun onAction(action: MyHomeAction) {
        when (action) {
            MyHomeAction.LoadDemoHome -> scope.launch {
                homeLogics.loadDemoHome()
                _state.update { it.copy(message = "Demo home loaded with maintenance tasks.") }
            }
            MyHomeAction.OpenAdd -> _state.update { it.copy(showAddSheet = true, message = null) }
            MyHomeAction.CloseAdd -> _state.update {
                // Closing cancels the draft; a reading still running finishes but is discarded.
                it.copy(showAddSheet = false, labelPhoto = null, labelText = "", labelPreview = null, pendingLabel = null,
                    consent = if (it.consentFor == ConsentFor.Label) null else it.consent,
                    consentFor = if (it.consentFor == ConsentFor.Label) null else it.consentFor)
            }
            is MyHomeAction.LabelPhotoPicked -> if (action.bytes != null) _state.update { it.copy(labelPhoto = action.bytes) }
            is MyHomeAction.LabelTextChanged -> _state.update { it.copy(labelText = action.text) }
            MyHomeAction.ReadLabel -> readLabel()
            is MyHomeAction.EditLabel -> _state.update { s ->
                s.copy(labelPreview = s.labelPreview?.copy(reading = action.reading))
            }
            is MyHomeAction.SaveLabel -> scope.launch {
                homeLogics.saveFromLabel(action.reading)
                _state.update {
                    it.copy(showAddSheet = false, labelPhoto = null, labelText = "", labelPreview = null, message = "Item saved.")
                }
            }
            is MyHomeAction.GeneratePlan -> startPlan(action.item.id)
            is MyHomeAction.TogglePlanTask -> _state.update { s ->
                val preview = s.planPreview ?: return@update s
                val selected = if (action.index in preview.selected) preview.selected - action.index else preview.selected + action.index
                s.copy(planPreview = preview.copy(selected = selected))
            }
            MyHomeAction.AcceptPlan -> {
                val preview = _state.value.planPreview ?: return
                val tasks = preview.selected.sorted().mapNotNull { preview.tasks.getOrNull(it) }
                scope.launch {
                    homeLogics.addPlannedTasks(preview.itemId, tasks)
                    _state.update { it.copy(planPreview = null, message = "${tasks.size} tasks added. Find them in Tasks.") }
                }
            }
            MyHomeAction.DiscardPlan -> _state.update { it.copy(planPreview = null) }
            is MyHomeAction.DeleteItem -> scope.launch { homeLogics.deleteItem(action.id) }
            is MyHomeAction.ConsentSend -> {
                val target = _state.value.consentFor
                _state.update { it.copy(consent = null, consentFor = null) }
                when (target) {
                    ConsentFor.Label -> runReadLabel(action.text, cloudConsent = true)
                    is ConsentFor.Plan -> runPlan(target.itemId, cloudConsent = true)
                    null -> Unit
                }
            }
            MyHomeAction.ConsentKeepOnDevice ->
                _state.update { it.copy(consent = null, consentFor = null, message = KEPT_ON_DEVICE_MESSAGE) }
            MyHomeAction.DismissMessage -> _state.update { it.copy(message = null) }
        }
    }

    // ---- Label -------------------------------------------------------------------------------

    private fun readLabel() {
        val s = _state.value
        if (s.busy || (s.labelPhoto == null && s.labelText.isBlank())) return
        _state.update { it.copy(message = null) }
        if (s.labelPhoto != null) {
            runReadLabel(s.labelText, cloudConsent = false)
        } else {
            routeLabel(s.labelText)
        }
    }

    private fun routeLabel(text: String) {
        _state.update { it.copy(pendingLabel = PendingLabel(text, cloudConsent = false, routed = false)) }
        scope.launch {
            when (val decision = gate.decide(text)) {
                GateDecision.RunOnDevice -> runReadLabel(text, cloudConsent = false)
                is GateDecision.SendToCloud -> runReadLabel(decision.text, cloudConsent = true)
                is GateDecision.NeedsConsent -> _state.update {
                    it.copy(pendingLabel = null, consent = decision.verdict, consentFor = ConsentFor.Label)
                }
                GateDecision.Blocked -> _state.update { it.copy(pendingLabel = null, message = BLOCKED) }
            }
        }
    }

    private fun runReadLabel(text: String, cloudConsent: Boolean) {
        val job = PendingLabel(text, cloudConsent, routed = true)
        _state.update { it.copy(pendingLabel = job) }
        scope.launch {
            val photo = _state.value.labelPhoto
            val result = retryAfterBackground { readLabel(photo, text, settings.current.allowPhotosToCloud, cloudConsent) }
            // The user closed the sheet meanwhile: drop the answer.
            if (_state.value.pendingLabel != job) return@launch
            result
                .onSuccess { r -> _state.update { it.copy(pendingLabel = null, labelPreview = LabelPreview(r.value, r.source)) } }
                .onFailure { e -> _state.update { it.copy(pendingLabel = null, message = e.userMessage(photo != null)) } }
        }
    }

    // ---- Plan --------------------------------------------------------------------------------

    private fun startPlan(itemId: String) {
        if (_state.value.busyItemId != null) return
        val item = _state.value.items.firstOrNull { it.id == itemId } ?: return
        _state.update { it.copy(message = null, pendingPlan = PendingPlan(itemId, cloudConsent = false, routed = false)) }
        scope.launch {
            // Only the item description (no photo) would be sent to the cloud.
            when (val decision = gate.decide(item.description())) {
                GateDecision.RunOnDevice -> runPlan(itemId, cloudConsent = false)
                is GateDecision.SendToCloud -> runPlan(itemId, cloudConsent = true)
                is GateDecision.NeedsConsent -> _state.update {
                    it.copy(pendingPlan = null, consent = decision.verdict, consentFor = ConsentFor.Plan(itemId))
                }
                GateDecision.Blocked -> _state.update { it.copy(pendingPlan = null, message = BLOCKED) }
            }
        }
    }

    private fun runPlan(itemId: String, cloudConsent: Boolean) {
        _state.update { it.copy(pendingPlan = PendingPlan(itemId, cloudConsent, routed = true)) }
        scope.launch {
            // After a restart the items may still be loading.
            val item = homeLogics.items.first().firstOrNull { it.id == itemId }
            if (item == null) {
                _state.update { it.copy(pendingPlan = null) }
                return@launch
            }
            retryAfterBackground { generatePlan(item, TaskScheduler.today().year, settings.current.languageCode, cloudConsent) }
                .onSuccess { r ->
                    _state.update { it.copy(pendingPlan = null, planPreview = PlanPreview(item.id, r.value, r.source)) }
                }
                .onFailure { e -> _state.update { it.copy(pendingPlan = null, message = e.userMessage(false)) } }
        }
    }

    private fun HomeItem.description() = listOfNotNull(name, category.wire, lastCondition.wire).joinToString(", ")

    // ---- Persistence -------------------------------------------------------------------------

    /** Returns the restored label photo (already on disk, so it is not written again). */
    private suspend fun restore(): ByteArray? {
        val snapshot = sessionStore.load(KEY, HomeSnapshot.serializer()) ?: return null
        val photo = sessionStore.loadBlob(PHOTO_KEY)
        _state.update {
            it.copy(
                showAddSheet = snapshot.showAddSheet,
                labelPhoto = photo,
                labelText = snapshot.labelText,
                labelPreview = snapshot.labelPreview,
                planPreview = snapshot.planPreview,
                consent = snapshot.consent,
                consentFor = snapshot.consentFor,
            )
        }
        snapshot.pendingLabel?.let { job ->
            if (job.routed) runReadLabel(job.text, job.cloudConsent) else routeLabel(job.text)
        }
        snapshot.pendingPlan?.let { job ->
            if (job.routed) {
                runPlan(job.itemId, job.cloudConsent)
            } else {
                val items = homeLogics.items.first()
                _state.update { it.copy(items = items, loaded = true) }
                startPlan(job.itemId)
            }
        }
        return photo
    }

    @OptIn(FlowPreview::class)
    private fun persist(restoredPhoto: ByteArray?) {
        scope.launch {
            // Typing is saved after a short pause; anything else is saved at once.
            var last: HomeSnapshot? = null
            _state.map { it.toSnapshot() }.distinctUntilChanged()
                .debounce { s ->
                    val typing = last?.let { s.copy(labelText = it.labelText, labelPreview = it.labelPreview) == it } == true
                    (if (typing) 250L else 0L).also { last = s }
                }
                .collect { sessionStore.save(KEY, HomeSnapshot.serializer(), it) }
        }
        scope.launch {
            _state.map { it.labelPhoto }.distinctUntilChanged().dropWhile { it === restoredPhoto }
                .collect { sessionStore.saveBlob(PHOTO_KEY, it) }
        }
    }

    private fun MyHomeState.toSnapshot() = HomeSnapshot(
        showAddSheet = showAddSheet,
        labelText = labelText,
        labelPreview = labelPreview,
        planPreview = planPreview,
        consent = consent,
        consentFor = consentFor,
        pendingLabel = pendingLabel,
        pendingPlan = pendingPlan,
    )

    private fun Throwable.userMessage(hadPhoto: Boolean): String = when (this) {
        is AiError.OnDeviceUnavailable -> if (hadPhoto) {
            "The on-device model isn't available and photos never go to the cloud. Type the label text instead, or allow photos to the cloud in Settings."
        } else {
            "On-device AI isn't available."
        }
        is AiError.Busy -> "The on-device AI is busy. Try again in a few seconds."
        is AiError.InvalidResponse -> "The AI couldn't produce a valid answer. Please try again."
        else -> "Something went wrong. Check your connection and try again."
    }

    private companion object {
        const val KEY = "home"
        const val PHOTO_KEY = "home.labelPhoto"
        const val BLOCKED = "On-device AI isn't available and Settings are set to \"On-device only\"."
    }
}
