package fr.clementherve.memoire.ui.stats

import fr.clementherve.memoire.R
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import fr.clementherve.memoire.stats.Point
import kotlin.math.ceil
import kotlin.math.max

/** Categorical series colours from the validated reference palette, stepped for each mode. */
object SeriesColors {
    @Composable
    fun first(): Color = if (isSystemInDarkTheme()) Color(0xFF338CED) else Color(0xFF257DE0)

    @Composable
    fun second(): Color = if (isSystemInDarkTheme()) Color(0xFFE76624) else Color(0xFFF47230)
}

/** A clean upper bound for the y axis: 1, 2, 5 × 10ⁿ. */
private fun niceMax(value: Double): Double {
    if (value <= 0) return 1.0
    var magnitude = 1.0
    while (magnitude * 10 <= value) magnitude *= 10
    return listOf(1.0, 2.0, 5.0, 10.0).map { it * magnitude }.first { it >= value }
}

private fun format(v: Double) = if (v == ceil(v)) v.toInt().toString() else "%.1f".format(v)

/**
 * Single-series column chart (one value per day). Tap a column to read its value; the selected
 * value replaces the subtitle so nothing is hidden behind the finger.
 */
@Composable
fun ColumnChart(points: List<Point>, label: (Point) -> String, modifier: Modifier = Modifier) {
    val color = SeriesColors.first()
    val grid = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall.copy(color = textColor)
    var selected by remember(points) { mutableStateOf<Int?>(null) }
    val top = niceMax(points.maxOfOrNull { it.value } ?: 0.0)

    Column(modifier) {
        Text(
            selected?.let { label(points[it]) } ?: stringResource(R.string.chart_tap_bar),
            style = MaterialTheme.typography.bodySmall,
            color = textColor,
        )
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(140.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        val axis = 28.dp.toPx()
                        val slot = (size.width - axis) / points.size
                        val index = ((offset.x - axis) / slot).toInt()
                        selected = index.takeIf { it in points.indices }
                    }
                },
        ) {
            val axis = 28.dp.toPx()
            val bottom = size.height - 2.dp.toPx()
            val plotTop = 8.dp.toPx()
            drawAxis(measurer, style, top, axis, plotTop, bottom, grid)
            val slot = (size.width - axis) / points.size
            val barWidth = (slot - 2.dp.toPx()).coerceIn(1f, 24.dp.toPx())
            val radius = minOf(4.dp.toPx(), barWidth / 2)
            points.forEachIndexed { i, p ->
                if (p.value <= 0) return@forEachIndexed
                val h = ((p.value / top) * (bottom - plotTop)).toFloat().coerceAtLeast(2f)
                val x = axis + i * slot + (slot - barWidth) / 2
                val alpha = if (selected == null || selected == i) 1f else 0.45f
                // Rounded data end, square at the baseline.
                val path = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = x, top = bottom - h, right = x + barWidth, bottom = bottom,
                            topLeftCornerRadius = CornerRadius(radius), topRightCornerRadius = CornerRadius(radius),
                        ),
                    )
                }
                drawPath(path, color.copy(alpha = alpha))
            }
        }
    }
}

