package com.homecare.app.feature_scan_presentation.components

import androidx.compose.runtime.Composable
import com.homecare.app.feature_scan_domain.model.PrivacyVerdict
import com.homecare.app.feature_scan_domain.model.SensitiveReason
import com.mohamedrejeb.calf.ui.dialog.AdaptiveAlertDialog
import com.mohamedrejeb.calf.ui.dialog.uikit.AlertDialogIosActionStyle

/**
 * Explicit consent before any text goes to the cloud, showing the Privacy Router verdict.
 * Native UIAlertController on iOS, Material dialog on Android.
 */
@Composable
fun ConsentDialog(
    verdict: PrivacyVerdict,
    onSend: (String) -> Unit,
    onKeepOnDevice: () -> Unit,
) {
    val (message, sendText, sendLabel) = when (verdict) {
        is PrivacyVerdict.Safe -> Triple(
            "The on-device privacy check passed. Only this text will be sent, never photos:",
            verdict.text,
            "Send",
        )
        is PrivacyVerdict.Sensitive -> Triple(
            "Sensitive details were found (${verdict.reasons.joinToString { it.label() }}). " +
                "You can send this redacted version instead:",
            verdict.sanitizedText,
            "Send redacted",
        )
        is PrivacyVerdict.Unverified -> Triple(
            "The on-device privacy check isn't available, so this text is treated as sensitive. " +
                "Only this text would be sent, never photos:",
            verdict.text,
            "Send anyway",
        )
    }
    AdaptiveAlertDialog(
        onConfirm = { onSend(sendText) },
        onDismiss = onKeepOnDevice,
        confirmText = sendLabel,
        dismissText = "Keep on device",
        title = "Use the cloud?",
        text = "$message\n\n“$sendText”",
        iosConfirmButtonStyle = AlertDialogIosActionStyle.Default,
        iosDismissButtonStyle = AlertDialogIosActionStyle.Cancel,
    )
}

fun SensitiveReason.label(): String = when (this) {
    SensitiveReason.ADDRESS -> "address"
    SensitiveReason.PERSON -> "people"
    SensitiveReason.ID_NUMBER -> "ID numbers"
    SensitiveReason.VALUABLES -> "valuables"
    SensitiveReason.SECURITY -> "security"
    SensitiveReason.HEALTH -> "health"
    SensitiveReason.OTHER -> "personal information"
}

const val KEPT_ON_DEVICE_MESSAGE = "Kept on device. Nothing was sent to the cloud."
