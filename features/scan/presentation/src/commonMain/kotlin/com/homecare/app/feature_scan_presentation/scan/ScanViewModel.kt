package com.homecare.app.feature_scan_presentation.scan

import androidx.lifecycle.viewModelScope
import com.homecare.app.feature_scan_domain.session.SessionStore
import com.homecare.app.feature_scan_presentation.session.retryAfterBackground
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
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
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
    /** The diagnosis in progress; persisted so it resumes if the app is closed. */
    val pending: PendingDiagnosis? = null,
) {
    val canAnalyze: Boolean get() = !isAnalyzing && (photo != null || note.isNotBlank())
}

@Serializable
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
    data object StartOver : ScanAction()
}

sealed class ScanEvent

/** A diagnosis that was started and has not finished yet. */
@Serializable
data class PendingDiagnosis(
    val note: String,
    val textCloudConsent: Boolean,
    /** False while the Privacy Router has not decided where the text may run. */
    val routed: Boolean,
)

/** What is saved to disk: everything the user would lose by leaving (the photo is saved as a file). */
@Serializable
private data class ScanSnapshot(
    val note: String = "",
    val result: AiResult<Diagnosis>? = null,
    val error: ScanError? = null,
    val info: String? = null,
    val consent: PrivacyVerdict? = null,
    val savedItem: Boolean = false,
    val addedTask: Boolean = false,
    val pending: PendingDiagnosis? = null,
)

/** Thin ViewModel: the work lives in [ScanSession] so it keeps running when the screen is left. */
class ScanViewModel(private val session: ScanSession) : MviViewModel<ScanState, ScanAction, ScanEvent>() {
    // The base class reads this before [session] is set; the session's state replaces it at once.
    override val initialState get() = ScanState()

    init {
        _state.value = session.state.value
        viewModelScope.launch { session.state.collect { s -> _state.value = s } }
    }

    override fun onStateStart() = session.refreshModelStatus()

    override fun onAction(action: ScanAction) = session.onAction(action)
}


/**
 * App-scoped owner of the Scan flow. Requests run in its own scope (not the screen's), and the
 * draft, pending request and result are saved, so switching tabs, leaving the app or the OS
 * closing it never loses a scan: it resumes where it was.
 */
