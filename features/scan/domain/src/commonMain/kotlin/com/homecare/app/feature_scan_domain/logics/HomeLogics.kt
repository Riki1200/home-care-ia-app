package com.homecare.app.feature_scan_domain.logics

import com.homecare.app.feature_scan_domain.model.CareTask
import com.homecare.app.feature_scan_domain.model.ChecklistItem
import com.homecare.app.feature_scan_domain.model.Priority
import com.homecare.app.feature_scan_domain.model.Season
import kotlinx.coroutines.flow.first
import com.homecare.app.feature_scan_domain.model.Diagnosis
import com.homecare.app.feature_scan_domain.model.HomeItem
import com.homecare.app.feature_scan_domain.model.ItemCategory
import com.homecare.app.feature_scan_domain.model.ItemCondition
import com.homecare.app.feature_scan_domain.model.LabelReading
import com.homecare.app.feature_scan_domain.model.PlannedTask
import com.homecare.app.feature_scan_domain.repository.HomeRepository
import com.homecare.app.feature_scan_domain.scheduling.TaskScheduler
import com.homecare.app.feature_scan_domain.model.CareAction
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import com.homecare.app.feature_scan_domain.model.TaskEvent
import com.homecare.app.feature_scan_domain.model.TaskEventType
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
internal fun newId(): String = Uuid.random().toString()

/** Inventory + task use cases. */
class HomeLogics(private val repository: HomeRepository) {

    val items get() = repository.items
    val openTasks get() = repository.openTasks

    suspend fun saveFromLabel(reading: LabelReading): HomeItem {
        val item = HomeItem(
            id = newId(),
            name = reading.name,
            brand = reading.brand,
            model = reading.model,
            category = reading.category,
            manufactureYear = reading.manufactureYear,
            powerInfo = reading.powerInfo,
            lastCondition = ItemCondition.UNKNOWN,
        )
        repository.saveItem(item)
        return item
    }

    suspend fun saveFromDiagnosis(diagnosis: Diagnosis): HomeItem {
        val item = HomeItem(
            id = newId(),
            name = diagnosis.item,
            brand = null,
            model = null,
            category = diagnosis.category,
            manufactureYear = null,
            powerInfo = null,
            lastCondition = diagnosis.condition,
        )
        repository.saveItem(item)
        return item
    }

    /** One-time task from a scan result ("Clean the AC filter" within N days). */
    suspend fun addTaskFromDiagnosis(diagnosis: Diagnosis, itemId: String? = null): CareTask {
        val today = TaskScheduler.today()
        val verb = when (diagnosis.action) {
            CareAction.MONITOR -> "Check"
            CareAction.CLEAN -> "Clean"
            CareAction.REPAIR -> "Repair"
            CareAction.REPLACE -> "Replace"
            CareAction.CALL_PRO -> "Call a pro for"
        }
        val task = CareTask(
            id = newId(),
            itemId = itemId,
            title = "$verb ${diagnosis.item.replaceFirstChar { it.lowercase() }}",
            intervalDays = 0,
            diy = diagnosis.diy,
            why = diagnosis.summary,
            nextDue = TaskScheduler.firstDue(today, 0, diagnosis.urgencyDays),
            lastDone = null,
            completed = false,
        )
        repository.saveTask(task)
        repository.addEvent(event(task, TaskEventType.CREATED, today))
        return task
    }

    /**
     * One-time task from a Season Mode checklist step, due by priority (high 3 days, medium 7,
     * low 14). Linked to the inventory item it mentions, so it appears under it in the care graph.
     */
    suspend fun addChecklistTask(step: ChecklistItem, season: Season): CareTask {
        val today = TaskScheduler.today()
        val itemId = step.itemRef?.let { ref -> matchItem(repository.items.first(), ref)?.id }
        val task = CareTask(
            id = newId(),
            itemId = itemId,
            title = step.title,
            intervalDays = 0,
            diy = true,
            why = "${season.title} preparation",
            nextDue = TaskScheduler.firstDue(today, 0, when (step.priority) {
                Priority.HIGH -> 3
                Priority.MEDIUM -> 7
                Priority.LOW -> 14
            }),
            lastDone = null,
            completed = false,
        )
        repository.saveTask(task)
        repository.addEvent(event(task, TaskEventType.CREATED, today))
        return task
    }

