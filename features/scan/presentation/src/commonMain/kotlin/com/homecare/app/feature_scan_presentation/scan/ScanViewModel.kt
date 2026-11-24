package com.homecare.app.feature_scan_presentation.scan

import androidx.lifecycle.viewModelScope
import com.homecare.app.feature_scan_domain.ai.AiEngine
import com.homecare.app.feature_scan_domain.ai.AiError
import com.homecare.app.feature_scan_domain.ai.DownloadProgress
import com.homecare.app.feature_scan_domain.ai.OnDeviceStatus
import com.homecare.app.feature_scan_domain.debug.AiDebugEntry
import com.homecare.app.feature_scan_domain.debug.AiDebugLog
import com.homecare.app.feature_scan_domain.logics.DiagnoseLogic
import com.homecare.app.feature_scan_domain.model.AiResult
import com.homecare.app.feature_scan_domain.model.Diagnosis
import com.homecare.app.ui_utils.viewmodels.MviViewModel
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ScanState(
    val photo: ByteArray? = null,
    val note: String = "",
    val allowPhotoToCloud: Boolean = false,
    val isAnalyzing: Boolean = false,
    val result: AiResult<Diagnosis>? = null,
    val error: ScanError? = null,
    val modelStatus: OnDeviceStatus? = null,
    val downloadProgress: Float? = null,
    val showDebug: Boolean = false,
    val debugEntries: List<AiDebugEntry> = emptyList(),
) {
    val canAnalyze: Boolean get() = !isAnalyzing && (photo != null || note.isNotBlank())
}

enum class ScanError {
    /** Photo can't be analyzed on-device and photos to cloud are off: ask for a description. */
    ON_DEVICE_UNAVAILABLE,
    BUSY,
    INVALID_RESPONSE,
    GENERIC,
}

sealed class ScanAction {
    data class PhotoPicked(val bytes: ByteArray?) : ScanAction()
    data object RemovePhoto : ScanAction()
    data class NoteChanged(val note: String) : ScanAction()
    data class AllowPhotoToCloudChanged(val allowed: Boolean) : ScanAction()
    data object Analyze : ScanAction()
    data object DownloadModel : ScanAction()
    data object ToggleDebug : ScanAction()
    data object DismissError : ScanAction()
}

sealed class ScanEvent

class ScanViewModel(
    private val diagnose: DiagnoseLogic,
    private val engine: AiEngine,
    private val debugLog: AiDebugLog,
) : MviViewModel<ScanState, ScanAction, ScanEvent>() {

    override val initialState get() = ScanState()

    override fun onStateStart() {
        refreshModelStatus()
        viewModelScope.launch {
            debugLog.entries.collect { entries -> _state.update { it.copy(debugEntries = entries) } }
        }
    }

    override fun onAction(action: ScanAction) {
        when (action) {
            is ScanAction.PhotoPicked -> if (action.bytes != null) {
                _state.update { it.copy(photo = action.bytes, result = null, error = null) }
            }
            ScanAction.RemovePhoto -> _state.update { it.copy(photo = null, error = null) }
            is ScanAction.NoteChanged -> _state.update { it.copy(note = action.note) }
            is ScanAction.AllowPhotoToCloudChanged -> _state.update { it.copy(allowPhotoToCloud = action.allowed) }
            ScanAction.Analyze -> analyze()
            ScanAction.DownloadModel -> downloadModel()
            ScanAction.ToggleDebug -> _state.update { it.copy(showDebug = !it.showDebug) }
            ScanAction.DismissError -> _state.update { it.copy(error = null) }
        }
    }

    private fun analyze() {
        val current = state.value
        if (!current.canAnalyze) return
        _state.update { it.copy(isAnalyzing = true, error = null, result = null) }
        viewModelScope.launch {
            diagnose(
                image = current.photo,
                note = current.note,
                languageCode = "en",
                allowPhotoToCloud = current.allowPhotoToCloud,
            ).onSuccess { result ->
                _state.update { it.copy(isAnalyzing = false, result = result) }
            }.onFailure { err ->
                val error = when (err) {
                    is AiError.OnDeviceUnavailable -> ScanError.ON_DEVICE_UNAVAILABLE
                    is AiError.Busy -> ScanError.BUSY
                    is AiError.InvalidResponse -> ScanError.INVALID_RESPONSE
                    else -> ScanError.GENERIC
                }
                _state.update { it.copy(isAnalyzing = false, error = error) }
            }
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
}
