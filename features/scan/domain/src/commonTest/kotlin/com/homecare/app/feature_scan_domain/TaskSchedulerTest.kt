package com.homecare.app.feature_scan_domain

import com.homecare.app.feature_scan_domain.model.CareTask
import com.homecare.app.feature_scan_domain.scheduling.DueStatus
import com.homecare.app.feature_scan_domain.scheduling.TaskScheduler
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TaskSchedulerTest {
    private val today = LocalDate(2026, 11, 24)
    private fun task(interval: Int, due: LocalDate) =
        CareTask("t", null, "Clean filter", interval, true, "", due, null, false)

    @Test
    fun recurringTaskRollsOverFromToday() {
        val done = TaskScheduler.markDone(task(30, LocalDate(2026, 11, 1)), today)
        assertEquals(LocalDate(2026, 12, 24), done.nextDue)
        assertEquals(today, done.lastDone)
        assertEquals(false, done.completed)
    }

    @Test
    fun oneTimeTaskCompletes() {
        assertTrue(TaskScheduler.markDone(task(0, today), today).completed)
    }

    @Test
    fun snoozeOverdueStartsFromToday() {
        assertEquals(LocalDate(2026, 12, 1), TaskScheduler.snooze(task(30, LocalDate(2026, 11, 1)), today).nextDue)
    }

    @Test
    fun status() {
        assertEquals(DueStatus.OVERDUE, TaskScheduler.status(task(30, LocalDate(2026, 11, 20)), today))
        assertEquals(DueStatus.DUE_TODAY, TaskScheduler.status(task(30, today), today))
        assertEquals(DueStatus.DUE_SOON, TaskScheduler.status(task(30, LocalDate(2026, 11, 30)), today))
        assertEquals(DueStatus.UPCOMING, TaskScheduler.status(task(30, LocalDate(2027, 1, 1)), today))
    }

    @Test
    fun intervalLabels() {
        assertEquals("Monthly", TaskScheduler.intervalLabel(30))
        assertEquals("Every 3 months", TaskScheduler.intervalLabel(90))
        assertEquals("Yearly", TaskScheduler.intervalLabel(365))
        assertEquals("One-time", TaskScheduler.intervalLabel(0))
    }
}
