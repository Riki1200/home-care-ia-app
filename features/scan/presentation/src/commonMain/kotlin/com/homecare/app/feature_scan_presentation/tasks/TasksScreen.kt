package com.homecare.app.feature_scan_presentation.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homecare.app.feature_scan_domain.scheduling.DueStatus
import com.homecare.app.feature_scan_presentation.components.EmptyState
import com.homecare.app.feature_scan_presentation.components.PrimaryButton
import com.homecare.app.feature_scan_presentation.components.QuietButton
import com.homecare.app.feature_scan_presentation.components.Section
import com.homecare.app.feature_scan_presentation.components.SectionDivider
import com.homecare.app.feature_scan_presentation.components.Spacing
import com.homecare.app.feature_scan_presentation.components.StatusChip
import com.homecare.app.feature_scan_presentation.components.Tone
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun TasksScreen(contentPadding: PaddingValues = PaddingValues(), viewModel: TasksViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val groups = listOf(
        "Overdue" to state.rows.filter { it.status == DueStatus.OVERDUE },
        "This week" to state.rows.filter { it.status == DueStatus.DUE_TODAY || it.status == DueStatus.DUE_SOON },
        "Later" to state.rows.filter { it.status == DueStatus.UPCOMING },
    ).filter { it.second.isNotEmpty() }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = Spacing.screen, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.section),
    ) {
        if (state.loaded && state.rows.isEmpty()) {
            EmptyState(
                title = "Nothing scheduled",
                body = "Tasks appear here when you add a scan result or generate a maintenance plan for an item.",
            ) {
                PrimaryButton("Load sample home", { viewModel.onAction(TasksAction.LoadDemoHome) })
            }
        }
        groups.forEach { (title, rows) ->
            Section(title = "$title  ${rows.size}") {
                rows.forEachIndexed { index, row ->
                    if (index > 0) SectionDivider()
                    TaskRowView(row, viewModel::onAction)
                }
            }
        }
    }
}

@Composable
private fun TaskRowView(row: TaskRow, onAction: (TasksAction) -> Unit) {
    val tone = when (row.status) {
        DueStatus.OVERDUE -> Tone.Critical
        DueStatus.DUE_TODAY -> Tone.Warning
        DueStatus.DUE_SOON -> Tone.Caution
        DueStatus.UPCOMING -> Tone.Neutral
    }
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(row.task.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    listOfNotNull(row.itemName, row.intervalLabel, if (row.task.diy) "DIY" else "Professional").joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (row.task.why.isNotBlank()) {
                    Text(row.task.why, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
                }
            }
            Spacer(Modifier.width(8.dp))
            StatusChip(row.dueLabel, tone)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            QuietButton("Mark done", { onAction(TasksAction.Done(row.task.id)) })
            QuietButton("Snooze 7 days", { onAction(TasksAction.Snooze(row.task.id)) }, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            QuietButton("Remove", { onAction(TasksAction.Delete(row.task.id)) }, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
