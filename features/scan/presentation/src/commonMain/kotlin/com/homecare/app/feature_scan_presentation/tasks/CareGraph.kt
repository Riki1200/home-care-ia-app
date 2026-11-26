package com.homecare.app.feature_scan_presentation.tasks

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.homecare.app.feature_scan_domain.model.HomeItem
import com.homecare.app.feature_scan_domain.scheduling.DueStatus
import com.homecare.app.feature_scan_presentation.components.Tone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

fun DueStatus.tone(): Tone = when (this) {
    DueStatus.OVERDUE -> Tone.Critical
    DueStatus.DUE_TODAY -> Tone.Warning
    DueStatus.DUE_SOON -> Tone.Caution
    DueStatus.UPCOMING -> Tone.Positive
}

private class GraphNode(
    val selection: GraphSelection?,
    val parent: Offset?,
    val position: Offset,
    val radius: Float,
    val color: Color,
    val label: String?,
    val pulse: Boolean,
    val itemId: String?,
)

/**
 * Care graph: the home in the center, items on an inner ring and each item's tasks on an outer
 * ring, connected by edges. Task nodes are colored by due status; overdue ones pulse.
 * Tap a node to select it.
 */
@Composable
fun CareGraph(
    items: List<HomeItem>,
    rows: List<TaskRow>,
    selection: GraphSelection?,
    onSelect: (GraphSelection?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold)

    // Expand from the center when the graph appears or the data changes size.
    val appear = remember { Animatable(0f) }
    LaunchedEffect(items.size, rows.size) {
        appear.snapTo(0f)
        appear.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
    }
    val pulse by rememberInfiniteTransition().animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
    )

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .background(colors.surfaceContainerLowest, RoundedCornerShape(16.dp))
            .border(1.dp, colors.outlineVariant, RoundedCornerShape(16.dp))
            .semantics { contentDescription = "Care graph: ${items.size} items and ${rows.size} tasks. Tap a node for details." },
    ) {
        val size = with(density) { min(maxWidth.toPx(), maxHeight.toPx()) }
        val nodes = remember(items, rows, size, colors) { layout(items, rows, size, density.density, colors.primary, colors.outline) }

        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(nodes) {
                    detectTapGestures { tap ->
                        val hit = nodes
                            .filter { it.selection != null }
                            .minByOrNull { hypot(it.position.x - tap.x, it.position.y - tap.y) - it.radius }
                        val near = hit != null &&
                            hypot(hit.position.x - tap.x, hit.position.y - tap.y) <= hit.radius + 18.dp.toPx()
                        onSelect(if (near) hit!!.selection.takeUnless { it == selection } else null)
                    }
                },
        ) {
            val center = Offset(this.size.width / 2, this.size.height / 2)
            val t = appear.value
            fun pos(p: Offset) = center + (p - center) * t

            val selectedItemId = when (selection) {
                is GraphSelection.Item -> selection.itemId
                is GraphSelection.Task -> rows.firstOrNull { it.task.id == selection.taskId }?.task?.itemId ?: ORPHAN
                null -> null
            }
            fun related(n: GraphNode) = selection == null || n.itemId == selectedItemId || n.selection == null

            // Edges.
            nodes.forEach { n ->
                val parent = n.parent ?: return@forEach
                val highlighted = selection != null && n.itemId == selectedItemId
                drawLine(
                    color = when {
                        highlighted -> colors.primary
                        else -> colors.outlineVariant.copy(alpha = if (related(n)) 1f else 0.35f)
                    },
                    start = pos(parent),
                    end = pos(n.position),
                    strokeWidth = (if (highlighted) 2.5f else 1.5f) * density.density,
                    cap = StrokeCap.Round,
                )
            }

            // Nodes.
            nodes.forEach { n ->
                val p = pos(n.position)
                val alpha = if (related(n)) 1f else 0.3f
                val isSelected = n.selection != null && n.selection == selection
                if (n.pulse) {
                    drawCircle(
                        color = n.color.copy(alpha = (1f - pulse) * 0.35f * alpha),
                        radius = n.radius * (1f + pulse * 1.2f),
                        center = p,
                    )
                }
                when {
                    n.selection == null -> drawCircle(colors.primary, n.radius, p) // home
                    n.selection is GraphSelection.Item -> {
                        drawCircle(colors.surfaceContainerLowest, n.radius, p, alpha = alpha)
                        drawCircle(colors.primary, n.radius, p, alpha = alpha, style = Stroke(2f * density.density))
                    }
                    else -> drawCircle(n.color, n.radius, p, alpha = alpha)
                }
                if (isSelected) {
                    drawCircle(colors.primary, n.radius + 5f * density.density, p, style = Stroke(2.5f * density.density))
                }
                n.label?.let { label ->
                    drawLabel(measurer, label, p, n, labelStyle.copy(color = colors.onSurface.copy(alpha = alpha * t)), colors.surfaceContainerLowest.copy(alpha = 0.92f * t))
                }
            }
            // Home label.
            nodes.firstOrNull { it.selection == null }?.let { home ->
                val layout = measurer.measure("Home", labelStyle.copy(color = Color.White, fontSize = 11.sp))
                drawText(layout, topLeft = pos(home.position) - Offset(layout.size.width / 2f, layout.size.height / 2f))
            }
        }
    }
}

