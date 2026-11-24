package com.homecare.app.feature_scan_presentation.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homecare.app.feature_scan_domain.scheduling.DueStatus
import com.homecare.app.feature_scan_presentation.components.HomeCareColors
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun TasksScreen(viewModel: TasksViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                "Tasks",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = HomeCareColors.Primary,
            )
        }
        if (state.loaded && state.rows.isEmpty()) {
            item {
                Column(
                    Modifier.fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(24.dp))
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("✅", style = MaterialTheme.typography.displaySmall)
                    Text("No tasks yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Scan something or generate a maintenance plan from My Home.")
                    Button(
                        onClick = { viewModel.onAction(TasksAction.LoadDemoHome) },
                        colors = ButtonDefaults.buttonColors(containerColor = HomeCareColors.Accent),
                    ) { Text("Load demo home", color = MaterialTheme.colorScheme.onSurface) }
                }
            }
        }
        items(state.rows, key = { it.task.id }) { row -> TaskCard(row, viewModel::onAction) }
    }
}

@Composable
private fun TaskCard(row: TaskRow, onAction: (TasksAction) -> Unit) {
    val color = when (row.status) {
        DueStatus.OVERDUE -> Color(0xFFB3261E)
        DueStatus.DUE_TODAY -> Color(0xFFC75000)
        DueStatus.DUE_SOON -> Color(0xFF8D6E00)
        DueStatus.UPCOMING -> HomeCareColors.Primary
    }
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(row.dueLabel, color = color, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Text(row.task.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                listOfNotNull(row.itemName, row.intervalLabel, if (row.task.diy) "DIY" else "Pro").joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
            )
            if (row.task.why.isNotBlank()) Text(row.task.why, style = MaterialTheme.typography.bodyMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { onAction(TasksAction.Done(row.task.id)) },
                    colors = ButtonDefaults.buttonColors(containerColor = HomeCareColors.Primary),
                ) { Text("Done") }
                TextButton(onClick = { onAction(TasksAction.Snooze(row.task.id)) }) { Text("Snooze 7 days") }
                TextButton(onClick = { onAction(TasksAction.Delete(row.task.id)) }) { Text("Delete") }
            }
        }
    }
}
