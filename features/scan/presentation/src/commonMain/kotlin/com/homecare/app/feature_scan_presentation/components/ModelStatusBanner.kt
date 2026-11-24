package com.homecare.app.feature_scan_presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.homecare.app.feature_scan_domain.ai.OnDeviceStatus

@Composable
fun ModelStatusBanner(
    status: OnDeviceStatus?,
    downloadProgress: Float?,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val text = when (status) {
        null -> "Checking on-device AI…"
        OnDeviceStatus.AVAILABLE -> "🔒 On-device AI is ready. Scans run privately on this device, even offline."
        OnDeviceStatus.DOWNLOADABLE -> "The on-device AI model is not downloaded yet."
        OnDeviceStatus.DOWNLOADING -> "Downloading the on-device AI model…"
        OnDeviceStatus.UNAVAILABLE ->
            "On-device AI isn't available on this device. Photos still stay on your device: " +
                "describe the problem in text, or allow this photo to be analyzed in the cloud."
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium)
        when {
            downloadProgress != null -> LinearProgressIndicator(
                progress = { downloadProgress },
                modifier = Modifier.fillMaxWidth(),
            )
            status == OnDeviceStatus.DOWNLOADABLE -> Button(onClick = onDownload) {
                Text("Download on-device model")
            }
            else -> Unit
        }
    }
}