/** Single-series line over sessions, with an end dot and the last value labelled. */
@Composable
fun LineChart(points: List<Point>, unit: String, modifier: Modifier = Modifier, maxValue: Double? = null) {
    val color = SeriesColors.first()
    val surface = MaterialTheme.colorScheme.surfaceContainer
    val grid = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall.copy(color = textColor)
    val valueStyle = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurface)
    var selected by remember(points) { mutableStateOf<Int?>(null) }
    val top = maxValue ?: niceMax(points.maxOfOrNull { it.value } ?: 0.0)

    Column(modifier) {
        Text(
            selected?.let { stringResource(R.string.chart_point, it + 1, format(points[it].value), unit) }
                ?: pluralStringResource(R.plurals.chart_sessions, points.size, points.size),
            style = MaterialTheme.typography.bodySmall,
            color = textColor,
        )
        Box {
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            val axis = 28.dp.toPx()
                            val right = size.width - 36.dp.toPx()
                            val step = if (points.size > 1) (right - axis) / (points.size - 1) else 0f
                            selected = if (points.size == 1) 0 else ((offset.x - axis) / step).let {
                                Math.round(it).coerceIn(0, points.size - 1)
                            }
                        }
                    },
            ) {
                val axis = 28.dp.toPx()
                val right = size.width - 36.dp.toPx()
                val bottom = size.height - 6.dp.toPx()
                val plotTop = 8.dp.toPx()
                drawAxis(measurer, style, top, axis, plotTop, bottom, grid)
                if (points.isEmpty()) return@Canvas
                val step = if (points.size > 1) (right - axis) / (points.size - 1) else 0f
                fun at(i: Int) = Offset(
                    axis + i * step,
                    (bottom - (points[i].value / top) * (bottom - plotTop)).toFloat(),
                )
                val path = Path()
                points.indices.forEach { i -> if (i == 0) path.moveTo(at(i).x, at(i).y) else path.lineTo(at(i).x, at(i).y) }
                drawPath(path, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                val marked = listOfNotNull(points.lastIndex, selected).distinct()
                marked.forEach { i ->
                    drawCircle(surface, radius = 6.dp.toPx(), center = at(i))
                    drawCircle(color, radius = 4.dp.toPx(), center = at(i))
                }
                val last = measurer.measure(format(points.last().value), valueStyle)
                drawText(
                    last,
                    topLeft = Offset(
                        at(points.lastIndex).x + 8.dp.toPx(),
                        (at(points.lastIndex).y - last.size.height / 2f).coerceIn(0f, size.height - last.size.height),
                    ),
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawAxis(
    measurer: TextMeasurer,
    style: TextStyle,
    top: Double,
    axis: Float,
    plotTop: Float,
    bottom: Float,
    grid: Color,
) {
    listOf(0.0, top / 2, top).forEach { v ->
        val y = (bottom - (v / top) * (bottom - plotTop)).toFloat()
        drawLine(grid, Offset(axis, y), Offset(size.width, y), strokeWidth = 1f)
        val t = measurer.measure(format(v), style)
        drawText(t, topLeft = Offset(axis - t.size.width - 4.dp.toPx(), y - t.size.height / 2f))
    }
}

/** Two-segment stacked bar (mastered / learning) with a 2px surface gap between segments. */
@Composable
fun StackedProgress(mastered: Int, learning: Int, total: Int, modifier: Modifier = Modifier) {
    val first = SeriesColors.first()
    val second = SeriesColors.second()
    val track = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier.fillMaxWidth().height(10.dp)) {
        val gap = 2.dp.toPx()
        val r = CornerRadius(4.dp.toPx())
        drawRoundRect(track, size = size, cornerRadius = r)
        val t = max(total, 1).toFloat()
        val w1 = size.width * mastered / t
        val w2 = size.width * learning / t
        if (w1 > 0) drawRoundRect(first, size = Size(w1, size.height), cornerRadius = r)
        if (w2 > 0) {
            val x = if (w1 > 0) w1 + gap else 0f
            drawRoundRect(second, topLeft = Offset(x, 0f), size = Size((w2 - if (w1 > 0) gap else 0f).coerceAtLeast(1f), size.height), cornerRadius = r)
        }
    }
}

/** Legend of [StackedProgress]: swatch + name + count for each segment, in text ink. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ProgressLegend(mastered: Int, learning: Int, unseen: Int) {
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
    ) {
        LegendItem(SeriesColors.first(), pluralStringResource(R.plurals.legend_mastered, mastered, mastered), textColor)
        LegendItem(SeriesColors.second(), pluralStringResource(R.plurals.legend_learning, learning, learning), textColor)
        LegendItem(MaterialTheme.colorScheme.surfaceVariant, pluralStringResource(R.plurals.legend_unseen, unseen, unseen), textColor)
    }
}

@Composable
private fun LegendItem(color: Color, text: String, textColor: Color) {
    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Canvas(Modifier.height(8.dp).width(8.dp)) { drawCircle(color) }
        Text("  $text", style = MaterialTheme.typography.bodySmall, color = textColor)
    }
}
