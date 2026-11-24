package com.homecare.app.feature_scan_presentation.tasks

import androidx.lifecycle.viewModelScope
import com.homecare.app.feature_scan_domain.logics.HomeLogics
import com.homecare.app.feature_scan_domain.model.CareTask
import com.homecare.app.feature_scan_domain.scheduling.DueStatus
import com.homecare.app.feature_scan_domain.scheduling.TaskScheduler
import com.homecare.app.ui_utils.viewmodels.MviViewModel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TaskRow(
    val task: CareTask,
    val itemName: String?,
    val status: DueStatus,
    val dueLabel: String,
    val intervalLabel: String,
)

data class TasksState(
    val rows: List<TaskRow> = emptyList(),
    val loaded: Boolean = false,
)

sealed class TasksAction {
    data class Done(val id: String) : TasksAction()
    data class Snooze(val id: String) : TasksAction()
    data class Delete(val id: String) : TasksAction()
    data object LoadDemoHome : TasksAction()
}

sealed class TasksEvent

class TasksViewModel(private val homeLogics: HomeLogics) : MviViewModel<TasksState, TasksAction, TasksEvent>() {
    override val initialState get() = TasksState()

    override fun onStateStart() {
        viewModelScope.launch {
            combine(homeLogics.openTasks, homeLogics.items) { tasks, items ->
                val names = items.associate { it.id to it.name }
                val today = TaskScheduler.today()
                tasks.map { t ->
                    TaskRow(
                        task = t,
                        itemName = t.itemId?.let(names::get),
                        status = TaskScheduler.status(t, today),
                        dueLabel = TaskScheduler.dueLabel(t, today),
                        intervalLabel = TaskScheduler.intervalLabel(t.intervalDays),
                    )
                }
            }.collect { rows -> _state.update { it.copy(rows = rows, loaded = true) } }
        }
    }

    override fun onAction(action: TasksAction) {
        viewModelScope.launch {
            when (action) {
                is TasksAction.Done -> homeLogics.markDone(action.id)
                is TasksAction.Snooze -> homeLogics.snooze(action.id)
                is TasksAction.Delete -> homeLogics.deleteTask(action.id)
                TasksAction.LoadDemoHome -> homeLogics.loadDemoHome()
            }
        }
    }
}
