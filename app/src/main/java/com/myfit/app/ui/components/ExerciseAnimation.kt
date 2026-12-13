package com.myfit.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.myfit.app.anim.CirclePrim
import com.myfit.app.anim.Demos
import com.myfit.app.anim.LinePrim
import com.myfit.app.anim.Paint2
import com.myfit.app.anim.Palette
import com.myfit.app.anim.PolyPrim
import com.myfit.app.anim.render
import com.myfit.app.domain.Exercise

/** Looping 3D-style demo of one exercise: a shaded figure on the right equipment, with the worked muscles in red. */
@Composable
fun ExerciseAnimation(
    exercise: Exercise,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
) {
    val t = if (animate) {
        val transition = rememberInfiniteTransition(label = "exercise")
        val v by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "t",
        )
        v
    } else 0.6f

    val dark = isSystemInDarkTheme()
    val bg = MaterialTheme.colorScheme.surfaceVariant
    val palette = remember(dark) { scenePalette(dark) }
    val demo = remember(exercise.id) { Demos.forId(exercise.id) }
    val hi = remember(exercise.id) { Demos.highlight(exercise) }

    Canvas(modifier.clip(RoundedCornerShape(12.dp)).background(bg)) {
        drawPrims(render(demo, t, size.width, size.height, palette, hi))
    }
}

fun scenePalette(dark: Boolean): Palette = if (dark) Palette(
    body = Color(0xFFC9CFD6).toArgb(),
    primary = Color(0xFFEF4444).toArgb(),
    secondary = Color(0xFFF59E8B).toArgb(),
    pad = Color(0xFF3B4450).toArgb(),
    frame = Color(0xFF6B7682).toArgb(),
    metal = Color(0xFFB8C0C8).toArgb(),
    plate = Color(0xFF2A3038).toArgb(),
    cable = Color(0xFF9AA4AE).toArgb(),
    floor = Color(0x14FFFFFF).toArgb(),
    shadow = Color(0x55000000).toArgb(),
) else Palette(
    body = Color(0xFFB4BBC3).toArgb(),
    primary = Color(0xFFDC2626).toArgb(),
    secondary = Color(0xFFF28B7A).toArgb(),
    pad = Color(0xFF4B5563).toArgb(),
    frame = Color(0xFF9CA3AF).toArgb(),
    metal = Color(0xFF7B8794).toArgb(),
    plate = Color(0xFF374151).toArgb(),
    cable = Color(0xFF6B7280).toArgb(),
    floor = Color(0x10000000).toArgb(),
    shadow = Color(0x2A000000).toArgb(),
)

private fun Paint2.brush(): Brush = when (kind) {
    Paint2.LINEAR -> Brush.linearGradient(colors.map { Color(it) }, start = Offset(x0, y0), end = Offset(x1, y1))
    Paint2.RADIAL -> Brush.radialGradient(colors.map { Color(it) }, center = Offset(x0, y0), radius = r.coerceAtLeast(0.01f))
    else -> Brush.linearGradient(listOf(Color(colors[0]), Color(colors[0])))
}

private fun DrawScope.drawPrims(prims: List<com.myfit.app.anim.Prim>) {
    for (p in prims) when (p) {
        is PolyPrim -> {
            val path = Path().apply {
                moveTo(p.xs[0], p.ys[0])
                for (i in 1 until p.xs.size) lineTo(p.xs[i], p.ys[i])
                close()
            }
            if (p.paint.kind == Paint2.FLAT) drawPath(path, Color(p.paint.colors[0])) else drawPath(path, p.paint.brush())
            if (p.stroke != null) drawPath(path, Color(p.stroke), style = Stroke(width = p.strokeW))
        }
        is CirclePrim -> drawCircle(p.paint.brush(), p.r, Offset(p.cx, p.cy))
        is LinePrim -> drawLine(Color(p.color), Offset(p.x0, p.y0), Offset(p.x1, p.y1), strokeWidth = p.w, cap = StrokeCap.Round)
    }
}
