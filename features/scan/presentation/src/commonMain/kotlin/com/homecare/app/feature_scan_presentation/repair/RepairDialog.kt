package com.homecare.app.feature_scan_presentation.repair

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homecare.app.feature_scan_domain.model.AiResult
import com.homecare.app.feature_scan_domain.model.RepairAdvice
import com.homecare.app.feature_scan_domain.model.RepairRecommendation
import com.homecare.app.feature_scan_presentation.components.Banner
import com.homecare.app.feature_scan_presentation.components.ConsentDialog
import com.homecare.app.feature_scan_presentation.components.SourceLabel
import com.homecare.app.feature_scan_presentation.components.Tone
import org.koin.compose.koinInject

/** "Repair or Replace?" sheet, shown above any tab while open. */
@Composable
fun RepairDialogHost(session: RepairSession = koinInject()) {
    val state by session.state.collectAsStateWithLifecycle()
    val subject = state.subject
    if (!state.open || subject == null) return

    state.consent?.let { verdict ->
        ConsentDialog(verdict = verdict, onSend = session::consentSend, onKeepOnDevice = session::consentKeepOnDevice)
        return
    }

    AlertDialog(
        onDismissRequest = session::close,
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Repair or replace?")
                    Text(
                        subject.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                state.advice?.let { SourceLabel(it.source) }
            }
        },
        text = {
            AnimatedContent(
                targetState = when {
                    state.advice != null -> 2
                    state.error != null -> 1
                    else -> 0
                },
                transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(150)) },
            ) { stage ->
                when (stage) {
                    2 -> state.advice?.let { AdviceContent(it) }
                    1 -> Banner(text = state.error.orEmpty(), tone = Tone.Critical, title = "No advice yet")
                    else -> Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 12.dp)) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "Comparing repair and replacement. Only a short text description is used, never photos.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = session::close) { Text("Done") } },
        dismissButton = if (state.error != null) {
            { TextButton(onClick = session::retry) { Text("Try again") } }
        } else {
            null
        },
    )
}

@Composable
private fun AdviceContent(result: AiResult<RepairAdvice>) {
    val advice = result.value
    val (headline, tone) = when (advice.recommendation) {
        RepairRecommendation.REPAIR -> "Repair it" to Tone.Brand
        RepairRecommendation.REPLACE -> "Replace it" to Tone.Warning
        RepairRecommendation.MONITOR -> "Keep an eye on it" to Tone.Positive
    }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column {
            Text(
                "RECOMMENDATION",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(headline, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = tone.color)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CostTile("Repair", advice.repairCostRange, highlighted = advice.recommendation == RepairRecommendation.REPAIR, Modifier.weight(1f))
            CostTile("Replace", advice.replaceCostRange, highlighted = advice.recommendation == RepairRecommendation.REPLACE, Modifier.weight(1f))
        }
        Text(
            "Rough estimates. Prices vary by location and installer.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(advice.reasoning, style = MaterialTheme.typography.bodyMedium)
        if (advice.upgrades.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "UPGRADES WORTH CONSIDERING",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                advice.upgrades.forEach { upgrade ->
                    Column {
                        Text(upgrade.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        if (upgrade.benefit.isNotBlank()) {
                            Text(upgrade.benefit, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (advice.safety.isNotBlank()) Banner(text = advice.safety, tone = Tone.Critical, title = "Safety")
        Text(
            "Answered in ${result.latencyMs} ms",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CostTile(label: String, value: String, highlighted: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier
            .background(
                if (highlighted) colors.primary.copy(alpha = 0.10f) else colors.surfaceContainerHigh,
                RoundedCornerShape(12.dp),
            )
            .padding(12.dp)
            .fillMaxWidth(),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (highlighted) colors.primary else colors.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
}
