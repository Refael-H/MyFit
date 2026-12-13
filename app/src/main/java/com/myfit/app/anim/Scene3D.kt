package com.myfit.app.anim

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * A tiny 3D "mannequin" renderer for exercise demos. Pure Kotlin (no Android types), so the same
 * scene can be drawn by Compose on the phone and by Java2D in a unit test that writes preview PNGs.
 *
 * World: x = forward (the way the person faces), y = up, z = the person's right side.
 * Floor is y = 0. Body height is about 1 unit.
 */

data class V3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: V3) = V3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: V3) = V3(x - o.x, y - o.y, z - o.z)
    operator fun times(k: Float) = V3(x * k, y * k, z * k)
    fun dot(o: V3) = x * o.x + y * o.y + z * o.z
    fun len() = sqrt(dot(this))
    fun norm(): V3 {
        val l = len()
        return if (l < 1e-6f) V3(0f, 1f, 0f) else this * (1f / l)
    }
    fun cross(o: V3) = V3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
}

fun v(x: Float, y: Float, z: Float = 0f) = V3(x, y, z)
fun mid(a: V3, b: V3) = (a + b) * 0.5f
private fun rad(d: Float) = d * PI.toFloat() / 180f

/** Unit vector at angle [a] in the side (x-y) plane (0 = forward, 90 = up), tilted [out] degrees toward side [side]. */
fun dir(a: Float, out: Float = 0f, side: Float = 1f): V3 {
    val ar = rad(a)
    val o = rad(out)
    return V3(cos(ar) * cos(o), sin(ar) * cos(o), side * sin(o))
}

// ---------- Body model ----------

const val THIGH = 0.22f
const val SHIN = 0.21f
const val TORSO = 0.28f
const val NECK = 0.07f
const val HEAD_R = 0.065f
const val UPPER = 0.15f
const val FORE = 0.14f
const val FOOT = 0.075f
const val HIP_W = 0.05f
const val SHOULDER_W = 0.1f

/**
 * One arm. Either forward kinematics ([upper]/[fore] angles plus how far each tilts out to the side),
 * or a hand target ([tx], [ty], with [tOut] extra width beyond the shoulder) solved with [pole] as the elbow direction.
 */
data class Arm(
    val upper: Float = 270f, val fore: Float = 270f,
    val upperOut: Float = 0f, val foreOut: Float = 0f,
    val tx: Float? = null, val ty: Float? = null, val tOut: Float = 0f,
    val pole: V3 = V3(-1f, -0.3f, 0.4f),
    /** Hand target is relative to the chest (moves with the body) instead of fixed in the world. */
    val rel: Boolean = false,
)

/** One leg: forward kinematics (hip→knee, knee→ankle angles) or an ankle target with [pole] as the knee direction. */
data class Leg(
    val thigh: Float = 270f, val shin: Float = 270f, val out: Float = 0f,
    val tx: Float? = null, val ty: Float? = null, val tOut: Float = 0f,
    val foot: Float = 0f,
    val pole: V3 = V3(1f, 0f, 0.15f),
)

enum class Anchor { HIP, FOOT }

/**
 * A whole-body pose. With [Anchor.FOOT], (x, y) is where the near ankle goes (legR must use angles, not targets);
 * with [Anchor.HIP], (x, y) is the pelvis.
 */
data class Pose(
    val x: Float, val y: Float, val anchor: Anchor = Anchor.FOOT,
    val torso: Float = 90f, val neck: Float = 90f,
    val armL: Arm = Arm(), val armR: Arm = armL,
    val legL: Leg = Leg(), val legR: Leg = legL,
)

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun mixN(a: Float?, b: Float?, t: Float) = if (a != null && b != null) mix(a, b, t) else a

private fun mix(a: Arm, b: Arm, t: Float) = Arm(
    mix(a.upper, b.upper, t), mix(a.fore, b.fore, t), mix(a.upperOut, b.upperOut, t), mix(a.foreOut, b.foreOut, t),
    mixN(a.tx, b.tx, t), mixN(a.ty, b.ty, t), mix(a.tOut, b.tOut, t), a.pole, a.rel,
)

private fun mix(a: Leg, b: Leg, t: Float) = Leg(
    mix(a.thigh, b.thigh, t), mix(a.shin, b.shin, t), mix(a.out, b.out, t),
    mixN(a.tx, b.tx, t), mixN(a.ty, b.ty, t), mix(a.tOut, b.tOut, t), mix(a.foot, b.foot, t), a.pole,
)

