package com.homecare.app.feature_scan_presentation.tasks

import androidx.lifecycle.viewModelScope
import com.homecare.app.feature_scan_domain.logics.HomeLogics
import com.homecare.app.feature_scan_domain.model.CareTask
import com.homecare.app.feature_scan_domain.model.HomeItem
import com.homecare.app.feature_scan_domain.model.TaskEvent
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

data class UndoInfo(val message: String, val previous: CareTask, val eventId: String?)

enum class TasksView { GRAPH, LIST }

/** What is selected in the care graph. */
sealed interface GraphSelection {
    data class Item(val itemId: String) : GraphSelection
    data class Task(val taskId: String) : GraphSelection
}

data class TasksState(
    val rows: List<TaskRow> = emptyList(),
    val items: List<HomeItem> = emptyList(),
    val events: List<TaskEvent> = emptyList(),
    val loaded: Boolean = false,
    val undo: UndoInfo? = null,
    val view: TasksView = TasksView.GRAPH,
    val selection: GraphSelection? = null,
) {
    val overdue get() = rows.count { it.status == DueStatus.OVERDUE }
    val thisWeek get() = rows.count { it.status == DueStatus.DUE_TODAY || it.status == DueStatus.DUE_SOON }

    /** Share of open tasks that are not overdue (0..1). */
    val onTrack get() = if (rows.isEmpty()) 1f else 1f - overdue.toFloat() / rows.size

    val doneLast30Days: Int
        get() {
            val today = TaskScheduler.today()
            return events.count {
                it.type == com.homecare.app.feature_scan_domain.model.TaskEventType.DONE &&
                    today.toEpochDays() - it.date.toEpochDays() in 0..30
            }
        }
}

sealed class TasksAction {
    data class Done(val id: String) : TasksAction()
    data class Snooze(val id: String) : TasksAction()
    data class Delete(val id: String) : TasksAction()
    data object LoadDemoHome : TasksAction()
    data object Undo : TasksAction()
    data object DismissUndo : TasksAction()
    data class SetView(val view: TasksView) : TasksAction()
    data class Select(val selection: GraphSelection?) : TasksAction()
}

sealed class TasksEvent

class TasksViewModel(private val homeLogics: HomeLogics) : MviViewModel<TasksState, TasksAction, TasksEvent>() {
    override val initialState get() = TasksState()

    override fun onStateStart() {
        viewModelScope.launch {
            combine(homeLogics.openTasks, homeLogics.items, homeLogics.events) { tasks, items, events ->
                val names = items.associate { it.id to it.name }
                val today = TaskScheduler.today()
                val rows = tasks.map { t ->
                    TaskRow(
                        task = t,
                        itemName = t.itemId?.let(names::get),
                        status = TaskScheduler.status(t, today),
                        dueLabel = TaskScheduler.dueLabel(t, today),
                        intervalLabel = TaskScheduler.intervalLabel(t.intervalDays),
                    )
                }
                Triple(rows, items, events)
            }.collect { (rows, items, events) ->
                _state.update { it.copy(rows = rows, items = items, events = events, loaded = true) }
            }
        }
    }

    private var undoJob: Job? = null

    override fun onAction(action: TasksAction) {
        when (action) {
            is TasksAction.SetView -> _state.update { it.copy(view = action.view) }
            is TasksAction.Select -> _state.update { it.copy(selection = action.selection) }
            else -> viewModelScope.launch {
                when (action) {
                    is TasksAction.Done -> withUndo(action.id, "Marked done") { homeLogics.markDone(action.id) }
                    is TasksAction.Snooze -> withUndo(action.id, "Snoozed for 7 days") { homeLogics.snooze(action.id) }
                    is TasksAction.Delete -> {
                        withUndo(action.id, "Task removed") { homeLogics.deleteTask(action.id) }
                        _state.update { it.copy(selection = null) }
                    }
                    TasksAction.LoadDemoHome -> homeLogics.loadDemoHome()
                    TasksAction.Undo -> {
                        _state.value.undo?.let { homeLogics.restoreTask(it.previous, it.eventId) }
                        _state.update { it.copy(undo = null) }
                    }
                    TasksAction.DismissUndo -> _state.update { it.copy(undo = null) }
                    else -> Unit
                }
            }
        }
    }

    private suspend fun withUndo(taskId: String, message: String, block: suspend () -> String?) {
        val previous = _state.value.rows.firstOrNull { it.task.id == taskId }?.task ?: return
        val eventId = block()
        _state.update { it.copy(undo = UndoInfo(message, previous, eventId)) }
        undoJob?.cancel()
        undoJob = viewModelScope.launch {
            delay(5000)
            _state.update { it.copy(undo = null) }
        }
    }
}
