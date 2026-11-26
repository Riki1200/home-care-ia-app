package com.homecare.app.feature_scan_presentation.scan

import androidx.lifecycle.viewModelScope
import com.homecare.app.feature_scan_domain.ai.AiEngine
import com.homecare.app.feature_scan_domain.ai.AiError
import com.homecare.app.feature_scan_domain.ai.DownloadProgress
import com.homecare.app.feature_scan_domain.ai.OnDeviceStatus
import com.homecare.app.feature_scan_domain.debug.AiDebugEntry
import com.homecare.app.feature_scan_domain.debug.AiDebugLog
import com.homecare.app.feature_scan_domain.logics.DiagnoseLogic
import com.homecare.app.feature_scan_domain.logics.HomeLogics
import com.homecare.app.feature_scan_domain.model.AiResult
import com.homecare.app.feature_scan_domain.model.Diagnosis
import com.homecare.app.feature_scan_domain.model.PrivacyVerdict
import com.homecare.app.feature_scan_domain.privacy.CloudGate
import com.homecare.app.feature_scan_domain.privacy.GateDecision
import com.homecare.app.feature_scan_domain.settings.SettingsStore
import com.homecare.app.ui_utils.viewmodels.MviViewModel
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ScanState(
    val photo: ByteArray? = null,
    val note: String = "",
    val isAnalyzing: Boolean = false,
    val result: AiResult<Diagnosis>? = null,
    val error: ScanError? = null,
    val info: String? = null,
    val consent: PrivacyVerdict? = null,
    val savedItem: Boolean = false,
    val addedTask: Boolean = false,
    val modelStatus: OnDeviceStatus? = null,
    val downloadProgress: Float? = null,
    val showDebug: Boolean = false,
    val debugEntries: List<AiDebugEntry> = emptyList(),
) {
    val canAnalyze: Boolean get() = !isAnalyzing && (photo != null || note.isNotBlank())
}

enum class ScanError {
    /** Photo can't be analyzed on-device and photos to cloud are off. */
    PHOTO_NEEDS_ON_DEVICE,

    /** Text can't run on-device and the user chose "On-device only". */
    ON_DEVICE_ONLY,
    BUSY,
    INVALID_RESPONSE,

    /** Firebase/API configuration problem (e.g. API disabled, App Check not set up). */
    CLOUD_SETUP,
    GENERIC,
}

sealed class ScanAction {
    data class PhotoPicked(val bytes: ByteArray?) : ScanAction()
    data object RemovePhoto : ScanAction()
    data class NoteChanged(val note: String) : ScanAction()
    data object Analyze : ScanAction()
    data class ConsentSend(val text: String) : ScanAction()
    data object ConsentKeepOnDevice : ScanAction()
    data object SaveItem : ScanAction()
    data object AddToTasks : ScanAction()
    data object DownloadModel : ScanAction()
    data object ToggleDebug : ScanAction()
    data object DismissMessage : ScanAction()
}

sealed class ScanEvent

