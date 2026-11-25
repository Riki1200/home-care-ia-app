package com.homecare.app.feature_scan_presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.homecare.app.feature_scan_domain.model.AiResult
import com.homecare.app.feature_scan_domain.model.CareAction
import com.homecare.app.feature_scan_domain.model.Diagnosis

@Composable
fun DiagnosisCard(result: AiResult<Diagnosis>, modifier: Modifier = Modifier) {
    val d = result.value
    Section(title = "Diagnosis", modifier = modifier) {
        Column(Modifier.padding(Spacing.item), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    d.item,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                SourceLabel(result.source)
            }
            Column {
                Text(
                    "RECOMMENDED ACTION",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    d.action.label(),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (d.action == CareAction.CALL_PRO) Tone.Critical.color else MaterialTheme.colorScheme.primary,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusChip(d.severity.label(), d.severity.tone())
                StatusChip(urgencyLabel(d.urgencyDays), Tone.Neutral)
                StatusChip(if (d.diy) "DIY" else "Professional", Tone.Neutral)
            }
            if (d.summary.isNotBlank()) {
                Text(d.summary, style = MaterialTheme.typography.bodyLarge)
            }
        }
        if (d.steps.isNotEmpty()) {
            SectionDivider()
            Column(Modifier.padding(Spacing.item), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (d.diy) "STEPS" else "WHAT TO DO",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                d.steps.forEachIndexed { i, step ->
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            Modifier.size(22.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "${i + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(step, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        if (d.safetyNote.isNotBlank()) {
            SectionDivider()
            Banner(
                title = "Safety",
                text = d.safetyNote,
                tone = Tone.Critical,
                modifier = Modifier.padding(Spacing.item),
            )
        }
        SectionDivider()
        Text(
            "${d.category.label()} · condition ${d.condition.wire} · ${result.latencyMs} ms",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.item, vertical = 12.dp),
        )
    }
}
