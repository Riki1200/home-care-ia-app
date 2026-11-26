package com.homecare.app.feature_scan_domain.logics

import com.homecare.app.feature_scan_domain.model.CareTask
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
import kotlinx.datetime.plus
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
        return task
    }

    suspend fun addPlannedTasks(itemId: String, planned: List<PlannedTask>) {
        val today = TaskScheduler.today()
        repository.saveTasks(planned.map { p ->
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
        })
    }

    suspend fun markDone(taskId: String) {
        val task = repository.getTask(taskId) ?: return
        repository.saveTask(TaskScheduler.markDone(task, TaskScheduler.today()))
    }

    suspend fun snooze(taskId: String) {
        val task = repository.getTask(taskId) ?: return
        repository.saveTask(TaskScheduler.snooze(task, TaskScheduler.today()))
    }

    suspend fun deleteTask(taskId: String) = repository.deleteTask(taskId)

    /** Puts a task back exactly as it was (undo). */
    suspend fun restoreTask(task: CareTask) = repository.saveTask(task)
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
            repository.saveTasks(planned.map { p ->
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
            })
        }
    }
}

/** Demo inventory: AC unit, fridge, water heater, inverter + batteries, water tank, roof. */
internal object DemoHome {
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
