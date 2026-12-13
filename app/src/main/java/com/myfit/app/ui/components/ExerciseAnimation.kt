package com.myfit.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.myfit.app.domain.Equipment
import com.myfit.app.domain.MovePattern
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

// Body proportions, as a fraction of the drawing box.
private const val L_SHIN = 0.20f
private const val L_THIGH = 0.20f
private const val L_TORSO = 0.25f
private const val L_NECK = 0.06f
private const val HEAD_R = 0.05f
private const val L_UPPER = 0.13f
private const val L_FORE = 0.12f
private const val FLOOR = 0.955f

/**
 * A side-view stick figure pose. Angles are in degrees: 0 = pointing right, 90 = pointing up.
 * shin = foot→knee, thigh = knee→hip, torso = hip→shoulder, upperArm = shoulder→elbow, forearm = elbow→hand.
 * The figure is placed by its foot (rootX/rootY), or by its hip when [rootAtHip] is set.
 * When handX/handY are set, the hand is pinned there (push-up floor, pull-up bar) and the elbow is solved.
 */
private data class Pose(
    val rootX: Float, val rootY: Float,
    val shin: Float, val thigh: Float, val torso: Float, val neck: Float,
    val upperArm: Float, val forearm: Float,
    val thigh2: Float? = null, val shin2: Float? = null,
    val handX: Float? = null, val handY: Float? = null,
    val rootAtHip: Boolean = false,
)

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun mixN(a: Float?, b: Float?, t: Float) = if (a != null && b != null) mix(a, b, t) else a

private fun mix(a: Pose, b: Pose, t: Float) = Pose(
    rootX = mix(a.rootX, b.rootX, t), rootY = mix(a.rootY, b.rootY, t),
    shin = mix(a.shin, b.shin, t), thigh = mix(a.thigh, b.thigh, t), torso = mix(a.torso, b.torso, t),
    neck = mix(a.neck, b.neck, t), upperArm = mix(a.upperArm, b.upperArm, t), forearm = mix(a.forearm, b.forearm, t),
    thigh2 = mixN(a.thigh2, b.thigh2, t), shin2 = mixN(a.shin2, b.shin2, t),
    handX = mixN(a.handX, b.handX, t), handY = mixN(a.handY, b.handY, t),
    rootAtHip = a.rootAtHip,
)

private object Poses {
    fun forPattern(p: MovePattern): Pair<Pose, Pose> = when (p) {
        MovePattern.SQUAT -> Pose(.45f, .95f, 90f, 90f, 90f, 90f, 215f, 75f) to
            Pose(.45f, .95f, 60f, 165f, 58f, 70f, 195f, 60f)
        MovePattern.HINGE -> Pose(.45f, .95f, 90f, 90f, 90f, 90f, 270f, 270f) to
            Pose(.45f, .95f, 80f, 105f, 15f, 20f, 270f, 270f)
        MovePattern.LUNGE -> Pose(.6f, .95f, 110f, 110f, 90f, 90f, 270f, 270f, thigh2 = 246f, shin2 = 246f) to
            Pose(.6f, .95f, 90f, 160f, 90f, 90f, 270f, 270f, thigh2 = 265f, shin2 = 200f)
        MovePattern.BENCH -> Pose(.18f, .95f, 90f, 0f, 0f, 0f, 90f, 90f) to
            Pose(.18f, .95f, 90f, 0f, 0f, 0f, 200f, 70f)
        MovePattern.PUSH_UP -> Pose(.12f, .95f, 22f, 22f, 22f, 22f, 0f, 0f, handX = .72f, handY = .95f) to
            Pose(.12f, .95f, 8f, 8f, 8f, 8f, 0f, 0f, handX = .72f, handY = .95f)
        MovePattern.OVERHEAD -> Pose(.45f, .95f, 90f, 90f, 90f, 90f, 300f, 100f) to
            Pose(.45f, .95f, 90f, 90f, 90f, 90f, 88f, 90f)
        MovePattern.ROW -> Pose(.45f, .95f, 80f, 105f, 20f, 25f, 270f, 270f) to
            Pose(.45f, .95f, 80f, 105f, 20f, 25f, 160f, 270f)
        MovePattern.PULL_UP -> Pose(.4f, .933f, 60f, 90f, 90f, 90f, 0f, 0f, handX = .5f, handY = .06f) to
            Pose(.4f, .84f, 60f, 90f, 90f, 90f, 0f, 0f, handX = .5f, handY = .06f)
        MovePattern.CURL -> Pose(.45f, .95f, 90f, 90f, 90f, 90f, 268f, -92f) to
            Pose(.45f, .95f, 90f, 90f, 90f, 90f, 268f, 95f)
        MovePattern.PUSHDOWN -> Pose(.45f, .95f, 90f, 90f, 82f, 85f, 262f, 20f) to
            Pose(.45f, .95f, 90f, 90f, 82f, 85f, 265f, -85f)
        MovePattern.RAISE -> Pose(.45f, .95f, 90f, 90f, 90f, 90f, 265f, 265f) to
            Pose(.45f, .95f, 90f, 90f, 90f, 90f, 360f, 360f)
        MovePattern.KNEE_EXTENSION -> Pose(.38f, .6f, 90f, 180f, 100f, 95f, 280f, 300f, rootAtHip = true) to
            Pose(.38f, .6f, 180f, 180f, 100f, 95f, 280f, 300f, rootAtHip = true)
        MovePattern.LEG_CURL -> Pose(.48f, .62f, 0f, 0f, 0f, 5f, 300f, 300f, rootAtHip = true) to
            Pose(.48f, .62f, -90f, 0f, 0f, 5f, 300f, 300f, rootAtHip = true)
        MovePattern.CALF_RAISE -> Pose(.45f, .95f, 90f, 90f, 90f, 90f, 270f, 270f) to
            Pose(.45f, .90f, 90f, 90f, 90f, 90f, 270f, 270f)
        MovePattern.PLANK -> Pose(.12f, .95f, 12f, 12f, 12f, 15f, 270f, 0f) to
            Pose(.12f, .95f, 13f, 13f, 13f, 16f, 270f, 0f)
    }
}

