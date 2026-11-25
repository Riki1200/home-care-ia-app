package com.homecare.app.feature_scan_presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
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
        null -> Triple("Checking", Tone.Neutral, "Checking whether the on-device model is available.")
        OnDeviceStatus.AVAILABLE -> Triple("Ready", Tone.Positive, "Scans run privately on this device, even offline.")
        OnDeviceStatus.DOWNLOADABLE -> Triple("Not downloaded", Tone.Caution, "Download the on-device model to analyze photos privately and offline.")
        OnDeviceStatus.DOWNLOADING -> Triple("Downloading", Tone.Caution, "The on-device model is being downloaded by the system.")
        OnDeviceStatus.UNAVAILABLE -> Triple(
            "Unavailable",
            Tone.Neutral,
            "This device can't run the on-device model. Photos still never leave the device; text descriptions can use the cloud model with your permission.",
        )
    }
    Section(title = "On-device AI", modifier = modifier) {
        Column(Modifier.padding(Spacing.item), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Private model",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                StatusChip(chip, tone)
            }
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