fun mix(a: Pose, b: Pose, t: Float) = Pose(
    mix(a.x, b.x, t), mix(a.y, b.y, t), a.anchor, mix(a.torso, b.torso, t), mix(a.neck, b.neck, t),
    mix(a.armL, b.armL, t), mix(a.armR, b.armR, t), mix(a.legL, b.legL, t), mix(a.legR, b.legR, t),
)

/** Solved joint positions. Index 0 = left (far) side, 1 = right (near) side. */
class Body(
    val hip: V3, val chest: V3, val neckTop: V3, val head: V3, val nose: V3,
    val hipS: List<V3>, val knee: List<V3>, val ankle: List<V3>, val toe: List<V3>,
    val shoulder: List<V3>, val elbow: List<V3>, val hand: List<V3>,
) {
    val hands get() = mid(hand[0], hand[1])
    val ankles get() = mid(ankle[0], ankle[1])
}

/** Two-bone IK: returns the middle joint. */
private fun ik(root: V3, target: V3, l1: Float, l2: Float, pole: V3): V3 {
    val d = target - root
    val dist = d.len().coerceIn(abs(l1 - l2) + 1e-3f, l1 + l2 - 1e-4f)
    val u = d.norm()
    val pp = (pole - u * pole.dot(u)).norm()
    val a = (l1 * l1 - l2 * l2 + dist * dist) / (2 * dist)
    val h = sqrt((l1 * l1 - a * a).coerceAtLeast(0f))
    return root + u * a + pp * h
}

fun solve(p: Pose): Body {
    val hip = if (p.anchor == Anchor.HIP) V3(p.x, p.y, 0f) else {
        val l = p.legR
        val rel = dir(l.thigh, l.out) * THIGH + dir(l.shin, l.out) * SHIN
        V3(p.x - rel.x, p.y - rel.y, 0f)
    }
    val chest = hip + dir(p.torso) * TORSO
    val neckTop = chest + dir(p.neck) * NECK
    val head = neckTop + dir(p.neck) * HEAD_R
    val nose = head + dir(p.neck - 90f) * (HEAD_R * 0.92f)

    val hipS = ArrayList<V3>(2); val knee = ArrayList<V3>(2); val ankle = ArrayList<V3>(2); val toe = ArrayList<V3>(2)
    val shoulder = ArrayList<V3>(2); val elbow = ArrayList<V3>(2); val hand = ArrayList<V3>(2)
    for (s in floatArrayOf(-1f, 1f)) {
        val leg = if (s < 0) p.legL else p.legR
        val h = hip + V3(0f, 0f, s * HIP_W)
        val k: V3
        val a: V3
        if (leg.tx != null && leg.ty != null) {
            val target = V3(leg.tx, leg.ty, s * (HIP_W + leg.tOut))
            k = ik(h, target, THIGH, SHIN, V3(leg.pole.x, leg.pole.y, leg.pole.z * s))
            a = k + (target - k).norm() * SHIN
        } else {
            k = h + dir(leg.thigh, leg.out, s) * THIGH
            a = k + dir(leg.shin, leg.out, s) * SHIN
        }
        hipS += h; knee += k; ankle += a; toe += a + dir(leg.foot) * FOOT

        val arm = if (s < 0) p.armL else p.armR
        val sh = chest + V3(0f, 0f, s * SHOULDER_W)
        val e: V3
        val hd: V3
        if (arm.tx != null && arm.ty != null) {
            val base = if (arm.rel) V3(chest.x, chest.y, 0f) else V3(0f, 0f, 0f)
            val target = base + V3(arm.tx, arm.ty, s * (SHOULDER_W + arm.tOut))
            e = ik(sh, target, UPPER, FORE, V3(arm.pole.x, arm.pole.y, arm.pole.z * s))
            hd = e + (target - e).norm() * FORE
        } else {
            e = sh + dir(arm.upper, arm.upperOut, s) * UPPER
            hd = e + dir(arm.fore, arm.foreOut, s) * FORE
        }
        shoulder += sh; elbow += e; hand += hd
    }
    return Body(hip, chest, neckTop, head, nose, hipS, knee, ankle, toe, shoulder, elbow, hand)
}

// ---------- Scene items ----------

enum class Role { BODY, PRIMARY, SECONDARY, PAD, FRAME, METAL, PLATE, CABLE }

/** Body parts that can be highlighted when they are the muscles being worked. */
enum class Part { TORSO, SHOULDER, UPPER_ARM, FOREARM, GLUTE, THIGH, SHIN }