private class Joints(
    val foot: Offset, val knee: Offset, val hip: Offset, val shoulder: Offset,
    val neckTop: Offset, val head: Offset, val elbow: Offset, val hand: Offset,
    val knee2: Offset, val foot2: Offset,
)

/** Unit vector in screen coordinates (y grows downward). */
private fun dir(deg: Float): Offset {
    val r = Math.toRadians(deg.toDouble())
    return Offset(cos(r).toFloat(), -sin(r).toFloat())
}

private fun solve(p: Pose): Joints {
    val shinV = dir(p.shin) * L_SHIN
    val thighV = dir(p.thigh) * L_THIGH
    val foot: Offset
    val knee: Offset
    val hip: Offset
    if (p.rootAtHip) {
        hip = Offset(p.rootX, p.rootY)
        knee = hip - thighV
        foot = knee - shinV
    } else {
        foot = Offset(p.rootX, p.rootY)
        knee = foot + shinV
        hip = knee + thighV
    }
    val shoulder = hip + dir(p.torso) * L_TORSO
    val neckTop = shoulder + dir(p.neck) * L_NECK
    val head = neckTop + dir(p.neck) * HEAD_R

    val elbow: Offset
    val hand: Offset
    if (p.handX != null && p.handY != null) {
        // Two-bone IK: keep the hand on the target, bend the elbow.
        val target = Offset(p.handX, p.handY)
        val d = target - shoulder
        val dist = d.getDistance().coerceIn(abs(L_UPPER - L_FORE) + 0.001f, L_UPPER + L_FORE - 0.0001f)
        val base = atan2(d.y, d.x)
        val cosA = (L_UPPER * L_UPPER + dist * dist - L_FORE * L_FORE) / (2 * L_UPPER * dist)
        val ang = base + acos(cosA.coerceIn(-1f, 1f))
        elbow = shoulder + Offset(cos(ang), sin(ang)) * L_UPPER
        val toTarget = target - elbow
        val len = toTarget.getDistance().coerceAtLeast(0.0001f)
        hand = elbow + toTarget * (L_FORE / len)
    } else {
        elbow = shoulder + dir(p.upperArm) * L_UPPER
        hand = elbow + dir(p.forearm) * L_FORE
    }

    val knee2: Offset
    val foot2: Offset
    if (p.thigh2 != null && p.shin2 != null) {
        knee2 = hip + dir(p.thigh2) * L_THIGH
        foot2 = knee2 + dir(p.shin2) * L_SHIN
    } else {
        knee2 = knee
        foot2 = foot
    }
    return Joints(foot, knee, hip, shoulder, neckTop, head, elbow, hand, knee2, foot2)
}

