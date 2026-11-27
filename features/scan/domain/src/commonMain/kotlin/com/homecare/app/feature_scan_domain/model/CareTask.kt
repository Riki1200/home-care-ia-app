package com.homecare.app.feature_scan_domain.model

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

data class CareTask(
    val id: String,
    val itemId: String?,
    val title: String,
    /** 0 = one-time task. */
    val intervalDays: Int,
    val diy: Boolean,
    val why: String,
    val nextDue: LocalDate,
    val lastDone: LocalDate?,
    val completed: Boolean,
)

/** A task suggested by the AI maintenance plan, before it is saved. */
@Serializable
data class PlannedTask(
    val title: String,
    val intervalDays: Int,
    val diy: Boolean,
    val why: String,
)