    /** The model writes item names loosely ("water tank" for "Water tank (cistern)"). */
    internal fun matchItem(items: List<HomeItem>, ref: String): HomeItem? {
        val r = ref.trim().lowercase()
        if (r.isEmpty()) return null
        return items.firstOrNull { it.name.lowercase() == r }
            ?: items.firstOrNull { val n = it.name.lowercase(); n.contains(r) || r.contains(n) }
            ?: items.firstOrNull { item -> item.name.lowercase().split(' ', '(', ')', '+').filter { it.length > 3 }.any { it in r } }
    }

    private fun event(task: CareTask, type: TaskEventType, date: LocalDate) =
        TaskEvent(newId(), task.id, task.itemId, type, date, task.title)

    suspend fun addPlannedTasks(itemId: String, planned: List<PlannedTask>) {
        val today = TaskScheduler.today()
        val tasks = planned.map { p ->
            CareTask(
                id = newId(),
                itemId = itemId,
                title = p.title,
                intervalDays = p.intervalDays,
                diy = p.diy,
                why = p.why,
                nextDue = TaskScheduler.firstDue(today, p.intervalDays),
                lastDone = null,
                completed = false,
            )
        }
        repository.saveTasks(tasks)
        repository.addEvents(tasks.map { event(it, TaskEventType.CREATED, today) })
    }

    val events get() = repository.events

    /** Returns the history event id so the action can be undone. */
    suspend fun markDone(taskId: String): String? {
        val task = repository.getTask(taskId) ?: return null
        val today = TaskScheduler.today()
        repository.saveTask(TaskScheduler.markDone(task, today))
        return event(task, TaskEventType.DONE, today).also { repository.addEvent(it) }.id
    }

    suspend fun snooze(taskId: String): String? {
        val task = repository.getTask(taskId) ?: return null
        val today = TaskScheduler.today()
        repository.saveTask(TaskScheduler.snooze(task, today))
        return event(task, TaskEventType.SNOOZED, today).also { repository.addEvent(it) }.id
    }

    suspend fun deleteTask(taskId: String): String? {
        val task = repository.getTask(taskId) ?: return null
        repository.deleteTask(taskId)
        return event(task, TaskEventType.REMOVED, TaskScheduler.today()).also { repository.addEvent(it) }.id
    }

    /** Puts a task back exactly as it was and drops the history entry (undo). */
    suspend fun restoreTask(task: CareTask, eventId: String?) {
        repository.saveTask(task)
        eventId?.let { repository.deleteEvent(it) }
    }
    suspend fun deleteItem(itemId: String) = repository.deleteItem(itemId)
    suspend fun getItem(itemId: String) = repository.getItem(itemId)

    /** Seeds a demo home for judges and the demo video. Idempotent by item name. */
    suspend fun loadDemoHome() {
        val existing = repository.allItems().map { it.name.lowercase() }.toSet()
        val today = TaskScheduler.today()
        var index = 0
        DemoHome.items(today.year).filter { it.first.name.lowercase() !in existing }.forEach { (item, planned) ->
            val withId = item.copy(id = newId())
            repository.saveItem(withId)
            // Varied due dates (overdue, today, soon, later) so the Tasks screen looks realistic.
            val tasks = planned.map { p ->
                val offset = DemoHome.dueOffsets[index++ % DemoHome.dueOffsets.size]
                CareTask(
                    id = newId(),
                    itemId = withId.id,
                    title = p.title,
                    intervalDays = p.intervalDays,
                    diy = p.diy,
                    why = p.why,
                    nextDue = today.plus(DatePeriod(days = offset)),
                    lastDone = null,
                    completed = false,
                )
            }
            repository.saveTasks(tasks)
            repository.addEvents(tasks.flatMap { DemoHome.history(it, today) { t, type, date -> event(t, type, date) } })
        }
    }
}

