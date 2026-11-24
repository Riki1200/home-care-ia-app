package com.homecare.app.feature_scan_presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homecare.app.feature_scan_domain.model.HomeItem
import com.homecare.app.feature_scan_domain.model.ItemCategory
import com.homecare.app.feature_scan_domain.model.LabelReading
import com.homecare.app.feature_scan_domain.scheduling.TaskScheduler
import com.homecare.app.feature_scan_presentation.components.ConsentDialog
import com.homecare.app.feature_scan_presentation.components.HomeCareColors
import com.homecare.app.feature_scan_presentation.components.SourceBadge
import com.homecare.app.feature_scan_presentation.picker.rememberImagePicker
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun MyHomeScreen(viewModel: MyHomeViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val onAction = viewModel::onAction
    val currentYear = remember { TaskScheduler.today().year }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "My Home",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = HomeCareColors.Primary,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { onAction(MyHomeAction.OpenAdd) },
                    colors = ButtonDefaults.buttonColors(containerColor = HomeCareColors.Primary),
                ) { Text("+ Add item") }
            }
        }
        state.message?.let { msg ->
            item {
                Row(
                    Modifier.fillMaxWidth()
                        .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(msg, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onAction(MyHomeAction.DismissMessage) }) { Text("OK") }
                }
            }
        }
        if (state.loaded && state.items.isEmpty()) {
            item { EmptyHome(onLoadDemo = { onAction(MyHomeAction.LoadDemoHome) }) }
        }
        items(state.items, key = { it.id }) { item ->
            ItemCard(
                item = item,
                currentYear = currentYear,
                planning = state.busyItemId == item.id,
                onPlan = { onAction(MyHomeAction.GeneratePlan(item)) },
                onDelete = { onAction(MyHomeAction.DeleteItem(item.id)) },
            )
        }
        if (state.items.isNotEmpty()) {
            item {
                TextButton(onClick = { onAction(MyHomeAction.LoadDemoHome) }) { Text("Load demo home") }
            }
        }
    }

    if (state.showAddSheet) AddItemDialog(state, onAction)
    state.planPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = { onAction(MyHomeAction.DiscardPlan) },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Maintenance plan", modifier = Modifier.weight(1f))
                    SourceBadge(preview.source)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    preview.tasks.forEach { t ->
                        Column {
                            Text(t.title, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${TaskScheduler.intervalLabel(t.intervalDays)} · ${if (t.diy) "DIY" else "Pro"} · ${t.why}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { onAction(MyHomeAction.AcceptPlan) }) { Text("Add ${preview.tasks.size} tasks") } },
            dismissButton = { TextButton(onClick = { onAction(MyHomeAction.DiscardPlan) }) { Text("Discard") } },
        )
    }
    state.consent?.let {
        ConsentDialog(
            verdict = it,
            onSend = { text -> onAction(MyHomeAction.ConsentSend(text)) },
            onKeepOnDevice = { onAction(MyHomeAction.ConsentKeepOnDevice) },
        )
    }
}

@Composable
private fun EmptyHome(onLoadDemo: () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(24.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("🏠", style = MaterialTheme.typography.displaySmall)
        Text("Your home inventory is empty", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
            "Add appliances by snapping their label, or load a demo home to explore Home Care.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onClick = onLoadDemo, colors = ButtonDefaults.buttonColors(containerColor = HomeCareColors.Accent)) {
            Text("Load demo home", color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun ItemCard(item: HomeItem, currentYear: Int, planning: Boolean, onPlan: () -> Unit, onDelete: () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(item.category.emoji(), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    val details = listOfNotNull(
                        item.brand,
                        item.model,
                        item.ageYears(currentYear)?.let { "$it years old" },
                        item.powerInfo,
                    ).joinToString(" · ")
                    if (details.isNotEmpty()) Text(details, style = MaterialTheme.typography.bodySmall)
                    Text("Condition: ${item.lastCondition.wire}", style = MaterialTheme.typography.bodySmall)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onPlan, enabled = !planning) {
                    if (planning) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.size(8.dp))
                    }
                    Text("Maintenance plan")
                }
                TextButton(onClick = onDelete) { Text("Delete") }
            }
        }
    }
}

@Composable
private fun AddItemDialog(state: MyHomeState, onAction: (MyHomeAction) -> Unit) {
    val picker = rememberImagePicker { onAction(MyHomeAction.LabelPhotoPicked(it)) }
    val preview = state.labelPreview
    AlertDialog(
        onDismissRequest = { onAction(MyHomeAction.CloseAdd) },
        title = { Text(if (preview == null) "Add from label" else "Check the details") },
        text = {
            if (preview == null) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Snap the appliance nameplate, or type what the label says.", style = MaterialTheme.typography.bodyMedium)
                    if (picker.isSupported) {
                        OutlinedButton(onClick = picker.launch, modifier = Modifier.fillMaxWidth()) {
                            Text(if (state.labelPhoto != null) "✓ Label photo selected" else "📷 Pick label photo")
                        }
                    }
                    OutlinedTextField(
                        value = state.labelText,
                        onValueChange = { onAction(MyHomeAction.LabelTextChanged(it)) },
                        label = { Text(if (state.labelPhoto != null) "Optional note" else "Label text") },
                        placeholder = { Text("e.g. Samsung RT38 refrigerator 2019 115V") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (state.busy) Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.size(8.dp))
                        Text("Reading label…")
                    }
                    state.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            } else {
                LabelReview(preview, onSave = { onAction(MyHomeAction.SaveLabel(it)) })
            }
        },
        confirmButton = {
            if (preview == null) TextButton(
                onClick = { onAction(MyHomeAction.ReadLabel) },
                enabled = !state.busy && (state.labelPhoto != null || state.labelText.isNotBlank()),
            ) { Text("Read label") }
        },
        dismissButton = { TextButton(onClick = { onAction(MyHomeAction.CloseAdd) }) { Text("Cancel") } },
    )
}

@Composable
private fun LabelReview(preview: LabelPreview, onSave: (LabelReading) -> Unit) {
    var name by remember(preview) { mutableStateOf(preview.reading.name) }
    var brand by remember(preview) { mutableStateOf(preview.reading.brand.orEmpty()) }
    var model by remember(preview) { mutableStateOf(preview.reading.model.orEmpty()) }
    var year by remember(preview) { mutableStateOf(preview.reading.manufactureYear?.toString().orEmpty()) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SourceBadge(preview.source)
        OutlinedTextField(name, { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(brand, { brand = it }, label = { Text("Brand") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(model, { model = it }, label = { Text("Model") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(year, { year = it.filter(Char::isDigit).take(4) }, label = { Text("Year made") }, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = {
                onSave(
                    preview.reading.copy(
                        name = name.ifBlank { preview.reading.name },
                        brand = brand.ifBlank { null },
                        model = model.ifBlank { null },
                        manufactureYear = year.toIntOrNull(),
                    ),
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = HomeCareColors.Primary),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) { Text("Save item") }
    }
}

fun ItemCategory.emoji(): String = when (this) {
    ItemCategory.APPLIANCE -> "🧊"
    ItemCategory.PLUMBING -> "🚰"
    ItemCategory.ELECTRICAL -> "🔌"
    ItemCategory.HVAC -> "❄️"
    ItemCategory.STRUCTURE -> "🧱"
    ItemCategory.ROOF -> "🏠"
    ItemCategory.FURNITURE -> "🛋️"
    ItemCategory.VEHICLE -> "🚗"
    ItemCategory.GARDEN -> "🌿"
    ItemCategory.OTHER -> "📦"
}
