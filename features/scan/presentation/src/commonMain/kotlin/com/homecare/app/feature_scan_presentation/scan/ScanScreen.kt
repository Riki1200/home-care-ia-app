package com.homecare.app.feature_scan_presentation.scan

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.homecare.app.feature_scan_presentation.components.ConsentDialog
import com.homecare.app.feature_scan_presentation.components.DebugPanel
import com.homecare.app.feature_scan_presentation.components.DiagnosisCard
import com.homecare.app.feature_scan_presentation.components.HomeCareColors
import com.homecare.app.feature_scan_presentation.components.ModelStatusBanner
import com.homecare.app.feature_scan_presentation.picker.rememberImagePicker
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ScanScreen(viewModel: ScanViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ScanContent(state = state, onAction = viewModel::onAction)
}

@Composable
private fun ScanContent(state: ScanState, onAction: (ScanAction) -> Unit) {
    val picker = rememberImagePicker { onAction(ScanAction.PhotoPicked(it)) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Scan",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = HomeCareColors.Primary,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { onAction(ScanAction.ToggleDebug) }) {
                Text(if (state.showDebug) "Hide debug" else "Debug")
            }
        }
        Text(
            "🔒 Photos of your home never leave your device. Only anonymous text descriptions go to the " +
                "cloud, and only if you allow it.",
            style = MaterialTheme.typography.bodyMedium,
        )
        ModelStatusBanner(
            status = state.modelStatus,
            downloadProgress = state.downloadProgress,
            onDownload = { onAction(ScanAction.DownloadModel) },
        )

        PhotoBox(
            photo = state.photo,
            pickerSupported = picker.isSupported,
            onPick = picker.launch,
            onRemove = { onAction(ScanAction.RemovePhoto) },
        )

        OutlinedTextField(
            value = state.note,
            onValueChange = { onAction(ScanAction.NoteChanged(it)) },
            label = { Text(if (state.photo == null) "Describe the problem" else "Optional note") },
            placeholder = { Text("e.g. AC drips water and smells musty") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
        )

        Button(
            onClick = { onAction(ScanAction.Analyze) },
            enabled = state.canAnalyze,
            colors = ButtonDefaults.buttonColors(containerColor = HomeCareColors.Primary),
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) {
            if (state.isAnalyzing) {
                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(12.dp))
                Text("Analyzing…")
            } else {
                Text("Diagnose", style = MaterialTheme.typography.titleMedium)
            }
        }

        state.error?.let { ErrorCard(it, onDismiss = { onAction(ScanAction.DismissMessage) }) }
        state.info?.let { InfoCard(it, onDismiss = { onAction(ScanAction.DismissMessage) }) }
        state.result?.let { result ->
            DiagnosisCard(result)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onAction(ScanAction.AddToTasks) },
                    enabled = !state.addedTask,
                    modifier = Modifier.weight(1f).height(48.dp),
                ) { Text(if (state.addedTask) "✓ Task added" else "Add to tasks") }
                OutlinedButton(
                    onClick = { onAction(ScanAction.SaveItem) },
                    enabled = !state.savedItem,
                    modifier = Modifier.weight(1f).height(48.dp),
                ) { Text(if (state.savedItem) "✓ Item saved" else "Save item") }
            }
        }
        state.consent?.let { verdict ->
            ConsentDialog(
                verdict = verdict,
                onSend = { onAction(ScanAction.ConsentSend(it)) },
                onKeepOnDevice = { onAction(ScanAction.ConsentKeepOnDevice) },
            )
        }
        if (state.showDebug) DebugPanel(state.debugEntries)
    }
}

@OptIn(ExperimentalResourceApi::class)
@Composable
private fun PhotoBox(photo: ByteArray?, pickerSupported: Boolean, onPick: () -> Unit, onRemove: () -> Unit) {
    val bitmap: ImageBitmap? = remember(photo) { photo?.let { runCatching { it.decodeToImageBitmap() }.getOrNull() } }
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, HomeCareColors.Primary.copy(alpha = 0.3f), shape)
            .clickable(enabled = pickerSupported, onClick = onPick)
            .semantics { contentDescription = if (photo == null) "Pick a photo to scan" else "Selected photo" },
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(bitmap, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            TextButton(onClick = onRemove, modifier = Modifier.align(Alignment.TopEnd)) { Text("Remove") }
        } else {
            Text(
                text = if (pickerSupported) "📷  Tap to pick a photo" else "Photo scan coming soon on this platform.\nDescribe the problem below.",
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@Composable
private fun InfoCard(text: String, onDismiss: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        Text(text)
        TextButton(onClick = onDismiss) { Text("OK") }
    }
}

@Composable
private fun ErrorCard(error: ScanError, onDismiss: () -> Unit) {
    val text = when (error) {
        ScanError.PHOTO_NEEDS_ON_DEVICE ->
            "🔒 Kept on device: on-device AI isn't available, and your photo is never sent to the cloud. " +
                "Remove the photo and describe the problem in text, or allow photos to the cloud in Settings."
        ScanError.ON_DEVICE_ONLY ->
            "On-device AI isn't available and Settings are set to \"On-device only\". " +
                "Change the AI preference in Settings to use the cloud."
        ScanError.BUSY -> "The on-device AI is busy. Please try again in a few seconds."
        ScanError.INVALID_RESPONSE -> "The AI couldn't produce a valid answer. Please try again."
        ScanError.GENERIC -> "Something went wrong. Check your connection and try again."
    }
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        Text(text, color = MaterialTheme.colorScheme.onErrorContainer)
        TextButton(onClick = onDismiss) { Text("OK") }
    }
}
