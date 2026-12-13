package com.myfit.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.myfit.app.ui.theme.Fit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Slow-moving glow behind every screen: three soft colour fields (ember orange, pink, cool cyan)
 * drift on long, out-of-sync loops over the base colour, with a faint dot grid for texture.
 * Everything is read in the draw phase, so the screens on top never recompose because of it.
 */
@Composable
fun LivingBackground(modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    val base = MaterialTheme.colorScheme.background
    val c1 = Fit.colors.heroStart
    val c2 = Fit.colors.heroEnd
    val c3 = MaterialTheme.colorScheme.tertiary
    val a = if (dark) 0.32f else 0.30f

    val t = rememberInfiniteTransition(label = "bg")
    val p by t.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(60_000, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )

    Canvas(modifier.fillMaxSize()) {
        drawRect(base)
        val w = size.width
        val h = size.height
        val tau = 2 * PI.toFloat()
        // Each field follows its own Lissajous path; the periods divide the 60 s loop so it never jumps.
        blob(Offset(w * (0.15f + 0.20f * sin(tau * p * 2)), h * (0.10f + 0.08f * cos(tau * p * 3))), w * 0.85f, c1.copy(alpha = a))
        blob(Offset(w * (0.95f + 0.12f * cos(tau * p * 3)), h * (0.42f + 0.12f * sin(tau * p * 2))), w * 0.80f, c2.copy(alpha = a * 0.85f))
        blob(Offset(w * (0.25f + 0.22f * sin(tau * p * 4 + 1f)), h * (0.88f + 0.06f * cos(tau * p * 5))), w * 0.90f, c3.copy(alpha = a * 0.65f))

        // Fine dot grid, strongest at the top and fading out downwards.
        val step = 22f * density
        val r = 0.9f * density
        var y = step / 2
        while (y < h * 0.6f) {
            val fade = 1f - y / (h * 0.6f)
            val dot = (if (dark) Color.White else Color.Black).copy(alpha = 0.05f * fade)
            var x = step / 2
            while (x < w) {
                drawCircle(dot, r, Offset(x, y))
                x += step
            }
            y += step
        }
    }
}

private fun DrawScope.blob(center: Offset, radius: Float, color: Color) {
    drawCircle(
        Brush.radialGradient(
            0f to color,
            0.55f to color.copy(alpha = color.alpha * 0.35f),
            1f to Color.Transparent,
            center = center, radius = radius,
        ),
        radius = radius, center = center,
    )
}
