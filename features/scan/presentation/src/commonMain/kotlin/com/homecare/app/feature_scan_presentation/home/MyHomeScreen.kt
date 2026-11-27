package com.homecare.app.feature_scan_presentation.home

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.homecare.app.feature_scan_domain.model.HomeItem
import com.homecare.app.feature_scan_domain.model.ItemCondition
import com.homecare.app.feature_scan_domain.model.LabelReading
import com.homecare.app.feature_scan_domain.scheduling.TaskScheduler
import com.homecare.app.feature_scan_presentation.components.Banner
import com.homecare.app.feature_scan_presentation.components.ConsentDialog
import com.homecare.app.feature_scan_presentation.components.EmptyState
import com.homecare.app.feature_scan_presentation.components.PrimaryButton
import com.homecare.app.feature_scan_presentation.components.QuietButton
import com.homecare.app.feature_scan_presentation.components.SecondaryButton
import com.homecare.app.feature_scan_presentation.components.Section
import com.homecare.app.feature_scan_presentation.components.SectionDivider
import com.homecare.app.feature_scan_presentation.components.SourceLabel
import com.homecare.app.feature_scan_presentation.components.Spacing
import com.homecare.app.feature_scan_presentation.components.StatusChip
import com.homecare.app.feature_scan_presentation.components.Tone
import com.homecare.app.feature_scan_presentation.components.label
import com.homecare.app.feature_scan_presentation.picker.rememberImagePicker
import org.koin.compose.viewmodel.koinViewModel
import org.koin.compose.koinInject
import com.homecare.app.feature_scan_presentation.repair.RepairSession
import com.homecare.app.feature_scan_domain.model.RepairSubject

/**
 * @param addItemRequests incremented by the navigation bar's "Add" button.
 */
@Composable
fun MyHomeScreen(
    contentPadding: PaddingValues = PaddingValues(),
    addItemRequests: Int = 0,
    viewModel: MyHomeViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val onAction = viewModel::onAction
    val currentYear = remember { TaskScheduler.today().year }
    val repair = koinInject<RepairSession>()

    LaunchedEffect(addItemRequests) { if (addItemRequests > 0) onAction(MyHomeAction.OpenAdd) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = Spacing.screen, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.section),
    ) {
        state.message?.let { msg ->
            Banner(text = msg, tone = Tone.Brand) { QuietButton("Dismiss", { onAction(MyHomeAction.DismissMessage) }) }
        }

        if (state.loaded && state.items.isEmpty()) {
            EmptyState(
                title = "No items yet",
                body = "Add appliances and parts of your home by reading their label, or load a sample home to explore.",
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SecondaryButton("Load sample home", { onAction(MyHomeAction.LoadDemoHome) })
                    PrimaryButton("Add item", { onAction(MyHomeAction.OpenAdd) })
                }
            }
        }

        if (state.items.isNotEmpty()) {
            Section(
                modifier = Modifier.animateContentSize(),
                title = "Inventory",
                footer = "${state.items.size} items. Generate a maintenance plan to add recurring tasks.",
            ) {
                state.items.forEachIndexed { index, item ->
                    if (index > 0) SectionDivider()
                    ItemRow(
                        item = item,
                        currentYear = currentYear,
                        planning = state.busyItemId == item.id,
                        onPlan = { onAction(MyHomeAction.GeneratePlan(item)) },
                        onRepair = { repair.open(RepairSubject.from(item, currentYear)) },
                        onDelete = { onAction(MyHomeAction.DeleteItem(item.id)) },
                    )
                }
            }
            QuietButton("Load sample home", { onAction(MyHomeAction.LoadDemoHome) })
        }
    }

    if (state.showAddSheet) AddItemDialog(state, onAction)
    state.planPreview?.let { preview -> PlanDialog(preview, onAction) }
    state.consent?.let {
        ConsentDialog(
            verdict = it,
            onSend = { text -> onAction(MyHomeAction.ConsentSend(text)) },
            onKeepOnDevice = { onAction(MyHomeAction.ConsentKeepOnDevice) },
        )
    }
}

