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
import com.homecare.app.feature_scan_domain.settings.SettingsStore
import com.homecare.app.feature_scan_presentation.components.KEPT_ON_DEVICE_MESSAGE
import com.homecare.app.ui_utils.viewmodels.MviViewModel
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlanPreview(val itemId: String, val tasks: List<PlannedTask>, val source: AiSource)
data class LabelPreview(val reading: LabelReading, val source: AiSource)

data class MyHomeState(
    val items: List<HomeItem> = emptyList(),
    val loaded: Boolean = false,
    val showAddSheet: Boolean = false,
    val labelPhoto: ByteArray? = null,
    val labelText: String = "",
    val busy: Boolean = false,
    val busyItemId: String? = null,
    val labelPreview: LabelPreview? = null,
    val planPreview: PlanPreview? = null,
    val consent: PrivacyVerdict? = null,
    val message: String? = null,
)

sealed class MyHomeAction {
    data object LoadDemoHome : MyHomeAction()
    data object OpenAdd : MyHomeAction()
    data object CloseAdd : MyHomeAction()
    data class LabelPhotoPicked(val bytes: ByteArray?) : MyHomeAction()
    data class LabelTextChanged(val text: String) : MyHomeAction()
    data object ReadLabel : MyHomeAction()
    data class SaveLabel(val reading: LabelReading) : MyHomeAction()
    data class GeneratePlan(val item: HomeItem) : MyHomeAction()
    data class AcceptPlan(val tasks: List<PlannedTask>) : MyHomeAction()
    data object DiscardPlan : MyHomeAction()
    data class DeleteItem(val id: String) : MyHomeAction()
    data class ConsentSend(val text: String) : MyHomeAction()
    data object ConsentKeepOnDevice : MyHomeAction()
    data object DismissMessage : MyHomeAction()
}

sealed class MyHomeEvent

class MyHomeViewModel(
    private val homeLogics: HomeLogics,
    private val readLabel: ReadLabelLogic,
    private val generatePlan: GeneratePlanLogic,
    private val gate: CloudGate,
    private val settings: SettingsStore,
) : MviViewModel<MyHomeState, MyHomeAction, MyHomeEvent>() {

    override val initialState get() = MyHomeState()

    /** What to run once the user consents to send text to the cloud. */
    private var onConsent: ((String) -> Unit)? = null

    override fun onStateStart() {
        viewModelScope.launch {
            homeLogics.items.collect { items -> _state.update { it.copy(items = items, loaded = true) } }
        }
    }

    override fun onAction(action: MyHomeAction) {
        when (action) {
            MyHomeAction.LoadDemoHome -> viewModelScope.launch {
                homeLogics.loadDemoHome()
                _state.update { it.copy(message = "Demo home loaded with maintenance tasks.") }
            }
            MyHomeAction.OpenAdd -> _state.update { it.copy(showAddSheet = true, labelPreview = null) }
            MyHomeAction.CloseAdd -> _state.update { it.copy(showAddSheet = false, labelPhoto = null, labelText = "", labelPreview = null) }
            is MyHomeAction.LabelPhotoPicked -> if (action.bytes != null) _state.update { it.copy(labelPhoto = action.bytes) }
            is MyHomeAction.LabelTextChanged -> _state.update { it.copy(labelText = action.text) }
            MyHomeAction.ReadLabel -> readLabel()
            is MyHomeAction.SaveLabel -> viewModelScope.launch {
                homeLogics.saveFromLabel(action.reading)
                _state.update {
                    it.copy(showAddSheet = false, labelPhoto = null, labelText = "", labelPreview = null, message = "Item saved.")
                }
            }
            is MyHomeAction.GeneratePlan -> generatePlan(action.item)
            is MyHomeAction.AcceptPlan -> {
                val preview = _state.value.planPreview ?: return
                viewModelScope.launch {
                    homeLogics.addPlannedTasks(preview.itemId, action.tasks)
                    _state.update { it.copy(planPreview = null, message = "${action.tasks.size} tasks added. Find them in Tasks.") }
                }
            }
            MyHomeAction.DiscardPlan -> _state.update { it.copy(planPreview = null) }
            is MyHomeAction.DeleteItem -> viewModelScope.launch { homeLogics.deleteItem(action.id) }
            is MyHomeAction.ConsentSend -> {
                val run = onConsent
                onConsent = null
                _state.update { it.copy(consent = null) }
                run?.invoke(action.text)
            }
            MyHomeAction.ConsentKeepOnDevice -> {
                onConsent = null
                _state.update { it.copy(consent = null, busy = false, busyItemId = null, message = KEPT_ON_DEVICE_MESSAGE) }
            }
            MyHomeAction.DismissMessage -> _state.update { it.copy(message = null) }
        }
    }

    private fun readLabel() {
        val s = _state.value
        if (s.labelPhoto == null && s.labelText.isBlank()) return
        _state.update { it.copy(busy = true, message = null) }
        if (s.labelPhoto != null) {
            runReadLabel(s.labelPhoto, s.labelText, textCloudConsent = false)
            return
        }
        withGate(s.labelText) { text, consent -> runReadLabel(null, text, consent) }
    }

    private fun runReadLabel(photo: ByteArray?, text: String, textCloudConsent: Boolean) {
        viewModelScope.launch {
            readLabel(photo, text, settings.current.allowPhotosToCloud, textCloudConsent)
                .onSuccess { r -> _state.update { it.copy(busy = false, labelPreview = LabelPreview(r.value, r.source)) } }
                .onFailure { e -> _state.update { it.copy(busy = false, message = e.userMessage(photo != null)) } }
        }
    }

    private fun generatePlan(item: HomeItem) {
        _state.update { it.copy(busyItemId = item.id, message = null) }
        // Only the item description (no photo) would be sent to the cloud.
        val description = listOfNotNull(item.name, item.category.wire, item.lastCondition.wire).joinToString(", ")
        withGate(description) { _, consent ->
            viewModelScope.launch {
                generatePlan(item, TaskScheduler.today().year, settings.current.languageCode, consent)
                    .onSuccess { r ->
                        _state.update { it.copy(busyItemId = null, planPreview = PlanPreview(item.id, r.value, r.source)) }
                    }
                    .onFailure { e -> _state.update { it.copy(busyItemId = null, message = e.userMessage(false)) } }
            }
        }
    }

    /** Runs [block] on-device, or after the Privacy Router + consent when the cloud is needed. */
    private fun withGate(text: String, block: (text: String, cloudConsent: Boolean) -> Unit) {
        viewModelScope.launch {
            when (val decision = gate.decide(text)) {
                GateDecision.RunOnDevice -> block(text, false)
                is GateDecision.SendToCloud -> block(decision.text, true)
                is GateDecision.NeedsConsent -> {
                    onConsent = { approved -> block(approved, true) }
                    _state.update { it.copy(consent = decision.verdict) }
                }
                GateDecision.Blocked -> _state.update {
                    it.copy(busy = false, busyItemId = null, message = "On-device AI isn't available and Settings are set to \"On-device only\".")
                }
            }
        }
    }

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
}
