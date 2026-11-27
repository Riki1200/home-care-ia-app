package com.homecare.app.feature_scan_presentation.scan

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.homecare.app.feature_scan_presentation.components.SuggestionRow
import com.homecare.app.feature_scan_presentation.shell.ScreenshotMode
import com.homecare.app.feature_scan_presentation.components.WorkingCard
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homecare.app.feature_scan_presentation.components.Banner
import com.homecare.app.feature_scan_presentation.components.ConsentDialog
import com.homecare.app.feature_scan_presentation.components.DebugPanel
import com.homecare.app.feature_scan_presentation.components.DiagnosisCard
import com.homecare.app.feature_scan_presentation.components.ModelStatusCard
import com.homecare.app.feature_scan_presentation.components.PrimaryButton
import com.homecare.app.feature_scan_presentation.components.QuietButton
import com.homecare.app.feature_scan_presentation.components.SecondaryButton
import com.homecare.app.feature_scan_presentation.components.Section
import com.homecare.app.feature_scan_presentation.components.Spacing
import com.homecare.app.feature_scan_presentation.components.Tone
import com.homecare.app.feature_scan_presentation.picker.rememberImagePicker
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.koin.compose.viewmodel.koinViewModel
import com.homecare.app.feature_scan_domain.model.Diagnosis
import com.homecare.app.feature_scan_domain.model.RepairSubject
import com.homecare.app.feature_scan_presentation.repair.RepairSession
import org.koin.compose.koinInject

const val PRIVACY_PROMISE =
    "Photos of your home never leave your device. Only anonymous text descriptions go to the cloud, and only if you allow it."

@Composable
fun ScanScreen(contentPadding: PaddingValues = PaddingValues(), viewModel: ScanViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        ScreenshotMode.value("-hcScanText")?.let { text ->
            viewModel.onAction(ScanAction.NoteChanged(text))
            viewModel.onAction(ScanAction.Analyze)
        }
    }
    val repair = koinInject<RepairSession>()
    ScanContent(state, viewModel::onAction, contentPadding, onRepair = { repair.open(RepairSubject.from(it)) })
}