@Composable
private fun ItemRow(
    item: HomeItem,
    currentYear: Int,
    planning: Boolean,
    onPlan: () -> Unit,
    onRepair: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                val details = listOfNotNull(
                    item.category.label().takeUnless { it.equals(item.name, ignoreCase = true) },
                    item.brand,
                    item.model,
                    item.ageYears(currentYear)?.let { "$it years old" },
                    item.powerInfo,
                ).joinToString(" · ")
                Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            StatusChip(item.lastCondition.wire.replaceFirstChar { it.uppercase() }, item.lastCondition.tone())
        }
        // Wraps on narrow screens instead of cutting off the last action.
        FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
            QuietButton(if (planning) "Planning" else "Care plan", onPlan, enabled = !planning)
            if (planning) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
            QuietButton("Repair or replace?", onRepair)
            QuietButton("Remove", onDelete, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun ItemCondition.tone(): Tone = when (this) {
    ItemCondition.GOOD -> Tone.Positive
    ItemCondition.WORN, ItemCondition.DIRTY -> Tone.Caution
    ItemCondition.DAMAGED -> Tone.Warning
    ItemCondition.FAILING -> Tone.Critical
    ItemCondition.UNKNOWN -> Tone.Neutral
}

@Composable
private fun PlanDialog(preview: PlanPreview, onAction: (MyHomeAction) -> Unit) {
    // All suggested tasks start selected; tap to include or exclude. Kept in the session.
    val selected = preview.selected
    AlertDialog(
        onDismissRequest = { onAction(MyHomeAction.DiscardPlan) },
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Maintenance plan", modifier = Modifier.weight(1f))
                SourceLabel(preview.source)
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Choose the tasks to schedule.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                preview.tasks.forEachIndexed { i, t ->
                    val checked = i in selected
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .toggleable(value = checked, role = Role.Checkbox) { onAction(MyHomeAction.TogglePlanTask(i)) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Checkbox(checked = checked, onCheckedChange = null)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(t.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${TaskScheduler.intervalLabel(t.intervalDays)} · ${if (t.diy) "DIY" else "Professional"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            if (t.why.isNotBlank()) Text(t.why, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onAction(MyHomeAction.AcceptPlan) },
                enabled = selected.isNotEmpty(),
            ) { Text(if (selected.size == 1) "Add 1 task" else "Add ${selected.size} tasks") }
        },
        dismissButton = { TextButton(onClick = { onAction(MyHomeAction.DiscardPlan) }) { Text("Discard") } },
    )
}

@Composable
private fun AddItemDialog(state: MyHomeState, onAction: (MyHomeAction) -> Unit) {
    val picker = rememberImagePicker { onAction(MyHomeAction.LabelPhotoPicked(it)) }
    val preview = state.labelPreview
    AlertDialog(
        onDismissRequest = { onAction(MyHomeAction.CloseAdd) },
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (preview == null) "Add from label" else "Review details", modifier = Modifier.weight(1f))
                preview?.let { SourceLabel(it.source) }
            }
        },
        text = {
            if (preview == null) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Photograph the nameplate or type what the label says. Brand, model, year and power are extracted automatically.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (picker.isSupported) {
                        SecondaryButton(
                            if (state.labelPhoto != null) "Label photo selected" else "Choose label photo",
                            picker.launch,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OutlinedTextField(
                        value = state.labelText,
                        onValueChange = { onAction(MyHomeAction.LabelTextChanged(it)) },
                        label = { Text(if (state.labelPhoto != null) "Note (optional)" else "Label text") },
                        placeholder = { Text("Samsung RT38 refrigerator, 2019, 115 V") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (state.busy) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Reading label", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    state.message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                }
            } else {
                LabelReview(preview, onEdit = { onAction(MyHomeAction.EditLabel(it)) }, onSave = { onAction(MyHomeAction.SaveLabel(it)) })
            }
        },
        confirmButton = {
            if (preview == null) {
                TextButton(
                    onClick = { onAction(MyHomeAction.ReadLabel) },
                    enabled = !state.busy && (state.labelPhoto != null || state.labelText.isNotBlank()),
                ) { Text("Read label") }
            }
        },
        dismissButton = { TextButton(onClick = { onAction(MyHomeAction.CloseAdd) }) { Text("Cancel") } },
    )
}

@Composable
private fun LabelReview(preview: LabelPreview, onEdit: (LabelReading) -> Unit, onSave: (LabelReading) -> Unit) {
    // Edits are kept in the session so they survive leaving the screen. The name field may be
    // blank while editing; the AI's name is used if it is left empty.
    val r = preview.reading
    var name by remember { mutableStateOf(r.name) }
    val brand = r.brand.orEmpty()
    val model = r.model.orEmpty()
    val year = r.manufactureYear?.toString().orEmpty()
    val field: @Composable (String, String, (String) -> Unit) -> Unit = { label, value, onChange ->
        OutlinedTextField(value, onChange, label = { Text(label) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        field("Name", name) { name = it; if (it.isNotBlank()) onEdit(r.copy(name = it)) }
        field("Brand", brand) { onEdit(r.copy(brand = it.ifEmpty { null })) }
        field("Model", model) { onEdit(r.copy(model = it.ifEmpty { null })) }
        field("Year made", year) { onEdit(r.copy(manufactureYear = it.filter(Char::isDigit).take(4).toIntOrNull())) }
        Spacer(Modifier.height(4.dp))
        PrimaryButton(
            text = "Save item",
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
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
