/*
 *
 *  *
 *  *  * Copyright (c) 2026
 *  *  *
 *  *  * Author: Athar Gul
 *  *  * GitHub: https://github.com/DevAtrii/Kmp-Starter-Template
 *  *  * YouTube: https://www.youtube.com/@devatrii/videos
 *  *  *
 *  *  * All rights reserved.
 *  *
 *  *
 *
 */

package com.homecare.app.feature_database

import androidx.room.ConstructedBy
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import kotlinx.coroutines.flow.Flow

/** A thing in the home (appliance, roof, water tank...). Text only: photos are never stored. */
@Entity(tableName = "items")
data class ItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val brand: String?,
    val model: String?,
    val category: String,
    val manufactureYear: Int?,
    val powerInfo: String?,
    val lastCondition: String,
    val createdAtMillis: Long,
)

/** A care task. intervalDays == 0 means one-time. Dates are epoch days (UTC). */
@Entity(tableName = "tasks", indices = [Index("itemId"), Index("nextDueEpochDay")])
data class TaskEntity(
    @PrimaryKey val id: String,
    val itemId: String?,
    val title: String,
    val intervalDays: Int,
    val diy: Boolean,
    val why: String,
    val nextDueEpochDay: Long,
    val lastDoneEpochDay: Long?,
    val completed: Boolean,
    val createdAtMillis: Long,
)

/** History of what happened to a care task (created / done / snoozed / removed). */
@Entity(tableName = "task_events", indices = [Index("taskId")])
data class TaskEventEntity(
    @PrimaryKey val id: String,
    val taskId: String,
    val itemId: String?,
    val type: String,
    val epochDay: Long,
    val title: String,
    val createdAtMillis: Long,
)

@Dao
interface TaskEventDao {
    @Query("SELECT * FROM task_events ORDER BY epochDay DESC, createdAtMillis DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<TaskEventEntity>>

    @Query("SELECT * FROM task_events ORDER BY epochDay DESC, createdAtMillis DESC")
    fun observeAll(): Flow<List<TaskEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: TaskEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(events: List<TaskEventEntity>)

    @Query("DELETE FROM task_events WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface ItemDao {
    @Query("SELECT * FROM items ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<ItemEntity>>

    @Query("SELECT * FROM items WHERE id = :id")
    suspend fun get(id: String): ItemEntity?

    @Query("SELECT * FROM items")
    suspend fun getAll(): List<ItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ItemEntity)

    @Query("DELETE FROM items WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE completed = 0 ORDER BY nextDueEpochDay ASC")
    fun observeOpen(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun get(id: String): TaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: TaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tasks: List<TaskEntity>)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM tasks WHERE itemId = :itemId")
    suspend fun deleteForItem(itemId: String)
}

@Database(
    entities = [ItemEntity::class, TaskEntity::class, TaskEventEntity::class],
    version = KmpStarterDatabase.DB_VERSION,
    exportSchema = false
)
@ConstructedBy(KmpStarterDatabaseConstructor::class)
abstract class KmpStarterDatabase : RoomDatabase() {
    companion object {
        const val DB_NAME = "home_care.db"
        const val DB_VERSION = 2
    }

    abstract fun itemDao(): ItemDao
    abstract fun taskDao(): TaskDao
    abstract fun taskEventDao(): TaskEventDao
}

@Suppress("NO_ACTUAL_FOR_EXPECT")
expect object KmpStarterDatabaseConstructor : RoomDatabaseConstructor<KmpStarterDatabase> {
    override fun initialize(): KmpStarterDatabase
}