/** Looping stick-figure demo of an exercise. */
@Composable
fun ExerciseAnimation(
    pattern: MovePattern,
    equipment: Equipment,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
) {
    val t = if (animate) {
        val transition = rememberInfiniteTransition(label = "exercise")
        val v by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "t",
        )
        v
    } else 0.65f

    val bodyColor = MaterialTheme.colorScheme.primary
    val backColor = bodyColor.copy(alpha = 0.45f)
    val propColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
    val bg = MaterialTheme.colorScheme.surfaceVariant
    val poses = remember(pattern) { Poses.forPattern(pattern) }

    Canvas(modifier.clip(RoundedCornerShape(12.dp)).background(bg)) {
        val s = size.minDimension
        val ox = (size.width - s) / 2f
        val oy = (size.height - s) / 2f
        val map: (Offset) -> Offset = { o -> Offset(ox + o.x * s, oy + o.y * s) }
        val w = s * 0.045f
        val j = solve(mix(poses.first, poses.second, t))

        fun line(c: Color, a: Offset, b: Offset, width: Float = w) =
            drawLine(c, map(a), map(b), strokeWidth = width, cap = StrokeCap.Round)

        // Floor and props
        line(propColor, Offset(.05f, FLOOR), Offset(.95f, FLOOR), w * .35f)
        drawProps(pattern, propColor, w, map)

        // Back leg, then front leg, body, head, arm
        line(backColor, j.hip, j.knee2)
        line(backColor, j.knee2, j.foot2)
        line(bodyColor, j.foot, j.knee)
        line(bodyColor, j.knee, j.hip)
        line(bodyColor, j.hip, j.shoulder)
        line(bodyColor, j.shoulder, j.neckTop)
        drawCircle(bodyColor, HEAD_R * s, map(j.head))
        line(bodyColor, j.shoulder, j.elbow)
        line(bodyColor, j.elbow, j.hand)

        // Equipment in hand
        val hand = map(j.hand)
        when (equipment) {
            Equipment.BARBELL -> drawCircle(propColor, s * 0.06f, hand)
            Equipment.DUMBBELL -> drawRect(
                propColor,
                topLeft = Offset(hand.x - s * 0.04f, hand.y - s * 0.022f),
                size = Size(s * 0.08f, s * 0.044f),
            )
            Equipment.CABLE -> {
                val anchor = if (pattern == MovePattern.ROW) Offset(.97f, .72f) else Offset(.8f, .04f)
                drawLine(propColor, hand, map(anchor), strokeWidth = w * .25f)
            }
            Equipment.MACHINE, Equipment.BODYWEIGHT -> Unit
        }
    }
}

private fun DrawScope.drawProps(pattern: MovePattern, color: Color, w: Float, map: (Offset) -> Offset) {
    fun line(a: Offset, b: Offset, width: Float = w * .5f) =
        drawLine(color, map(a), map(b), strokeWidth = width, cap = StrokeCap.Round)
    when (pattern) {
        MovePattern.BENCH -> {
            line(Offset(.3f, .79f), Offset(.78f, .79f), w * .8f)
            line(Offset(.36f, .79f), Offset(.36f, FLOOR))
            line(Offset(.72f, .79f), Offset(.72f, FLOOR))
        }
        MovePattern.PULL_UP -> line(Offset(.3f, .06f), Offset(.7f, .06f), w * .6f)
        MovePattern.KNEE_EXTENSION -> {
            line(Offset(.22f, .63f), Offset(.6f, .63f), w * .8f)
            line(Offset(.24f, .63f), Offset(.2f, .33f), w * .8f)
            line(Offset(.4f, .63f), Offset(.4f, FLOOR))
        }
        MovePattern.LEG_CURL -> {
            line(Offset(.12f, .655f), Offset(.8f, .655f), w * .8f)
            line(Offset(.18f, .655f), Offset(.18f, FLOOR))
            line(Offset(.74f, .655f), Offset(.74f, FLOOR))
        }
        else -> Unit
    }
}
