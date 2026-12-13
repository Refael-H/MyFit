package com.myfit.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myfit.app.ui.fmt1

data class ChartSeries(
    val points: List<Offset>,
    val color: Color,
    val showDots: Boolean = false,
    val width: Dp = 2.dp,
)

/** Small line chart: x is usually an epoch day, y a weight. */
@Composable
fun LineChart(
    series: List<ChartSeries>,
    modifier: Modifier = Modifier,
    formatY: (Float) -> String = { fmt1(it) },
    formatX: (Float) -> String = { "" },
) {
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 11.sp, color = labelColor)
    val all = series.flatMap { it.points }

    if (all.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.Center) { Text("No data yet", color = labelColor) }
        return
    }

    Canvas(modifier) {
        val minX = all.minOf { it.x }
        val maxX = all.maxOf { it.x }.let { if (it == minX) minX + 1f else it }
        val rawMinY = all.minOf { it.y }
        val rawMaxY = all.maxOf { it.y }
        val padY = ((rawMaxY - rawMinY) * 0.15f).coerceAtLeast(0.5f)
        val minY = rawMinY - padY
        val maxY = rawMaxY + padY

        val left = 44.dp.toPx()
        val right = size.width - 8.dp.toPx()
        val top = 8.dp.toPx()
        val bottom = size.height - 20.dp.toPx()

        fun px(p: Offset) = Offset(
            left + (p.x - minX) / (maxX - minX) * (right - left),
            bottom - (p.y - minY) / (maxY - minY) * (bottom - top),
        )

        for (i in 0..3) {
            val v = minY + (maxY - minY) * i / 3f
            val y = bottom - (bottom - top) * i / 3f
            drawLine(gridColor, Offset(left, y), Offset(right, y), strokeWidth = 1f)
            val label = measurer.measure(formatY(v), labelStyle)
            drawText(label, topLeft = Offset(left - label.size.width - 6.dp.toPx(), y - label.size.height / 2f))
        }

        val first = measurer.measure(formatX(minX), labelStyle)
        drawText(first, topLeft = Offset(left, bottom + 4.dp.toPx()))
        val last = measurer.measure(formatX(maxX), labelStyle)
        drawText(last, topLeft = Offset(right - last.size.width, bottom + 4.dp.toPx()))

        series.forEach { s ->
            val pts = s.points.sortedBy { it.x }.map { px(it) }
            if (pts.size > 1) {
                val path = Path().apply {
                    moveTo(pts[0].x, pts[0].y)
                    pts.drop(1).forEach { lineTo(it.x, it.y) }
                }
                drawPath(path, s.color, style = Stroke(width = s.width.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            if (s.showDots || pts.size == 1) pts.forEach { drawCircle(s.color, 3.dp.toPx(), it) }
        }
    }
}