@Composable
private fun ScanContent(
    state: ScanState,
    onAction: (ScanAction) -> Unit,
    contentPadding: PaddingValues,
    onRepair: (Diagnosis) -> Unit = {},
) {
    val picker = rememberImagePicker { onAction(ScanAction.PhotoPicked(it)) }
    val scroll = rememberScrollState()
    val haptics = LocalHapticFeedback.current
    // Top of the result card inside the scrolling content, and the space taken by the top bar.
    var resultTop by remember { mutableIntStateOf(-1) }
    val density = LocalDensity.current
    val topInset = with(density) { (contentPadding.calculateTopPadding() + 12.dp).roundToPx() }
    // When a result (or the progress card) appears, bring it into view. A result is shown from
    // its top (item name and On-device / Cloud label); progress and errors follow the bottom.
    LaunchedEffect(state.result, state.isAnalyzing, state.error) {
        if (state.result == null && !state.isAnalyzing && state.error == null) return@LaunchedEffect
        if (state.result != null) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        // Follow the content while the card expands (its height grows during the animation).
        withTimeoutOrNull(1500) {
            snapshotFlow { scroll.maxValue to resultTop }.collect { (max, top) ->
                val target = if (state.result != null && top >= 0) (top - topInset).coerceIn(0, max) else max
                scroll.animateScrollTo(target)
            }
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(contentPadding)
            .padding(horizontal = Spacing.screen, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.section),
    ) {
        ModelStatusCard(
            status = state.modelStatus,
            downloadProgress = state.downloadProgress,
            onDownload = { onAction(ScanAction.DownloadModel) },
        )

        Section(title = "Photo", footer = "The photo is analyzed on this device and never uploaded. It is kept privately until you start a new scan.") {
            PhotoArea(
                photo = state.photo,
                pickerSupported = picker.isSupported,
                onPick = picker.launch,
                onRemove = { onAction(ScanAction.RemovePhoto) },
            )
        }

        Column {
            Text(
                if (state.photo == null) "DESCRIPTION" else "NOTE (OPTIONAL)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
            )
            OutlinedTextField(
                value = state.note,
                onValueChange = { onAction(ScanAction.NoteChanged(it)) },
                placeholder = { Text("For example: the AC drips water and smells musty") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
            )
            AnimatedVisibility(visible = state.note.isBlank() && state.photo == null) {
                SuggestionRow(
                    suggestions = SUGGESTIONS,
                    onPick = { onAction(ScanAction.NoteChanged(it)) },
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }

        PrimaryButton(
            text = if (state.isAnalyzing) "Analyzing" else "Diagnose",
            onClick = { onAction(ScanAction.Analyze) },
            enabled = state.canAnalyze,
            loading = state.isAnalyzing,
            modifier = Modifier.fillMaxWidth(),
        )

        AnimatedVisibility(visible = state.isAnalyzing, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            WorkingCard(
                title = "Analyzing",
                steps = if (state.photo != null) PHOTO_STEPS else TEXT_STEPS,
            )
        }

        state.error?.let { error ->
            Banner(title = "Could not diagnose", text = error.message(), tone = Tone.Critical) {
                QuietButton("Dismiss", { onAction(ScanAction.DismissMessage) })
            }
        }
        state.info?.let { info ->
            Banner(title = "Private", text = info, tone = Tone.Brand) {
                QuietButton("Dismiss", { onAction(ScanAction.DismissMessage) })
            }
        }

        AnimatedVisibility(
            modifier = Modifier.onGloballyPositioned { resultTop = it.positionInParent().y.toInt() },
            visible = state.result != null,
            enter = fadeIn(tween(350)) + slideInVertically(tween(450)) { it / 4 },
            exit = fadeOut(tween(150)),
        ) {
          state.result?.let { result ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DiagnosisCard(result)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SecondaryButton(
                        text = if (state.addedTask) "Task added" else "Add to tasks",
                        onClick = { onAction(ScanAction.AddToTasks) },
                        enabled = !state.addedTask,
                        modifier = Modifier.weight(1f),
                    )
                    SecondaryButton(
                        text = if (state.savedItem) "Item saved" else "Save item",
                        onClick = { onAction(ScanAction.SaveItem) },
                        enabled = !state.savedItem,
                        modifier = Modifier.weight(1f),
                    )
                }
                // Cloud preferred, text only: the photo never leaves the device.
                PrimaryButton(text = "Repair or replace?", onClick = { onRepair(result.value) }, modifier = Modifier.fillMaxWidth())
                QuietButton("New scan", { onAction(ScanAction.StartOver) })
            }
          }
        }

        Text(PRIVACY_PROMISE, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (state.showDebug) DebugPanel(state.debugEntries)
    }

    state.consent?.let { verdict ->
        ConsentDialog(
            verdict = verdict,
            onSend = { onAction(ScanAction.ConsentSend(it)) },
            onKeepOnDevice = { onAction(ScanAction.ConsentKeepOnDevice) },
        )
    }
}

@OptIn(ExperimentalResourceApi::class)
@Composable
private fun PhotoArea(photo: ByteArray?, pickerSupported: Boolean, onPick: () -> Unit, onRemove: () -> Unit) {
    val bitmap: ImageBitmap? = remember(photo) { photo?.let { runCatching { it.decodeToImageBitmap() }.getOrNull() } }
    if (bitmap != null) {
        Column {
            Image(
                bitmap,
                contentDescription = "Selected photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)),
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                QuietButton("Replace", onPick)
                QuietButton("Remove", onRemove, color = Tone.Critical.color)
            }
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .padding(10.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                .clickable(enabled = pickerSupported, onClick = onPick)
                .semantics { contentDescription = "Add a photo" },
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (pickerSupported) "Add a photo" else "Photos are not supported here",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    if (pickerSupported) "Choose from your library" else "Describe the problem below",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private val SUGGESTIONS = listOf(
    "The AC drips water and smells musty",
    "Inverter battery looks swollen",
    "Brown stain on the ceiling after rain",
    "Water heater makes popping noises",
)
private val TEXT_STEPS = listOf("Checking the description", "Assessing condition and risk", "Preparing a care plan")
private val PHOTO_STEPS = listOf("Reading the photo on this device", "Assessing condition and risk", "Preparing a care plan")

private fun ScanError.message(): String = when (this) {
    ScanError.PHOTO_NEEDS_ON_DEVICE ->
        "The on-device model isn't available, and photos are never sent to the cloud. Remove the photo and describe the problem, or allow photos to the cloud in Settings."
    ScanError.ON_DEVICE_ONLY ->
        "The on-device model isn't available and AI processing is set to On-device only. You can change this in Settings."
    ScanError.BUSY -> "The on-device model is busy. Try again in a few seconds."
    ScanError.INVALID_RESPONSE -> "The model couldn't produce a valid answer. Try again."
    ScanError.CLOUD_SETUP ->
        "The cloud model isn't available right now (service setup, quota or billing). On-device features keep working."
    ScanError.GENERIC -> "Something went wrong. Check your connection and try again."
}