class ScanSession(
    private val diagnose: DiagnoseLogic,
    private val homeLogics: HomeLogics,
    private val gate: CloudGate,
    private val engine: AiEngine,
    private val settings: SettingsStore,
    private val debugLog: AiDebugLog,
    private val sessionStore: SessionStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _state = MutableStateFlow(ScanState())
    val state: StateFlow<ScanState> = _state.asStateFlow()

    init {
        scope.launch {
            debugLog.entries.collect { entries -> _state.update { it.copy(debugEntries = entries) } }
        }
        scope.launch {
            settings.settings.collect { s -> _state.update { it.copy(showDebug = s.showDebug) } }
        }
        scope.launch {
            persist(restoredPhoto = restore())
        }
    }

    fun onAction(action: ScanAction) {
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
                _state.update { it.copy(consent = null, isAnalyzing = false, pending = null, info = KEPT_ON_DEVICE) }
            ScanAction.SaveItem -> saveItem()
            ScanAction.AddToTasks -> addToTasks()
            ScanAction.DownloadModel -> downloadModel()
            ScanAction.ToggleDebug -> settings.update { it.copy(showDebug = !it.showDebug) }
            ScanAction.DismissMessage -> _state.update { it.copy(error = null, info = null) }
            ScanAction.StartOver -> if (!_state.value.isAnalyzing) {
                _state.update { ScanState(modelStatus = it.modelStatus, showDebug = it.showDebug, debugEntries = it.debugEntries) }
            }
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
        route(current.note)
    }

    /** Privacy Router step for text: on-device, cloud, ask for consent, or blocked. */
    private fun route(note: String) {
        _state.update { it.copy(isAnalyzing = true, pending = PendingDiagnosis(note, textCloudConsent = false, routed = false)) }
        scope.launch {
            when (val decision = gate.decide(note)) {
                GateDecision.RunOnDevice -> run(note, textCloudConsent = false)
                is GateDecision.SendToCloud -> run(decision.text, textCloudConsent = true)
                is GateDecision.NeedsConsent -> _state.update { it.copy(consent = decision.verdict, pending = null) }
                GateDecision.Blocked -> _state.update { it.copy(isAnalyzing = false, pending = null, error = ScanError.ON_DEVICE_ONLY) }
            }
        }
    }

    private fun run(note: String, textCloudConsent: Boolean) {
        _state.update { it.copy(isAnalyzing = true, pending = PendingDiagnosis(note, textCloudConsent, routed = true)) }
        scope.launch {
            val photo = _state.value.photo
            retryAfterBackground {
                diagnose(
                    image = photo,
                    note = note,
                    languageCode = settings.current.languageCode,
                    allowPhotoToCloud = settings.current.allowPhotosToCloud,
                    textCloudConsent = textCloudConsent,
                )
            }.onSuccess { result ->
                _state.update { it.copy(isAnalyzing = false, pending = null, result = result) }
            }.onFailure { err ->
                val error = when (err) {
                    is AiError.OnDeviceUnavailable ->
                        if (photo != null) ScanError.PHOTO_NEEDS_ON_DEVICE else ScanError.ON_DEVICE_ONLY
                    is AiError.Busy -> ScanError.BUSY
                    is AiError.InvalidResponse -> ScanError.INVALID_RESPONSE
                    else -> if (err.isCloudSetupProblem()) ScanError.CLOUD_SETUP else ScanError.GENERIC
                }
                _state.update { it.copy(isAnalyzing = false, pending = null, error = error) }
            }
        }
    }

    private fun saveItem() {
        val diagnosis = _state.value.result?.value ?: return
        scope.launch {
            homeLogics.saveFromDiagnosis(diagnosis)
            _state.update { it.copy(savedItem = true) }
        }
    }

    private fun addToTasks() {
        val diagnosis = _state.value.result?.value ?: return
        scope.launch {
            homeLogics.addTaskFromDiagnosis(diagnosis)
            _state.update { it.copy(addedTask = true) }
        }
    }

    fun refreshModelStatus() {
        scope.launch {
            val status = engine.onDeviceStatus()
            _state.update { it.copy(modelStatus = status) }
        }
    }

    private fun downloadModel() {
        if (_state.value.downloadProgress != null) return
        _state.update { it.copy(downloadProgress = 0f) }
        scope.launch {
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

    // ---- Persistence -------------------------------------------------------------------------

    /**
     * Loads the saved scan and resumes a request that was running when the app was closed.
     * Returns the restored photo (already on disk, so it is not written again).
     */
    private suspend fun restore(): ByteArray? {
        val snapshot = sessionStore.load(KEY, ScanSnapshot.serializer()) ?: return null
        val photo = sessionStore.loadBlob(PHOTO_KEY)
        // Keep anything the user already did in the few milliseconds before the restore.
        if (_state.value.photo != null || _state.value.note.isNotEmpty() || _state.value.isAnalyzing) return null
        _state.update {
            it.copy(
                photo = photo,
                note = snapshot.note,
                result = snapshot.result,
                error = snapshot.error,
                info = snapshot.info,
                consent = snapshot.consent,
                savedItem = snapshot.savedItem,
                addedTask = snapshot.addedTask,
                isAnalyzing = snapshot.consent != null,
            )
        }
        snapshot.pending?.let { pending ->
            if (pending.routed) run(pending.note, pending.textCloudConsent) else route(pending.note)
        }
        return photo
    }

    @OptIn(FlowPreview::class)
    private fun persist(restoredPhoto: ByteArray?) {
        scope.launch {
            // Typing is saved after a short pause; anything else (a request starting, a result)
            // is saved at once, so even an immediate kill can resume it.
            var last: ScanSnapshot? = null
            _state.map { it.toSnapshot() }.distinctUntilChanged()
                .debounce { s -> (if (last?.let { s.copy(note = it.note) == it } == true) 250L else 0L).also { last = s } }
                .collect { sessionStore.save(KEY, ScanSnapshot.serializer(), it) }
        }
        scope.launch {
            // ByteArray equality is by reference: only a new photo triggers a write.
            _state.map { it.photo }.distinctUntilChanged().dropWhile { it === restoredPhoto }
                .collect { sessionStore.saveBlob(PHOTO_KEY, it) }
        }
    }

    private fun ScanState.toSnapshot() = ScanSnapshot(
        note = note,
        result = result,
        error = error,
        info = info,
        consent = consent,
        savedItem = savedItem,
        addedTask = addedTask,
        pending = pending,
    )

    private companion object {
        const val KEY = "scan"
        const val PHOTO_KEY = "scan.photo"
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