class ScanViewModel(
    private val diagnose: DiagnoseLogic,
    private val homeLogics: HomeLogics,
    private val gate: CloudGate,
    private val engine: AiEngine,
    private val settings: SettingsStore,
    private val debugLog: AiDebugLog,
) : MviViewModel<ScanState, ScanAction, ScanEvent>() {

    override val initialState get() = ScanState()

    override fun onStateStart() {
        refreshModelStatus()
        viewModelScope.launch {
            debugLog.entries.collect { entries -> _state.update { it.copy(debugEntries = entries) } }
        }
        viewModelScope.launch {
            settings.settings.collect { s -> _state.update { it.copy(showDebug = s.showDebug) } }
        }
    }

    override fun onAction(action: ScanAction) {
        when (action) {
            is ScanAction.PhotoPicked -> if (action.bytes != null) {
                _state.update { it.copy(photo = action.bytes, result = null, error = null, info = null) }
            }
            ScanAction.RemovePhoto -> _state.update { it.copy(photo = null, error = null) }
            is ScanAction.NoteChanged -> _state.update { it.copy(note = action.note) }
            ScanAction.Analyze -> analyze()
            is ScanAction.ConsentSend -> {
                _state.update { it.copy(consent = null) }
                run(note = action.text, textCloudConsent = true)
            }
            ScanAction.ConsentKeepOnDevice ->
                _state.update { it.copy(consent = null, isAnalyzing = false, info = KEPT_ON_DEVICE) }
            ScanAction.SaveItem -> saveItem()
            ScanAction.AddToTasks -> addToTasks()
            ScanAction.DownloadModel -> downloadModel()
            ScanAction.ToggleDebug -> settings.update { it.copy(showDebug = !it.showDebug) }
            ScanAction.DismissMessage -> _state.update { it.copy(error = null, info = null) }
        }
    }

    private fun analyze() {
        val current = _state.value
        if (!current.canAnalyze) return
        _state.update {
            it.copy(isAnalyzing = true, error = null, info = null, result = null, savedItem = false, addedTask = false)
        }
        if (current.photo != null) {
            // Photos never go through the cloud gate: they follow the "photos to cloud" setting.
            run(note = current.note, textCloudConsent = false)
            return
        }
        viewModelScope.launch {
            when (val decision = gate.decide(current.note)) {
                GateDecision.RunOnDevice -> run(current.note, textCloudConsent = false)
                is GateDecision.SendToCloud -> run(decision.text, textCloudConsent = true)
                is GateDecision.NeedsConsent -> _state.update { it.copy(consent = decision.verdict) }
                GateDecision.Blocked -> _state.update { it.copy(isAnalyzing = false, error = ScanError.ON_DEVICE_ONLY) }
            }
        }
    }

    private fun run(note: String, textCloudConsent: Boolean) {
        val current = _state.value
        _state.update { it.copy(isAnalyzing = true) }
        viewModelScope.launch {
            diagnose(
                image = current.photo,
                note = note,
                languageCode = settings.current.languageCode,
                allowPhotoToCloud = settings.current.allowPhotosToCloud,
                textCloudConsent = textCloudConsent,
            ).onSuccess { result ->
                _state.update { it.copy(isAnalyzing = false, result = result) }
            }.onFailure { err ->
                val error = when (err) {
                    is AiError.OnDeviceUnavailable ->
                        if (current.photo != null) ScanError.PHOTO_NEEDS_ON_DEVICE else ScanError.ON_DEVICE_ONLY
                    is AiError.Busy -> ScanError.BUSY
                    is AiError.InvalidResponse -> ScanError.INVALID_RESPONSE
                    else -> if (err.isCloudSetupProblem()) ScanError.CLOUD_SETUP else ScanError.GENERIC
                }
                _state.update { it.copy(isAnalyzing = false, error = error) }
            }
        }
    }

    private fun saveItem() {
        val diagnosis = _state.value.result?.value ?: return
        viewModelScope.launch {
            homeLogics.saveFromDiagnosis(diagnosis)
            _state.update { it.copy(savedItem = true) }
        }
    }

    private fun addToTasks() {
        val diagnosis = _state.value.result?.value ?: return
        viewModelScope.launch {
            homeLogics.addTaskFromDiagnosis(diagnosis)
            _state.update { it.copy(addedTask = true) }
        }
    }

    private fun refreshModelStatus() {
        viewModelScope.launch {
            val status = engine.onDeviceStatus()
            _state.update { it.copy(modelStatus = status) }
        }
    }

    private fun downloadModel() {
        _state.update { it.copy(downloadProgress = 0f) }
        viewModelScope.launch {
            engine.downloadOnDeviceModel().collect { progress ->
                when (progress) {
                    is DownloadProgress.InProgress -> _state.update { it.copy(downloadProgress = progress.fraction) }
                    DownloadProgress.Completed, is DownloadProgress.Failed -> {
                        _state.update { it.copy(downloadProgress = null) }
                        refreshModelStatus()
                    }
                }
            }
        }
    }

    private companion object {
        const val KEPT_ON_DEVICE = com.homecare.app.feature_scan_presentation.components.KEPT_ON_DEVICE_MESSAGE
    }
}

/** 403 / disabled API / App Check problems: the user can't fix these by retrying. */
internal fun Throwable.isCloudSetupProblem(): Boolean {
    val text = generateSequence(this) { it.cause }.joinToString(" ") { it.message.orEmpty() }
    return listOf(
        "403", "PERMISSION_DENIED", "has not been used in project", "App Check", "API key not valid", "SERVICE_DISABLED",
        // Quota / billing on the Gemini Developer API project.
        "prepayment", "credits are depleted", "billing", "RESOURCE_EXHAUSTED", "429", "quota",
    )
        .any { text.contains(it, ignoreCase = true) }
}