private fun DrawScope.drawLabel(
    measurer: androidx.compose.ui.text.TextMeasurer,
    label: String,
    p: Offset,
    n: GraphNode,
    style: TextStyle,
    background: Color,
) {
    val maxWidth = (90 * density).toInt()
    val layout = measurer.measure(
        label,
        style,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        constraints = Constraints(maxWidth = maxWidth),
    )
    val topLeft = Offset(p.x - layout.size.width / 2f, p.y + n.radius + 4 * density)
    // Small background so edges never run through the text.
    drawRoundRect(
        color = background,
        topLeft = topLeft - Offset(4 * density, 2 * density),
        size = androidx.compose.ui.geometry.Size(layout.size.width + 8 * density, layout.size.height + 4 * density),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(6 * density),
    )
    drawText(layout, topLeft = topLeft)
}

private const val ORPHAN = "__orphan__"

private fun layout(
    items: List<HomeItem>,
    rows: List<TaskRow>,
    size: Float,
    density: Float,
    primary: Color,
    neutral: Color,
): List<GraphNode> {
    val center = Offset(size / 2, size / 2)
    val tasksByItem = rows.groupBy { row -> row.task.itemId?.takeIf { id -> items.any { it.id == id } } ?: ORPHAN }
    val groups: List<Pair<String, String>> =
        items.map { it.id to it.name } + (if (tasksByItem.containsKey(ORPHAN)) listOf(ORPHAN to "Scan results") else emptyList())
    if (groups.isEmpty()) return listOf(GraphNode(null, null, center, 24 * density, primary, null, false, null))

    val innerR = size * 0.25f
    val outerR = size * 0.42f
    val sector = (2 * PI / groups.size).toFloat()
    val nodes = mutableListOf(GraphNode(null, null, center, 24 * density, primary, null, false, null))

    groups.forEachIndexed { i, (id, name) ->
        val angle = (-PI / 2).toFloat() + i * sector
        val itemPos = center + Offset(cos(angle), sin(angle)) * innerR
        val tasks = tasksByItem[id].orEmpty()
        val worst = tasks.minByOrNull { it.status.ordinal }?.status
        nodes += GraphNode(
            selection = if (id == ORPHAN) null else GraphSelection.Item(id),
            parent = center,
            position = itemPos,
            radius = 13 * density,
            color = worst?.tone()?.color ?: neutral,
            label = name,
            pulse = false,
            itemId = id,
        )
        val step = min(sector * 0.8f / tasks.size.coerceAtLeast(1), 0.42f)
        tasks.forEachIndexed { j, row ->
            val a = angle + (j - (tasks.size - 1) / 2f) * step
            nodes += GraphNode(
                selection = GraphSelection.Task(row.task.id),
                parent = itemPos,
                position = center + Offset(cos(a), sin(a)) * outerR,
                radius = 8 * density,
                color = row.status.tone().color,
                label = null,
                pulse = row.status == DueStatus.OVERDUE,
                itemId = id,
            )
        }
    }
    return nodes
}
