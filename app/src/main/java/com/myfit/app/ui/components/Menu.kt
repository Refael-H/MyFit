package com.myfit.app.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.ui.res.painterResource
import com.myfit.app.R
import com.myfit.app.ui.theme.Fit
import kotlin.math.hypot
import kotlin.math.max

data class MenuEntry(val route: String, val label: String, val caption: String, val icon: @Composable () -> Painter)

private val Overshoot = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)
private val Smooth = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)

private fun window(p: Float, start: Float, length: Float) = ((p - start) / length).coerceIn(0f, 1f)

/** Glass circle whose three bars fold into an X as [progress] goes from 0 to 1. */
@Composable
fun MenuButton(progress: () -> Float, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val ink = MaterialTheme.colorScheme.onSurface
    Box(
        modifier
            .size(48.dp)
            .pressBounce(interaction, 0.86f)
            .glass(CircleShape)
            .clickable(interaction, indication = null, onClick = onClick)
            .semantics { contentDescription = if (progress() > 0.5f) "Close menu" else "Open menu" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(22.dp)) {
            val p = Smooth.transform(progress())
            val color = lerp(ink, Color.White, p)
            val sw = 2.2.dp.toPx()
            val w = size.width
            val gap = 6.5.dp.toPx()
            val cy = size.height / 2
            rotate(90f * p) {
                // Top and bottom bars slide to the middle, then cross.
                rotate(45f * p, Offset(w / 2, cy)) {
                    val y = cy - gap * (1 - p)
                    drawLine(color, Offset(0f, y), Offset(w, y), sw, StrokeCap.Round)
                }
                rotate(-45f * p, Offset(w / 2, cy)) {
                    val y = cy + gap * (1 - p)
                    // The bottom bar starts shorter, for a bit of character.
                    val len = w * (0.62f + 0.38f * p)
                    drawLine(color, Offset(w - len, y), Offset(w, y), sw, StrokeCap.Round)
                }
                val mid = w * (1 - p)
                if (mid > 0.5f) drawLine(color.copy(alpha = 1 - p), Offset(w - mid, cy), Offset(w, cy), sw, StrokeCap.Round)
            }
        }
    }
}

/** A circle that grows from [origin]; the menu is clipped to it to reveal itself. */
private class RevealShape(val origin: Offset, val fraction: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val far = max(
            max(hypot(origin.x, origin.y), hypot(size.width - origin.x, origin.y)),
            max(hypot(origin.x, size.height - origin.y), hypot(size.width - origin.x, size.height - origin.y)),
        )
        val r = far * fraction
        return Outline.Generic(Path().apply { addOval(Rect(origin, r)) })
    }
}

/**
 * Full-screen menu. A tinted glass disc bursts out of the menu button over the blurred app,
 * echo rings ripple outward, and the destinations swing in one after another with a springy overshoot.
 */
@Composable
fun MenuOverlay(
    progress: Float,
    origin: Offset,
    entries: List<MenuEntry>,
    current: String?,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    if (progress <= 0f) return
    val fit = Fit.colors
    val reveal = Smooth.transform(window(progress, 0f, 0.7f))
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                clip = true
                shape = RevealShape(origin, reveal)
            }
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                Brush.linearGradient(
                    listOf(fit.heroStart.copy(alpha = 0.86f), fit.heroEnd.copy(alpha = 0.90f), Color(0xFF3A1238).copy(alpha = 0.94f)),
                    start = Offset(size.width, 0f), end = Offset(0f, size.height),
                ),
            )
            // Echo rings that ripple out from the button and settle.
            for (i in 0 until 4) {
                val e = Smooth.transform(window(progress, 0.08f * i, 0.8f))
                drawCircle(
                    Color.White.copy(alpha = 0.10f - i * 0.018f),
                    radius = (60f + i * 95f) * density * (0.4f + 0.6f * e),
                    center = origin,
                    style = Stroke(1.2f * density),
                )
            }
            // Soft light pooling near the bottom.
            drawCircle(
                Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0.16f * reveal), Color.Transparent),
                    center = Offset(size.width * 0.1f, size.height * 0.95f), radius = size.width,
                ),
                radius = size.width, center = Offset(size.width * 0.1f, size.height * 0.95f),
            )
        }

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = 32.dp, end = 32.dp, top = 96.dp, bottom = 32.dp),
        ) {
            val head = window(progress, 0.15f, 0.45f)
            val pop = Overshoot.transform(head)
            Row(
                Modifier.graphicsLayer { alpha = head; translationY = (1 - head) * 24.dp.toPx() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // The Tea Labs emblem on a white disc, spinning in as it lands.
                Box(
                    Modifier
                        .size(58.dp)
                        .graphicsLayer { scaleX = pop; scaleY = pop; rotationZ = (1 - pop) * -90f }
                        .background(Color.White, CircleShape)
                        .padding(9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.foundation.Image(
                        painterResource(R.drawable.logo_emblem), contentDescription = "Tea Labs Fitness",
                    )
                }
                Column(Modifier.padding(start = 14.dp)) {
                    Text("TEA LABS", color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp, letterSpacing = 1.sp)
                    Text(
                        "FITNESS",
                        color = Color.White.copy(alpha = 0.75f),
                        style = MaterialTheme.typography.labelMedium,
                        letterSpacing = 4.sp,
                    )
                }
            }
            Spacer(Modifier.height(28.dp))
            entries.forEachIndexed { i, entry ->
                val e = window(progress, 0.25f + i * 0.07f, 0.45f)
                val o = Overshoot.transform(e)
                MenuRow(
                    index = i + 1,
                    entry = entry,
                    selected = entry.route == current,
                    modifier = Modifier.graphicsLayer {
                        alpha = e
                        translationX = (1 - o) * 120.dp.toPx()
                        rotationZ = (1 - o) * 4f
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                    },
                    onClick = { onPick(entry.route) },
                )
            }
            Spacer(Modifier.weight(1f))
            val foot = window(progress, 0.6f, 0.4f)
            val context = androidx.compose.ui.platform.LocalContext.current
            val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() }
            Text(
                "MyFit${version?.let { " v$it" } ?: ""} · train, eat, recover",
                Modifier.graphicsLayer { alpha = foot * 0.7f },
                color = Color.White,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun MenuRow(index: Int, entry: MenuEntry, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            .pressBounce(interaction, 0.95f)
            .clickable(interaction, indication = null, onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "%02d".format(index),
            Modifier.width(34.dp),
            color = Color.White.copy(alpha = if (selected) 1f else 0.55f),
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
        )
        Column(Modifier.weight(1f)) {
            Text(
                entry.label,
                color = Color.White.copy(alpha = if (selected) 1f else 0.88f),
                fontSize = 38.sp,
                lineHeight = 42.sp,
                fontWeight = if (selected) FontWeight.Black else FontWeight.Bold,
                letterSpacing = (-1).sp,
            )
            Text(entry.caption, color = Color.White.copy(alpha = 0.62f), style = MaterialTheme.typography.bodySmall)
        }
        Box(
            Modifier
                .size(46.dp)
                .glass(CircleShape, tint = if (selected) Color.White else Color.Transparent, strength = 0.35f),
            contentAlignment = Alignment.Center,
        ) {
            Icon(entry.icon(), contentDescription = null, tint = if (selected) Fit.colors.heroEnd else Color.White, modifier = Modifier.size(22.dp))
        }
    }
}
