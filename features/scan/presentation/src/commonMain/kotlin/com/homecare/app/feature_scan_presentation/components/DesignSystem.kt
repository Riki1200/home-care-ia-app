package com.homecare.app.feature_scan_presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.homecare.app.feature_scan_domain.model.AiSource
import com.homecare.app.feature_scan_domain.model.CareAction
import com.homecare.app.feature_scan_domain.model.Severity

/** Semantic tones. Chips and banners use a tinted background, never a saturated fill. */
enum class Tone(val color: Color) {
    Brand(Color(0xFF1F6F5C)),
    Positive(Color(0xFF2E7D32)),
    Caution(Color(0xFF8A5A00)),
    Warning(Color(0xFFB54708)),
    Critical(Color(0xFFB3261E)),
    Neutral(Color(0xFF56605C)),
    Cloud(Color(0xFF34558B)),
}

object Spacing {
    val screen = 20.dp
    val section = 28.dp
    val item = 16.dp
}

private val CardShape = RoundedCornerShape(16.dp)

/** Small uppercase section header, iOS grouped-list style. */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.8.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 4.dp, bottom = 8.dp),
    )
}

/** Grouped container: white surface, hairline border, rounded corners. */
@Composable
fun Section(
    title: String? = null,
    modifier: Modifier = Modifier,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        if (title != null) SectionHeader(title)
        Column(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLowest, CardShape)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CardShape),
            content = content,
        )
        if (footer != null) {
            Text(
                footer,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp, end = 4.dp),
            )
        }
    }
}

@Composable
fun SectionDivider() = HorizontalDivider(
    color = MaterialTheme.colorScheme.outlineVariant,
    modifier = Modifier.padding(start = Spacing.item),
)

/** Compact tinted label, e.g. "High severity", "Overdue". */
@Composable
fun StatusChip(text: String, tone: Tone, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = tone.color,
        modifier = modifier
            .background(tone.color.copy(alpha = 0.10f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

/** Which model answered: always visible next to AI results. */
@Composable
fun SourceLabel(source: AiSource, modifier: Modifier = Modifier) {
    val (text, tone, description) = when (source) {
        AiSource.ON_DEVICE -> Triple("On-device", Tone.Brand, "Answered on this device")
        AiSource.CLOUD -> Triple("Cloud", Tone.Cloud, "Answered by the cloud model")
    }
    Row(
        modifier = modifier
            .semantics { contentDescription = description }
            .background(tone.color.copy(alpha = 0.10f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).background(tone.color, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = tone.color)
    }
}

/** Inline message with an accent bar on the left. */
@Composable
fun Banner(
    text: String,
    tone: Tone = Tone.Neutral,
    title: String? = null,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .background(tone.color.copy(alpha = 0.07f), RoundedCornerShape(12.dp))
            .padding(end = 12.dp),
    ) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(tone.color, RoundedCornerShape(2.dp)))
        Column(Modifier.weight(1f).padding(start = 12.dp, top = 12.dp, bottom = 12.dp)) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = tone.color)
                Spacer(Modifier.height(2.dp))
            }
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        // Action sits inline on the right, vertically centered.
        if (action != null) Box(Modifier.align(Alignment.CenterVertically)) { action() }
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, loading: Boolean = false) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 20.dp),
        modifier = modifier.height(52.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            Spacer(Modifier.width(10.dp))
        }
        Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.height(48.dp),
    ) { Text(text, style = MaterialTheme.typography.titleSmall) }
}

@Composable
fun QuietButton(text: String, onClick: () -> Unit, enabled: Boolean = true, color: Color = MaterialTheme.colorScheme.primary) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.textButtonColors(contentColor = color),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        modifier = Modifier.heightIn(min = 36.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

/** Centered empty state: title, explanation and actions. Text only. */
@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier, actions: @Composable () -> Unit) {
    Section(modifier = modifier) {
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            actions()
        }
    }
}

fun CareAction.label(): String = when (this) {
    CareAction.MONITOR -> "Monitor"
    CareAction.CLEAN -> "Clean"
    CareAction.REPAIR -> "Repair"
    CareAction.REPLACE -> "Replace"
    CareAction.CALL_PRO -> "Call a professional"
}

fun Severity.label(): String = name.lowercase().replaceFirstChar { it.uppercase() } + " severity"

fun Severity.tone(): Tone = when (this) {
    Severity.LOW -> Tone.Positive
    Severity.MEDIUM -> Tone.Caution
    Severity.HIGH -> Tone.Warning
    Severity.URGENT -> Tone.Critical
}

fun urgencyLabel(days: Int): String = when {
    days <= 0 -> "Today"
    days == 1 -> "Within 1 day"
    days < 60 -> "Within $days days"
    else -> "Within ${days / 30} months"
}

fun com.homecare.app.feature_scan_domain.model.ItemCategory.label(): String =
    if (this == com.homecare.app.feature_scan_domain.model.ItemCategory.HVAC) "HVAC"
    else wire.replaceFirstChar { it.uppercase() }
