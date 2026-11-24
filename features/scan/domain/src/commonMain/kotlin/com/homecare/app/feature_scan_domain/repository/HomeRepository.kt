package com.homecare.app.feature_scan_domain.repository

import com.homecare.app.feature_scan_domain.model.CareTask
import com.homecare.app.feature_scan_domain.model.HomeItem
import kotlinx.coroutines.flow.Flow

/** Local-first storage for the home inventory and care tasks (text only, never photos). */
interface HomeRepository {
    val items: Flow<List<HomeItem>>
    val openTasks: Flow<List<CareTask>>

    suspend fun getItem(id: String): HomeItem?
    suspend fun allItems(): List<HomeItem>
    suspend fun saveItem(item: HomeItem)
    suspend fun deleteItem(id: String)

    suspend fun getTask(id: String): CareTask?
    suspend fun saveTask(task: CareTask)
    suspend fun saveTasks(tasks: List<CareTask>)
    suspend fun deleteTask(id: String)
}