sealed interface Item { val bias: Float }
class Cap(val a: V3, val b: V3, val r1: Float, val r2: Float, val role: Role, override val bias: Float = 0f) : Item
class Ball(val c: V3, val r: Float, val role: Role, override val bias: Float = 0f) : Item
class Disc(val c: V3, val n: V3, val r: Float, val role: Role, override val bias: Float = 0f) : Item
class Box(
    val c: V3, val u: V3, val vv: V3, val w: V3, val hx: Float, val hy: Float, val hz: Float,
    val role: Role, override val bias: Float = 0f,
) : Item
class Wire(val a: V3, val b: V3, val width: Float = 0.007f, override val bias: Float = 0f) : Item

/** Collects props for one frame. */
class Props {
    val items = mutableListOf<Item>()
    /** Long props are cut into short pieces so each piece sorts against the body on its own. */
    fun cap(a: V3, b: V3, r: Float, role: Role = Role.METAL, r2: Float = r, bias: Float = 0f) {
        val n = ((b - a).len() / 0.08f).toInt().coerceIn(1, 12)
        for (i in 0 until n) {
            val t0 = i.toFloat() / n
            val t1 = (i + 1).toFloat() / n
            items += Cap(a + (b - a) * t0, a + (b - a) * t1, r + (r2 - r) * t0, r + (r2 - r) * t1, role, bias)
        }
    }
    fun ball(c: V3, r: Float, role: Role = Role.METAL) { items += Ball(c, r, role) }
    fun disc(c: V3, n: V3, r: Float, role: Role = Role.PLATE) { items += Disc(c, n.norm(), r, role) }
    fun wire(a: V3, b: V3) { items += Wire(a, b) }

    /** Axis-aligned box from min/max corners. */
    fun box(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, role: Role = Role.PAD, bias: Float = -0.02f) {
        items += Box(
            V3((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2), V3(1f, 0f, 0f), V3(0f, 1f, 0f), V3(0f, 0f, 1f),
            abs(x1 - x0) / 2, abs(y1 - y0) / 2, abs(z1 - z0) / 2, role, bias,
        )
    }

    /** Box tilted in the side plane: [len] along angle [a], [thick] across it, [width] side to side. */
    fun slab(center: V3, a: Float, len: Float, thick: Float, width: Float, role: Role = Role.PAD, bias: Float = -0.02f) {
        items += Box(center, dir(a), dir(a + 90f), V3(0f, 0f, 1f), len / 2, thick / 2, width / 2, role, bias)
    }

    /** A bar along the side-to-side axis through [c], with plates. */
    fun barbell(c: V3, plateR: Float = 0.1f, half: Float = 0.4f) {
        cap(c + V3(0f, 0f, -half), c, 0.012f)
        cap(c, c + V3(0f, 0f, half), 0.012f)
        for (s in floatArrayOf(-1f, 1f)) {
            disc(c + V3(0f, 0f, s * (half - 0.11f)), V3(0f, 0f, 1f), plateR)
            disc(c + V3(0f, 0f, s * (half - 0.08f)), V3(0f, 0f, 1f), plateR * 0.78f)
            cap(c + V3(0f, 0f, s * (half - 0.125f)), c + V3(0f, 0f, s * (half - 0.14f)), 0.022f)
        }
    }

    /** A dumbbell held at [c], handle along [axis]. */
    fun dumbbell(c: V3, axis: V3 = V3(0f, 0f, 1f)) {
        val a = axis.norm()
        cap(c - a * 0.065f, c + a * 0.065f, 0.011f)
        for (s in floatArrayOf(-1f, 1f)) {
            disc(c + a * (s * 0.055f), a, 0.042f)
            disc(c + a * (s * 0.075f), a, 0.036f)
        }
    }

    fun pulley(c: V3) {
        disc(c, V3(0f, 0f, 1f), 0.035f, Role.METAL)
    }
}

/** Builds the body as rounded, tapered limbs. Parts in [hi] are drawn in their highlight role. */
fun bodyItems(b: Body, hi: Map<Part, Role> = emptyMap()): List<Item> {
    val out = mutableListOf<Item>()
    fun r(p: Part) = hi[p] ?: Role.BODY
    val up = (b.chest - b.hip).norm()
    val back = V3(-up.y, up.x, 0f)
    for (i in 0..1) {
        out += Cap(b.hipS[i], b.knee[i], 0.058f, 0.044f, r(Part.THIGH))
        out += Cap(b.knee[i], b.ankle[i], 0.044f, 0.03f, r(Part.SHIN))
        out += Cap(b.ankle[i], b.toe[i], 0.03f, 0.022f, Role.BODY)
        out += Ball(b.hipS[i] + back * 0.035f - up * 0.015f, 0.06f, r(Part.GLUTE), bias = -0.001f)
        out += Cap(b.shoulder[i], b.elbow[i], 0.042f, 0.033f, r(Part.UPPER_ARM))
        out += Cap(b.elbow[i], b.hand[i], 0.033f, 0.026f, r(Part.FOREARM))
        out += Ball(b.hand[i], 0.03f, Role.BODY)
        out += Ball(b.shoulder[i], 0.048f, r(Part.SHOULDER))
    }
    out += Cap(b.hip, b.chest, 0.078f, 0.09f, r(Part.TORSO), bias = 0.001f)
    out += Cap(b.chest, b.neckTop, 0.036f, 0.034f, Role.BODY)
    out += Ball(b.head, HEAD_R, Role.BODY, bias = 0.002f)
    out += Ball(b.nose, 0.016f, Role.BODY, bias = 0.003f)
    return out
}

// ---------- Camera ----------

class Cam(yawDeg: Float, pitchDeg: Float) {
    private val cy = cos(rad(yawDeg))
    private val sy = sin(rad(yawDeg))
    private val cp = cos(rad(pitchDeg))
    private val sp = sin(rad(pitchDeg))