/** Demo inventory: AC unit, fridge, water heater, inverter + batteries, water tank, roof. */
internal object DemoHome {
    /** Realistic past history: created months ago, completed on schedule, one snooze. */
    fun history(
        task: CareTask,
        today: LocalDate,
        make: (CareTask, TaskEventType, LocalDate) -> TaskEvent,
    ): List<TaskEvent> {
        val interval = task.intervalDays.coerceAtLeast(30)
        val created = today.minus(DatePeriod(days = minOf(interval * 3, 300) + 10))
        val done = (1..3).map { k -> task.nextDue.minus(DatePeriod(days = interval * k)) }
            .filter { it > created && it <= today }
        val snoozed = done.firstOrNull()?.minus(DatePeriod(days = 5))?.takeIf { task.title.length % 2 == 0 && it > created }
        return listOf(make(task, TaskEventType.CREATED, created)) +
            done.map { make(task, TaskEventType.DONE, it) } +
            listOfNotNull(snoozed?.let { make(task, TaskEventType.SNOOZED, it) })
    }

    val dueOffsets = listOf(-3, 12, 60, 0, 25, 2, 90, -1, 30, 5, 45, 14, 1, 120, 7)

    private fun item(name: String, cat: ItemCategory, brand: String?, age: Int, year: Int, cond: ItemCondition, power: String?) =
        HomeItem("", name, brand, null, cat, year - age, power, cond)

    fun items(year: Int): List<Pair<HomeItem, List<PlannedTask>>> = listOf(
        item("Split AC unit (bedroom)", ItemCategory.HVAC, "Generic", 4, year, ItemCondition.DIRTY, "12,000 BTU, 220 V") to listOf(
            PlannedTask("Clean AC filter", 30, true, "Dirty filters waste energy and grow mold."),
            PlannedTask("Clear condensate drain", 90, true, "Prevents leaks and water damage."),
            PlannedTask("Professional AC service", 365, false, "Checks refrigerant and electrical parts."),
        ),
        item("Refrigerator", ItemCategory.APPLIANCE, null, 7, year, ItemCondition.WORN, "115 V") to listOf(
            PlannedTask("Vacuum condenser coils", 180, true, "Clean coils keep the fridge efficient."),
            PlannedTask("Check door gaskets", 90, true, "Leaky seals waste power during outages."),
        ),
        item("Electric water heater", ItemCategory.PLUMBING, null, 9, year, ItemCondition.WORN, "40 gal, 4500 W") to listOf(
            PlannedTask("Flush sediment from tank", 365, true, "Sediment shortens heater life."),
            PlannedTask("Test pressure relief valve", 180, false, "A stuck valve is a safety risk."),
        ),
        item("Inverter + batteries", ItemCategory.ELECTRICAL, null, 3, year, ItemCondition.GOOD, "3 kW, 4x 12 V") to listOf(
            PlannedTask("Check battery terminals", 30, true, "Corrosion reduces backup time."),
            PlannedTask("Top up battery water", 60, true, "Flooded batteries need distilled water."),
            PlannedTask("Full discharge test", 180, false, "Confirms real backup capacity."),
        ),
        item("Water tank (cistern)", ItemCategory.PLUMBING, null, 10, year, ItemCondition.UNKNOWN, "1,000 L") to listOf(
            PlannedTask("Wash and disinfect tank", 180, false, "Keeps stored water safe to use."),
            PlannedTask("Inspect lid and overflow screen", 30, true, "Stops mosquitoes and debris."),
        ),
        item("Roof", ItemCategory.ROOF, null, 15, year, ItemCondition.WORN, null) to listOf(
            PlannedTask("Clean gutters and drains", 90, true, "Blocked drains cause leaks in heavy rain."),
            PlannedTask("Seal roof before rainy season", 365, false, "Prevents leaks and hurricane damage."),
        ),
    )
}
