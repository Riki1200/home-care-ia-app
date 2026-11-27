package com.homecare.app.feature_scan_presentation.seasons

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homecare.app.feature_scan_domain.model.ChecklistItem
import com.homecare.app.feature_scan_domain.model.Priority
import com.homecare.app.feature_scan_domain.model.Season
import com.homecare.app.feature_scan_presentation.components.Banner
import com.homecare.app.feature_scan_presentation.components.ConsentDialog
import com.homecare.app.feature_scan_presentation.components.PrimaryButton
import com.homecare.app.feature_scan_presentation.components.QuietButton
import com.homecare.app.feature_scan_presentation.components.Section
import com.homecare.app.feature_scan_presentation.components.SectionDivider
import com.homecare.app.feature_scan_presentation.components.SegmentedSwitch
import com.homecare.app.feature_scan_presentation.components.SourceLabel
import com.homecare.app.feature_scan_presentation.components.Spacing
import com.homecare.app.feature_scan_presentation.components.StatusChip
import com.homecare.app.feature_scan_presentation.components.Tone
import com.homecare.app.feature_scan_presentation.components.WorkingCard
import com.homecare.app.feature_scan_presentation.tasks.formatDate
import kotlinx.datetime.LocalDate
import org.koin.compose.koinInject

/** Season Mode: Hurricane / Rainy season / Power outage checklists, personalized from the inventory. */
@Composable
fun SeasonsScreen(contentPadding: PaddingValues = PaddingValues(), session: SeasonSession = koinInject()) {
    val state by session.state.collectAsStateWithLifecycle()
    val season = state.selected
    val checklist = state.checklists[season]
    val pendingHere = state.pending?.season == season

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = Spacing.screen, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(
            "Preparation checklists personalized from your home inventory.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SegmentedSwitch(
            options = Season.entries.map { it.title },
            selected = season.ordinal,
            onSelect = { session.select(Season.entries[it]) },
        )

        AnimatedContent(
            targetState = season,
            transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(120)) },
        ) { shown ->
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Section(
                    title = shown.title,
                    footer = if (state.itemCount == 0) {
                        "Add items in My Home for a checklist that fits your home."
                    } else {
                        "Personalized from ${state.itemCount} items in My Home. Only item names and categories are used."
                    },
                ) {
                    Text(shown.blurb, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
                }
            }
        }

        AnimatedVisibility(visible = pendingHere, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            WorkingCard(
                title = "Preparing your checklist",
                steps = listOf("Reading your inventory", "Checking privacy on this device", "Writing the checklist"),
            )
        }

        state.error?.let { error ->
            Banner(text = error, tone = Tone.Critical, title = "No checklist yet") {
                QuietButton("Dismiss", session::dismissError)
            }
        }

        if (checklist == null && !pendingHere) {
            PrimaryButton(
                text = "Create checklist",
                onClick = { session.generate(season) },
                enabled = state.pending == null,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        checklist?.let { c ->
            ChecklistProgress(done = c.done.size, total = c.items.size)
            Section(
                modifier = Modifier.animateContentSize(),
                title = "Checklist",
                footer = "Created ${runCatching { formatDate(LocalDate.parse(c.createdOn)) }.getOrDefault(c.createdOn)}. " +
                    "High priority first. Add a step to Tasks to schedule it.",
            ) {
                c.items.forEachIndexed { index, item ->
                    if (index > 0) SectionDivider()
                    ChecklistRow(
                        item = item,
                        done = index in c.done,
                        added = index in c.added,
                        onToggle = { session.toggle(season, index) },
                        onAdd = { session.addToTasks(season, index) },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                SourceLabel(c.source)
                Spacer(Modifier.width(8.dp))
                Text(
                    "${c.latencyMs} ms",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                QuietButton(
                    if (pendingHere) "Updating" else "Create again",
                    { session.generate(season) },
                    enabled = state.pending == null,
                )
            }
        }
    }

    state.consent?.let { verdict ->
        ConsentDialog(verdict = verdict, onSend = session::consentSend, onKeepOnDevice = session::consentKeepOnDevice)
    }
}

@Composable
private fun ChecklistProgress(done: Int, total: Int) {
    val fraction by animateFloatAsState(if (total == 0) 0f else done.toFloat() / total, tween(500))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("$done", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
            Text(
                " of $total ready",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
            drawStopIndicator = {},
            gapSize = 0.dp,
        )
    }
}

@Composable
private fun ChecklistRow(item: ChecklistItem, done: Boolean, added: Boolean, onToggle: () -> Unit, onAdd: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 6.dp, bottom = 2.dp)) {
        Row(
            Modifier.fillMaxWidth().toggleable(value = done, role = Role.Checkbox, onValueChange = { onToggle() }),
            verticalAlignment = Alignment.Top,
        ) {
            Checkbox(checked = done, onCheckedChange = null, modifier = Modifier.padding(12.dp))
            Column(Modifier.weight(1f).padding(top = 10.dp)) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                    color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                item.itemRef?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            StatusChip(item.priority.label(), item.priority.tone(), Modifier.padding(top = 10.dp))
        }
        if (!done) {
            Row(Modifier.padding(start = 44.dp)) {
                QuietButton(if (added) "Added to Tasks" else "Add to tasks", onAdd, enabled = !added)
            }
        }
    }
}

private fun Priority.label() = when (this) {
    Priority.HIGH -> "High"
    Priority.MEDIUM -> "Medium"
    Priority.LOW -> "Low"
}

private fun Priority.tone() = when (this) {
    Priority.HIGH -> Tone.Critical
    Priority.MEDIUM -> Tone.Caution
    Priority.LOW -> Tone.Neutral
}