    /** Returns (screen x, screen y up, depth toward the viewer). Orthographic. */
    fun proj(p: V3): V3 {
        val xr = p.x * cy - p.z * sy
        val zr = p.x * sy + p.z * cy
        return V3(xr, p.y * cp - zr * sp, zr * cp + p.y * sp)
    }
}

// ---------- 2D output ----------

/** A paint: flat, a 3-stop linear gradient (x0,y0 → x1,y1) or a 3-stop radial gradient (centre x0,y0, radius r). */
class Paint2(val kind: Int, val colors: IntArray, val x0: Float, val y0: Float, val x1: Float = 0f, val y1: Float = 0f, val r: Float = 0f) {
    companion object {
        const val FLAT = 0
        const val LINEAR = 1
        const val RADIAL = 2
        fun flat(c: Int) = Paint2(FLAT, intArrayOf(c), 0f, 0f)
    }
}

sealed interface Prim
class PolyPrim(val xs: FloatArray, val ys: FloatArray, val paint: Paint2, val stroke: Int? = null, val strokeW: Float = 0f) : Prim
class CirclePrim(val cx: Float, val cy: Float, val r: Float, val paint: Paint2) : Prim
class LinePrim(val x0: Float, val y0: Float, val x1: Float, val y1: Float, val w: Float, val color: Int) : Prim

/** Colours for the scene, as ARGB ints. */
class Palette(
    val body: Int, val primary: Int, val secondary: Int, val pad: Int, val frame: Int, val metal: Int, val plate: Int, val cable: Int,
    val floor: Int, val shadow: Int,
)

fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b

fun lerpColor(c1: Int, c2: Int, t: Float): Int {
    val tt = t.coerceIn(0f, 1f)
    fun ch(c: Int, s: Int) = (c shr s) and 0xFF
    fun m(s: Int) = (ch(c1, s) + (ch(c2, s) - ch(c1, s)) * tt).toInt().coerceIn(0, 255)
    return argb(m(24), m(16), m(8), m(0))
}

private const val WHITE = -0x1
private const val BLACK = -0x1000000
private fun light(c: Int) = lerpColor(c, WHITE or (c and BLACK), 0.32f)
private fun dark(c: Int) = lerpColor(c, BLACK or (c and BLACK), 0.42f)

/** One exercise demo: two key poses, a camera angle, and the equipment drawn around the body. */
class Demo(
    val a: Pose,
    val b: Pose,
    val yaw: Float = 30f,
    val pitch: Float = 12f,
    val props: Props.(Body) -> Unit = {},
) {
    val cam = Cam(yaw, pitch)

    fun items(t: Float, hi: Map<Part, Role> = emptyMap()): List<Item> {
        val body = solve(mix(a, b, t))
        val p = Props()
        p.props(body)
        return bodyItems(body, hi) + p.items
    }

    /** Screen-space bounds over the whole movement, so the figure never leaves the frame. */
    val bounds: FloatArray by lazy {
        var minX = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE; var minY = Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        fun add(p: V3, r: Float) {
            val q = cam.proj(p)
            minX = min(minX, q.x - r); maxX = max(maxX, q.x + r); minY = min(minY, q.y - r); maxY = max(maxY, q.y + r)
        }
        for (t in floatArrayOf(0f, 0.5f, 1f)) for (it in items(t)) when (it) {
            is Cap -> { add(it.a, it.r1); add(it.b, it.r2) }
            is Ball -> add(it.c, it.r)
            is Disc -> add(it.c, it.r)
            is Box -> add(it.c, max(it.hx, max(it.hy, it.hz)))
            is Wire -> { add(it.a, 0f); add(it.b, 0f) }
        }
        add(V3((minX + maxX) / 2, 0f, 0f), 0f)
        floatArrayOf(minX, minY, maxX, maxY)
    }
}

/**
 * Renders one frame of [demo] at time [t] (0..1) into a [w]×[h] pixel box.
 * Returns primitives in back-to-front order.
 */
fun render(demo: Demo, t: Float, w: Float, h: Float, pal: Palette, hi: Map<Part, Role> = emptyMap()): List<Prim> {
    val cam = demo.cam
    val bb = demo.bounds
    val pad = 0.08f
    val bw = bb[2] - bb[0]
    val bh = bb[3] - bb[1]
    val k = min(w * (1 - 2 * pad) / bw, h * (1 - 2 * pad) / bh)
    val ox = (w - bw * k) / 2
    val oy = (h - bh * k) / 2
    fun sx(q: V3) = ox + (q.x - bb[0]) * k
    fun sy(q: V3) = oy + (bb[3] - q.y) * k

    val items = demo.items(t, hi)
    val out = mutableListOf<Prim>()

    // Floor plane and contact shadow.
    run {
        val hipBody = solve(mix(demo.a, demo.b, t))
        val cx = hipBody.hip.x
        val corners = listOf(V3(cx - 1.2f, 0f, -0.7f), V3(cx + 1.2f, 0f, -0.7f), V3(cx + 1.2f, 0f, 0.7f), V3(cx - 1.2f, 0f, 0.7f))
            .map { cam.proj(it) }
        out += PolyPrim(corners.map { sx(it) }.toFloatArray(), corners.map { sy(it) }.toFloatArray(), Paint2.flat(pal.floor))
        val sc = V3(mid(hipBody.ankles, hipBody.hip).x, 0f, 0f)
        val ring = (0 until 24).map { i ->
            val a = i / 24f * 2 * PI.toFloat()
            cam.proj(sc + V3(cos(a) * 0.3f, 0f, sin(a) * 0.2f))
        }
        out += PolyPrim(ring.map { sx(it) }.toFloatArray(), ring.map { sy(it) }.toFloatArray(), Paint2.flat(pal.shadow))
    }

    fun depthOf(it: Item): Float = when (it) {
        is Cap -> (cam.proj(it.a).z + cam.proj(it.b).z) / 2
        is Ball -> cam.proj(it.c).z
        is Disc -> cam.proj(it.c).z
        is Box -> cam.proj(it.c).z
        is Wire -> (cam.proj(it.a).z + cam.proj(it.b).z) / 2
    } + it.bias

    val withDepth = items.map { it to depthOf(it) }
    val dMin = withDepth.minOf { it.second }
    val dMax = withDepth.maxOf { it.second }
    fun tint(base: Int, d: Float): Int {
        val f = if (dMax - dMin < 1e-4f) 1f else (d - dMin) / (dMax - dMin)
        return lerpColor(dark(base), base, 0.45f + 0.55f * f)
    }
    fun base(role: Role) = when (role) {
        Role.BODY -> pal.body; Role.PRIMARY -> pal.primary; Role.SECONDARY -> pal.secondary; Role.PAD -> pal.pad; Role.FRAME -> pal.frame
        Role.METAL -> pal.metal; Role.PLATE -> pal.plate; Role.CABLE -> pal.cable
    }

    // Light comes from the upper left of the screen.
    val lx = -0.45f
    val ly = -0.89f

    for ((it, d) in withDepth.sortedBy { it.second }) when (it) {
        is Cap -> {
            val pa = cam.proj(it.a); val pb = cam.proj(it.b)
            val ax = sx(pa); val ay = sy(pa); val bx = sx(pb); val by = sy(pb)
            val r1 = it.r1 * k; val r2 = it.r2 * k
            val c = tint(base(it.role), d)
            val dx = bx - ax; val dy = by - ay
            val len = sqrt(dx * dx + dy * dy)
            var nx = if (len < 0.5f) 0f else -dy / len
            var ny = if (len < 0.5f) -1f else dx / len
            if (nx * lx + ny * ly < 0) { nx = -nx; ny = -ny }
            val rm = (r1 + r2) / 2
            val mx = (ax + bx) / 2; val my = (ay + by) / 2
            val paint = Paint2(Paint2.LINEAR, intArrayOf(light(c), c, dark(c)), mx + nx * rm, my + ny * rm, mx - nx * rm, my - ny * rm)
            if (len >= 0.5f) {
                // Outline of a tapered capsule: the two tangent edges.
                val ux = dx / len; val uy = dy / len
                val px = -uy; val py = ux
                out += PolyPrim(
                    floatArrayOf(ax + px * r1, bx + px * r2, bx - px * r2, ax - px * r1),
                    floatArrayOf(ay + py * r1, by + py * r2, by - py * r2, ay - py * r1),
                    paint,
                )
            }
            out += CirclePrim(ax, ay, r1, paint)
            out += CirclePrim(bx, by, r2, paint)
        }
        is Ball -> {
            val p = cam.proj(it.c)
            val c = tint(base(it.role), d)
            val r = it.r * k
            out += CirclePrim(
                sx(p), sy(p), r,
                Paint2(Paint2.RADIAL, intArrayOf(light(c), c, dark(c)), sx(p) + lx * r * 0.45f, sy(p) + ly * r * 0.45f, r = r * 1.5f),
            )
        }
        is Disc -> {
            val n = it.n
            val helper = if (abs(n.y) < 0.9f) V3(0f, 1f, 0f) else V3(1f, 0f, 0f)
            val u = n.cross(helper).norm()
            val vv = n.cross(u).norm()
            val pts = (0 until 24).map { i ->
                val a = i / 24f * 2 * PI.toFloat()
                cam.proj(it.c + u * (cos(a) * it.r) + vv * (sin(a) * it.r))
            }
            val c = tint(base(it.role), d)
            val xs = pts.map { sx(it) }.toFloatArray()
            val ys = pts.map { sy(it) }.toFloatArray()
            val cx = xs.average().toFloat(); val cy = ys.average().toFloat()
            val r = it.r * k
            out += PolyPrim(
                xs, ys,
                Paint2(Paint2.LINEAR, intArrayOf(light(c), c, dark(c)), cx + lx * r, cy + ly * r, cx - lx * r, cy - ly * r),
                stroke = dark(c), strokeW = max(1f, r * 0.08f),
            )
        }
        is Box -> {
            val c = tint(base(it.role), d)
            val faces = listOf(
                it.u to it.hx, it.u * -1f to it.hx, it.vv to it.hy, it.vv * -1f to it.hy, it.w to it.hz, it.w * -1f to it.hz,
            )
            for ((n, hn) in faces) {
                val facing = cam.proj(n).z
                if (facing <= 0.001f) continue
                // The two axes spanning this face.
                val axes = listOf(it.u to it.hx, it.vv to it.hy, it.w to it.hz).filter { abs(it.first.dot(n)) < 0.5f }
                val (e1, h1) = axes[0]; val (e2, h2) = axes[1]
                val fc = it.c + n * hn
                val corners = listOf(
                    fc + e1 * h1 + e2 * h2, fc - e1 * h1 + e2 * h2, fc - e1 * h1 - e2 * h2, fc + e1 * h1 - e2 * h2,
                ).map { cam.proj(it) }
                val lum = (0.62f + 0.3f * n.y + 0.12f * cam.proj(n).x * -1f).coerceIn(0.35f, 1.1f)
                val fcol = if (lum > 1f) lerpColor(c, WHITE or (c and BLACK), (lum - 1f) * 2f) else lerpColor(dark(c), c, (lum - 0.35f) / 0.65f)
                out += PolyPrim(
                    corners.map { sx(it) }.toFloatArray(), corners.map { sy(it) }.toFloatArray(),
                    Paint2.flat(fcol), stroke = dark(c), strokeW = max(1f, k * 0.003f),
                )
            }
        }
        is Wire -> {
            val pa = cam.proj(it.a); val pb = cam.proj(it.b)
            out += LinePrim(sx(pa), sy(pa), sx(pb), sy(pb), max(1.5f, it.width * k), pal.cable)
        }
    }
    return out
}
