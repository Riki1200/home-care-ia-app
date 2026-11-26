package com.homecare.app.feature_scan_presentation.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.homecare.app.feature_scan_domain.model.TaskEvent
import com.homecare.app.feature_scan_domain.model.TaskEventType
import com.homecare.app.feature_scan_domain.scheduling.TaskScheduler
import com.homecare.app.feature_scan_presentation.components.Tone
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

/** Vertical timeline: connected dots, one per event, newest first. */
@Composable
fun HistoryTimeline(events: List<TaskEvent>, showTaskTitle: Boolean, modifier: Modifier = Modifier) {
    val today = TaskScheduler.today()
    Column(modifier) {
        events.forEachIndexed { index, e ->
            val tone = e.type.tone()
            Row(Modifier.height(IntrinsicSize.Min)) {
                // Rail: dot + connector to the next event.
                Box(Modifier.width(20.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                    if (index < events.lastIndex) {
                        Box(
                            Modifier
                                .padding(top = 14.dp)
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.outlineVariant),
                        )
                    }
                    Box(Modifier.padding(top = 4.dp).size(10.dp).background(tone.color, CircleShape))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f).padding(bottom = 14.dp)) {
                    Text(
                        if (showTaskTitle) "${e.type.label()} · ${e.title}" else e.type.label(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "${formatDate(e.date)} · ${relative(today, e.date)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

fun TaskEventType.label(): String = when (this) {
    TaskEventType.CREATED -> "Scheduled"
    TaskEventType.DONE -> "Completed"
    TaskEventType.SNOOZED -> "Snoozed"
    TaskEventType.REMOVED -> "Removed"
}

fun TaskEventType.tone(): Tone = when (this) {
    TaskEventType.CREATED -> Tone.Brand
    TaskEventType.DONE -> Tone.Positive
    TaskEventType.SNOOZED -> Tone.Caution
    TaskEventType.REMOVED -> Tone.Neutral
}

private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

fun formatDate(date: LocalDate): String = "${MONTHS[date.month.ordinal]} ${date.day}, ${date.year}"

private fun relative(today: LocalDate, date: LocalDate): String {
    val days = date.daysUntil(today)
    return when {
        days <= 0 -> "today"
        days == 1 -> "yesterday"
        days < 30 -> "$days days ago"
        days < 60 -> "1 month ago"
        days < 365 -> "${days / 30} months ago"
        days < 730 -> "1 year ago"
        else -> "${days / 365} years ago"
    }
}
