package com.homecare.app.feature_scan_data.repository

import com.homecare.app.feature_database.ItemEntity
import com.homecare.app.feature_database.KmpStarterDatabase
import com.homecare.app.feature_database.TaskEntity
import com.homecare.app.feature_database.TaskEventEntity
import com.homecare.app.feature_scan_domain.model.TaskEvent
import com.homecare.app.feature_scan_domain.model.TaskEventType
import com.homecare.app.feature_scan_domain.model.CareTask
import com.homecare.app.feature_scan_domain.model.HomeItem
import com.homecare.app.feature_scan_domain.model.ItemCategory
import com.homecare.app.feature_scan_domain.model.ItemCondition
import com.homecare.app.feature_scan_domain.model.wireOf
import com.homecare.app.feature_scan_domain.repository.HomeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlin.time.Clock

/** Room implementation: everything stays on the device and works offline. */
class RoomHomeRepository(database: KmpStarterDatabase) : HomeRepository {
    private val itemDao = database.itemDao()
    private val taskDao = database.taskDao()
    private val eventDao = database.taskEventDao()

    override val items: Flow<List<HomeItem>> = itemDao.observeAll().map { list -> list.map { it.toDomain() } }
    override val openTasks: Flow<List<CareTask>> = taskDao.observeOpen().map { list -> list.map { it.toDomain() } }

    override suspend fun getItem(id: String) = itemDao.get(id)?.toDomain()
    override suspend fun allItems() = itemDao.getAll().map { it.toDomain() }
    override suspend fun saveItem(item: HomeItem) = itemDao.upsert(item.toEntity(now()))
    override suspend fun deleteItem(id: String) {
        taskDao.deleteForItem(id)
        itemDao.delete(id)
    }

    override suspend fun getTask(id: String) = taskDao.get(id)?.toDomain()
    override suspend fun saveTask(task: CareTask) = taskDao.upsert(task.toEntity(now()))
    override suspend fun saveTasks(tasks: List<CareTask>) = taskDao.upsertAll(tasks.map { it.toEntity(now()) })
    override suspend fun deleteTask(id: String) = taskDao.delete(id)

    override val events: Flow<List<TaskEvent>> = eventDao.observeAll().map { list -> list.map { it.toDomain() } }
    override suspend fun addEvent(event: TaskEvent) = eventDao.insert(event.toEntity(now()))
    override suspend fun addEvents(events: List<TaskEvent>) = eventDao.insertAll(events.map { it.toEntity(now()) })
    override suspend fun deleteEvent(id: String) = eventDao.delete(id)

    private fun now() = Clock.System.now().toEpochMilliseconds()
}

private fun ItemEntity.toDomain() = HomeItem(
    id = id,
    name = name,
    brand = brand,
    model = model,
    category = wireOf(category, ItemCategory.OTHER),
    manufactureYear = manufactureYear,
    powerInfo = powerInfo,
    lastCondition = wireOf(lastCondition, ItemCondition.UNKNOWN),
)

private fun HomeItem.toEntity(now: Long) = ItemEntity(
    id = id,
    name = name,
    brand = brand,
    model = model,
    category = category.wire,
    manufactureYear = manufactureYear,
    powerInfo = powerInfo,
    lastCondition = lastCondition.wire,
    createdAtMillis = now,
)

private fun TaskEntity.toDomain() = CareTask(
    id = id,
    itemId = itemId,
    title = title,
    intervalDays = intervalDays,
    diy = diy,
    why = why,
    nextDue = LocalDate.fromEpochDays(nextDueEpochDay.toInt()),
    lastDone = lastDoneEpochDay?.let { LocalDate.fromEpochDays(it.toInt()) },
    completed = completed,
)

private fun CareTask.toEntity(now: Long) = TaskEntity(
    id = id,
    itemId = itemId,
    title = title,
    intervalDays = intervalDays,
    diy = diy,
    why = why,
    nextDueEpochDay = nextDue.toEpochDays().toLong(),
    lastDoneEpochDay = lastDone?.toEpochDays()?.toLong(),
    completed = completed,
    createdAtMillis = now,
)

private fun TaskEventEntity.toDomain() = TaskEvent(
    id = id,
    taskId = taskId,
    itemId = itemId,
    type = runCatching { TaskEventType.valueOf(type) }.getOrDefault(TaskEventType.CREATED),
    date = LocalDate.fromEpochDays(epochDay.toInt()),
    title = title,
)

private fun TaskEvent.toEntity(now: Long) = TaskEventEntity(
    id = id,
    taskId = taskId,
    itemId = itemId,
    type = type.name,
    epochDay = date.toEpochDays().toLong(),
    title = title,
    createdAtMillis = now,
)
