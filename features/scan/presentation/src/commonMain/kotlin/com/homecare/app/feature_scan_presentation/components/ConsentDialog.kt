package com.homecare.app.feature_scan_presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.homecare.app.feature_scan_domain.model.PrivacyVerdict
import com.homecare.app.feature_scan_domain.model.SensitiveReason

/** Explicit consent before any text goes to the cloud, showing the Privacy Router verdict. */
@Composable
fun ConsentDialog(
    verdict: PrivacyVerdict,
    onSend: (String) -> Unit,
    onKeepOnDevice: () -> Unit,
) {
    val (message, sendText, sendLabel) = when (verdict) {
        is PrivacyVerdict.Safe -> Triple(
            "✅ On-device privacy check passed. Only this text will be sent (no photos):",
            verdict.text,
            "Send",
        )
        is PrivacyVerdict.Sensitive -> Triple(
            "🔒 Sensitive content detected (${verdict.reasons.joinToString { it.label() }}). " +
                "You can send a redacted version instead:",
            verdict.sanitizedText,
            "Send redacted",
        )
        is PrivacyVerdict.Unverified -> Triple(
            "The on-device privacy check isn't available, so this text is treated as sensitive. " +
                "Send it anyway? Only this text will be sent (no photos):",
            verdict.text,
            "Send anyway",
        )
    }
    AlertDialog(
        onDismissRequest = onKeepOnDevice,
        title = { Text("Use the cloud for this?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(message, style = MaterialTheme.typography.bodyMedium)
                Text("“$sendText”", style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
            }
        },
        confirmButton = { TextButton(onClick = { onSend(sendText) }) { Text(sendLabel) } },
        dismissButton = { TextButton(onClick = onKeepOnDevice) { Text("Keep on device") } },
    )
}

fun SensitiveReason.label(): String = when (this) {
    SensitiveReason.ADDRESS -> "address"
    SensitiveReason.PERSON -> "people"
    SensitiveReason.ID_NUMBER -> "ID numbers"
    SensitiveReason.VALUABLES -> "valuables"
    SensitiveReason.SECURITY -> "security"
    SensitiveReason.HEALTH -> "health"
    SensitiveReason.OTHER -> "personal info"
}

const val KEPT_ON_DEVICE_MESSAGE = "🔒 Kept on device (sensitive). Nothing was sent to the cloud."
