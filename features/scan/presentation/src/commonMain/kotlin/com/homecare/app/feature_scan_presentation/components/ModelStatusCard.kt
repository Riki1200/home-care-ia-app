package com.homecare.app.feature_scan_presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.homecare.app.feature_scan_domain.ai.OnDeviceStatus

/** On-device model status with download progress (Android) and a plain-language explanation. */
@Composable
fun ModelStatusCard(
    status: OnDeviceStatus?,
    downloadProgress: Float?,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (chip, tone, body) = when (status) {
        null -> Triple("Checking", Tone.Neutral, "Checking the on-device model.")
        OnDeviceStatus.AVAILABLE -> Triple("Ready", Tone.Positive, "Scans run privately on this device, even offline.")
        OnDeviceStatus.DOWNLOADABLE -> Triple("Not downloaded", Tone.Caution, "Download the model to analyze photos privately and offline.")
        OnDeviceStatus.DOWNLOADING -> Triple("Downloading", Tone.Caution, "The system is downloading the on-device model.")
        OnDeviceStatus.UNAVAILABLE -> Triple(
            "Unavailable",
            Tone.Neutral,
            "Not supported on this device. Photos stay here; descriptions can use the cloud with your permission.",
        )
    }
    Section(title = "On-device AI", modifier = modifier) {
        Column(Modifier.padding(horizontal = Spacing.item, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                StatusChip(chip, tone)
            }
            when {
                downloadProgress != null -> LinearProgressIndicator(
                    progress = { downloadProgress },
                    modifier = Modifier.fillMaxWidth(),
                )
                status == OnDeviceStatus.DOWNLOADABLE -> SecondaryButton("Download model", onDownload)
                else -> Unit
            }
        }
    }
}
