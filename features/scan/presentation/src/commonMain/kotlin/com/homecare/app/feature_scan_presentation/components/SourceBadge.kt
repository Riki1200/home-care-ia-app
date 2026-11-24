package com.homecare.app.feature_scan_presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.homecare.app.feature_scan_domain.model.AiSource

/** Always-visible indicator of which model answered. */
@Composable
fun SourceBadge(source: AiSource, modifier: Modifier = Modifier) {
    val (text, bg, description) = when (source) {
        AiSource.ON_DEVICE -> Triple("🔒 On-device", HomeCareColors.Primary, "Answered on your device")
        AiSource.CLOUD -> Triple("☁️ Cloud", Color(0xFF3B5B8C), "Answered by the cloud model")
    }
    Text(
        text = text,
        color = Color.White,
        style = MaterialTheme.typography.labelLarge,
        modifier = modifier
            .semantics { contentDescription = description }
            .background(bg, RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}
