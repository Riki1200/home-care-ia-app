package com.homecare.app.feature_scan_domain.scheduling

import com.homecare.app.feature_scan_domain.model.CareTask
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import kotlin.time.Clock

enum class DueStatus { OVERDUE, DUE_TODAY, DUE_SOON, UPCOMING }

/** Pure scheduling rules for recurring care tasks. */
object TaskScheduler {
    const val DUE_SOON_DAYS = 7
    const val DEFAULT_SNOOZE_DAYS = 7

    fun today(): LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault())

    /** First due date for a new task: one-time tasks use [urgencyDays], recurring tasks start soon. */
    fun firstDue(today: LocalDate, intervalDays: Int, urgencyDays: Int? = null): LocalDate {
        val offset = urgencyDays ?: minOf(intervalDays, 7)
        return today.plus(DatePeriod(days = offset.coerceAtLeast(0)))
    }

    /** Marks done: recurring tasks roll over from today; one-time tasks complete. */
    fun markDone(task: CareTask, today: LocalDate): CareTask =
        if (task.intervalDays <= 0) task.copy(lastDone = today, completed = true)
        else task.copy(lastDone = today, nextDue = today.plus(DatePeriod(days = task.intervalDays)))

    fun snooze(task: CareTask, today: LocalDate, days: Int = DEFAULT_SNOOZE_DAYS): CareTask {
        val base = if (task.nextDue < today) today else task.nextDue
        return task.copy(nextDue = base.plus(DatePeriod(days = days)))
    }

    fun status(task: CareTask, today: LocalDate): DueStatus {
        val days = today.daysUntil(task.nextDue)
        return when {
            days < 0 -> DueStatus.OVERDUE
            days == 0 -> DueStatus.DUE_TODAY
            days <= DUE_SOON_DAYS -> DueStatus.DUE_SOON
            else -> DueStatus.UPCOMING
        }
    }

    fun dueLabel(task: CareTask, today: LocalDate): String {
        val days = today.daysUntil(task.nextDue)
        return when {
            days < -1 -> "Overdue by ${-days} days"
            days == -1 -> "Overdue by 1 day"
            days == 0 -> "Due today"
            days == 1 -> "Due tomorrow"
            else -> "Due in $days days"
        }
    }

    fun intervalLabel(intervalDays: Int): String = when {
        intervalDays <= 0 -> "One-time"
        intervalDays == 1 -> "Daily"
        intervalDays == 7 -> "Weekly"
        intervalDays % 365 == 0 -> if (intervalDays == 365) "Yearly" else "Every ${intervalDays / 365} years"
        intervalDays % 30 == 0 -> if (intervalDays == 30) "Monthly" else "Every ${intervalDays / 30} months"
        else -> "Every $intervalDays days"
    }
}
