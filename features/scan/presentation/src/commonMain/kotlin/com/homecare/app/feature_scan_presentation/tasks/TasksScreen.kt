package com.homecare.app.feature_scan_presentation.tasks

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homecare.app.feature_scan_domain.scheduling.DueStatus
import com.homecare.app.feature_scan_presentation.components.EmptyState
import com.homecare.app.feature_scan_presentation.components.PrimaryButton
import com.homecare.app.feature_scan_presentation.components.QuietButton
import com.homecare.app.feature_scan_presentation.components.SectionHeader
import com.homecare.app.feature_scan_presentation.components.Spacing
import com.homecare.app.feature_scan_presentation.components.StatusChip
import com.homecare.app.feature_scan_presentation.components.Tone
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun TasksScreen(contentPadding: PaddingValues = PaddingValues(), viewModel: TasksViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val onAction = viewModel::onAction
    val groups = listOf(
        "Overdue" to state.rows.filter { it.status == DueStatus.OVERDUE },
        "This week" to state.rows.filter { it.status == DueStatus.DUE_TODAY || it.status == DueStatus.DUE_SOON },
        "Later" to state.rows.filter { it.status == DueStatus.UPCOMING },
    ).filter { it.second.isNotEmpty() }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Spacing.screen,
                end = Spacing.screen,
                top = contentPadding.calculateTopPadding() + 16.dp,
                bottom = contentPadding.calculateBottomPadding() + 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (state.loaded && state.rows.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        title = "Nothing scheduled",
                        body = "Tasks appear here when you add a scan result or generate a maintenance plan for an item.",
                    ) { PrimaryButton("Load sample home", { onAction(TasksAction.LoadDemoHome) }) }
                }
            }
            if (state.rows.isNotEmpty()) {
                item(key = "summary") { HealthSummary(state, Modifier.animateItem()) }
                item(key = "hint") {
                    Text(
                        "Swipe right to mark done, left to snooze.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp).animateItem(),
                    )
                }
            }
            groups.forEach { (title, rows) ->
                item(key = "header-$title") {
                    SectionHeader("$title  ${rows.size}", Modifier.padding(top = 14.dp).animateItem())
                }
                items(rows, key = { it.task.id }) { row ->
                    SwipeableTask(row, onAction, Modifier.animateItem())
                }
            }
        }

        // Undo bar.
        AnimatedVisibility(
            visible = state.undo != null,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = contentPadding.calculateBottomPadding() + 12.dp, start = Spacing.screen, end = Spacing.screen),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.inverseSurface, RoundedCornerShape(14.dp))
                    .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    state.undo?.message.orEmpty(),
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                QuietButton("Undo", { onAction(TasksAction.Undo) }, color = MaterialTheme.colorScheme.inversePrimary)
            }
        }
    }
}

/** At-a-glance status with an animated progress bar. */
@Composable
private fun HealthSummary(state: TasksState, modifier: Modifier = Modifier) {
    val progress by animateFloatAsState(state.onTrack, tween(700))
    val tone = when {
        state.overdue == 0 -> Tone.Positive
        state.onTrack >= 0.7f -> Tone.Caution
        else -> Tone.Critical
    }
    Column(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, RoundedCornerShape(16.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .padding(Spacing.item),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "${(progress * 100).toInt()}%",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.ExtraBold,
                color = tone.color,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                "of tasks on track",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        LinearProgressIndicator(
            progress = { progress },
            color = tone.color,
            trackColor = tone.color.copy(alpha = 0.12f),
            modifier = Modifier.fillMaxWidth().height(6.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusChip("${state.overdue} overdue", if (state.overdue > 0) Tone.Critical else Tone.Neutral)
            StatusChip("${state.thisWeek} this week", Tone.Caution)
            StatusChip("${state.rows.size} open", Tone.Neutral)
        }
    }
}

@Composable
private fun SwipeableTask(row: TaskRow, onAction: (TasksAction) -> Unit, modifier: Modifier = Modifier) {
    val swipe = rememberSwipeToDismissBoxState()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(16.dp)
    val bg by animateColorAsState(
        when (swipe.dismissDirection) {
            SwipeToDismissBoxValue.StartToEnd -> Tone.Positive.color
            SwipeToDismissBoxValue.EndToStart -> Tone.Caution.color
            else -> Color.Transparent
        },
    )
    SwipeToDismissBox(
        state = swipe,
        modifier = modifier,
        onDismiss = { direction ->
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> onAction(TasksAction.Done(row.task.id))
                SwipeToDismissBoxValue.EndToStart -> onAction(TasksAction.Snooze(row.task.id))
                else -> Unit
            }
            // Recurring tasks stay in the list with a new due date: snap the row back.
            scope.launch { swipe.reset() }
        },
        backgroundContent = {
            Row(
                Modifier.fillMaxSize().background(bg, shape).padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Done", color = Color.White, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("Snooze", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
    ) {
        TaskCard(row, onAction, shape)
    }
}

@Composable
private fun TaskCard(row: TaskRow, onAction: (TasksAction) -> Unit, shape: RoundedCornerShape) {
    val tone = when (row.status) {
        DueStatus.OVERDUE -> Tone.Critical
        DueStatus.DUE_TODAY -> Tone.Warning
        DueStatus.DUE_SOON -> Tone.Caution
        DueStatus.UPCOMING -> Tone.Neutral
    }
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 4.dp),
    ) {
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
            QuietButton("Snooze", { onAction(TasksAction.Snooze(row.task.id)) }, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            QuietButton("Remove", { onAction(TasksAction.Delete(row.task.id)) }, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
