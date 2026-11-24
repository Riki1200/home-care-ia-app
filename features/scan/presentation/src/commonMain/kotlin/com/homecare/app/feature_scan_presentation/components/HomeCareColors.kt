package com.homecare.app.feature_scan_presentation.components

import androidx.compose.ui.graphics.Color
import com.homecare.app.feature_scan_domain.model.CareAction
import com.homecare.app.feature_scan_domain.model.Severity

object HomeCareColors {
    val Primary = Color(0xFF1F6F5C)
    val Accent = Color(0xFFF2A541)

    fun severity(severity: Severity): Color = when (severity) {
        Severity.LOW -> Color(0xFF2E7D32)
        Severity.MEDIUM -> Color(0xFF8D6E00)
        Severity.HIGH -> Color(0xFFC75000)
        Severity.URGENT -> Color(0xFFB3261E)
    }
}

fun CareAction.label(): String = when (this) {
    CareAction.MONITOR -> "Monitor"
    CareAction.CLEAN -> "Clean"
    CareAction.REPAIR -> "Repair"
    CareAction.REPLACE -> "Replace"
    CareAction.CALL_PRO -> "Call a pro"
}

fun CareAction.emoji(): String = when (this) {
    CareAction.MONITOR -> "👀"
    CareAction.CLEAN -> "🧽"
    CareAction.REPAIR -> "🔧"
    CareAction.REPLACE -> "♻️"
    CareAction.CALL_PRO -> "📞"
}

fun Severity.label(): String = name.lowercase().replaceFirstChar { it.uppercase() }

fun urgencyLabel(days: Int): String = when {
    days <= 0 -> "Today"
    days == 1 -> "Within 1 day"
    days < 60 -> "Within $days days"
    else -> "Within ${days / 30} months"
}
