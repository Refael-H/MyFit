package com.myfit.app.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.myfit.app.ui.theme.Fit

/**
 * Frosted glass: a translucent fill that is brighter at the top, a sheen along the top edge,
 * and a hairline rim that catches light on the top-left and fades toward the bottom-right.
 * The background behind is already soft and blurred, so it reads as frosted.
 */
@Composable
fun Modifier.glass(shape: Shape, tint: Color = Color.Unspecified, strength: Float = 1f): Modifier {
    val dark = isSystemInDarkTheme()
    val base = if (dark) Color.White else Color.White
    val top = if (dark) 0.10f else 0.62f
    val bottom = if (dark) 0.04f else 0.34f
    val rimHi = if (dark) 0.28f else 0.95f
    val rimLo = if (dark) 0.04f else 0.30f
    val fill = Brush.verticalGradient(
        listOf(base.copy(alpha = top * strength), base.copy(alpha = bottom * strength)),
    )
    val rim = Brush.linearGradient(
        0f to Color.White.copy(alpha = rimHi),
        0.45f to Color.White.copy(alpha = rimLo),
        1f to Color.White.copy(alpha = rimHi * 0.45f),
        start = Offset.Zero, end = Offset.Infinite,
    )
    return this
        .clip(shape)
        .then(if (tint != Color.Unspecified) Modifier.background(tint, shape) else Modifier)
        .background(fill, shape)
        .drawWithContent {
            drawContent()
            // Soft sheen across the top third, like light on a curved pane.
            drawRect(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = if (dark) 0.07f else 0.35f), Color.Transparent),
                    endY = size.height * 0.35f,
                ),
            )
        }
        .border(1.dp, rim, shape)
}

/** Shrinks a little while pressed and springs back, so every tap is felt. */
@Composable
fun Modifier.pressBounce(interaction: MutableInteractionSource, pressedScale: Float = 0.94f): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val s by animateFloatAsState(
        if (pressed) pressedScale else 1f,
        spring(dampingRatio = 0.45f, stiffness = if (pressed) Spring.StiffnessHigh else Spring.StiffnessMediumLow),
        label = "press",
    )
    return graphicsLayer { scaleX = s; scaleY = s }
}

/** Glass card used for every section. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    padding: Dp = 20.dp,
    spacing: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.fillMaxWidth().glass(shape).padding(padding),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

private enum class Kind { FILLED, TONAL, OUTLINED }

@Composable
private fun GlassButtonImpl(
    kind: Kind,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    colors: ButtonColors?,
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(50)
    val scheme = MaterialTheme.colorScheme
    val fit = Fit.colors
    val dark = isSystemInDarkTheme()

    val contentColor = when {
        colors != null -> colors.contentColor
        kind == Kind.FILLED -> Color.White
        kind == Kind.TONAL -> if (dark) scheme.onPrimaryContainer else scheme.primary
        else -> scheme.onSurface
    }
    val surface: Modifier = when {
        colors != null -> Modifier.clip(shape).background(colors.containerColor, shape)
        kind == Kind.FILLED -> Modifier.clip(shape).background(
            Brush.horizontalGradient(listOf(fit.heroStart, fit.heroEnd)), shape,
        )
        kind == Kind.TONAL -> Modifier.glass(shape, tint = scheme.primary.copy(alpha = if (dark) 0.22f else 0.16f))
        else -> Modifier.glass(shape, strength = 0.6f)
    }
    val gloss = kind == Kind.FILLED || colors != null

    Box(
        modifier
            .pressBounce(interaction)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .then(surface)
            .then(
                if (gloss) Modifier
                    .drawWithContent {
                        drawContent()
                        // Glossy upper half and a bright rim, like a glass bead.
                        drawRect(
                            Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.32f), Color.White.copy(alpha = 0.04f), Color.Transparent),
                                endY = size.height * 0.6f,
                            ),
                        )
                    }
                    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.08f))), shape)
                else Modifier,
            )
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = contentColor),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .defaultMinSize(minWidth = 64.dp, minHeight = 44.dp),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides contentColor,
            LocalTextStyle provides MaterialTheme.typography.labelLarge.copy(color = contentColor),
        ) {
            Row(
                Modifier.padding(PaddingValues(horizontal = 22.dp, vertical = 10.dp)),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

/** Main action: orange-to-pink glass bead. Same call shape as Material's Button. */
@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors? = null,
    content: @Composable RowScope.() -> Unit,
) = GlassButtonImpl(Kind.FILLED, onClick, modifier, enabled, colors, content)

/** Secondary action: tinted frosted glass. */
@Composable
fun FilledTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) = GlassButtonImpl(Kind.TONAL, onClick, modifier, enabled, null, content)

/** Quiet action: clear glass with a bright rim. */
@Composable
fun OutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) = GlassButtonImpl(Kind.OUTLINED, onClick, modifier, enabled, null, content)
