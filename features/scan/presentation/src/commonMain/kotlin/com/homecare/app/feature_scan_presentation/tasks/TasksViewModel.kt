package com.homecare.app.feature_scan_presentation.tasks

import androidx.lifecycle.viewModelScope
import com.homecare.app.feature_scan_domain.logics.HomeLogics
import com.homecare.app.feature_scan_domain.model.CareTask
import com.homecare.app.feature_scan_domain.scheduling.DueStatus
import com.homecare.app.feature_scan_domain.scheduling.TaskScheduler
import com.homecare.app.ui_utils.viewmodels.MviViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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

data class UndoInfo(val message: String, val previous: CareTask)

data class TasksState(
    val rows: List<TaskRow> = emptyList(),
    val loaded: Boolean = false,
    val undo: UndoInfo? = null,
) {
    val overdue get() = rows.count { it.status == DueStatus.OVERDUE }
    val thisWeek get() = rows.count { it.status == DueStatus.DUE_TODAY || it.status == DueStatus.DUE_SOON }

    /** Share of open tasks that are not overdue (0..1). */
    val onTrack get() = if (rows.isEmpty()) 1f else 1f - overdue.toFloat() / rows.size
}

sealed class TasksAction {
    data class Done(val id: String) : TasksAction()
    data class Snooze(val id: String) : TasksAction()
    data class Delete(val id: String) : TasksAction()
    data object LoadDemoHome : TasksAction()
    data object Undo : TasksAction()
    data object DismissUndo : TasksAction()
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

    private var undoJob: Job? = null

    override fun onAction(action: TasksAction) {
        viewModelScope.launch {
            when (action) {
                is TasksAction.Done -> withUndo(action.id, "Marked done") { homeLogics.markDone(action.id) }
                is TasksAction.Snooze -> withUndo(action.id, "Snoozed for 7 days") { homeLogics.snooze(action.id) }
                is TasksAction.Delete -> withUndo(action.id, "Task removed") { homeLogics.deleteTask(action.id) }
                TasksAction.LoadDemoHome -> homeLogics.loadDemoHome()
                TasksAction.Undo -> {
                    _state.value.undo?.let { homeLogics.restoreTask(it.previous) }
                    _state.update { it.copy(undo = null) }
                }
                TasksAction.DismissUndo -> _state.update { it.copy(undo = null) }
            }
        }
    }

    private suspend fun withUndo(taskId: String, message: String, block: suspend () -> Unit) {
        val previous = _state.value.rows.firstOrNull { it.task.id == taskId }?.task ?: return
        block()
        _state.update { it.copy(undo = UndoInfo(message, previous)) }
        undoJob?.cancel()
        undoJob = viewModelScope.launch {
            delay(5000)
            _state.update { it.copy(undo = null) }
        }
    }
}
