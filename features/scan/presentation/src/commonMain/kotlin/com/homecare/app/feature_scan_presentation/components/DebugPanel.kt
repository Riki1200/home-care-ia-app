package com.homecare.app.feature_scan_presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.homecare.app.feature_scan_domain.debug.AiDebugEntry
import com.homecare.app.feature_scan_domain.model.AiSource

/** Source + latency of recent AI calls, for testing and the demo video. */
@Composable
fun DebugPanel(entries: List<AiDebugEntry>, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Color(0xFF1B1F1D), RoundedCornerShape(16.dp))
            .padding(12.dp),
    ) {
        Text("AI CALLS", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
        if (entries.isEmpty()) Text("No AI calls yet.", color = Color.LightGray, fontFamily = FontFamily.Monospace)
        entries.forEach { e ->
            val source = when (e.source) {
                AiSource.ON_DEVICE -> "ON_DEVICE"
                AiSource.CLOUD -> "CLOUD"
                null -> "-"
            }
            Text(
                text = "${e.feature.padEnd(6)} ${source.padEnd(9)} ${e.latencyMs.toString().padStart(6)} ms  ${e.outcome}",
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
