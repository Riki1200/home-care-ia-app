package com.homecare.app.feature_scan_domain.model

import kotlinx.datetime.LocalDate

enum class TaskEventType { CREATED, DONE, SNOOZED, REMOVED }

/** One entry in a task's history. Kept even after the task is removed. */
data class TaskEvent(
    val id: String,
    val taskId: String,
    val itemId: String?,
    val type: TaskEventType,
    val date: LocalDate,
    val title: String,
)
