package com.myfit.app.anim

import com.myfit.app.domain.Exercise
import com.myfit.app.domain.Muscle

/**
 * One demo per exercise id. Poses are written in world units (body ≈ 1 tall), angles in degrees:
 * 0 = forward, 90 = up, 180 = back, 270 = down. Legs: hip→knee, knee→ankle. Arms: shoulder→elbow, elbow→hand.
 */
object Demos {

    private val hang = Arm(270f, 270f, upperOut = 6f, foreOut = 4f)

    private val all: Map<String, Demo> by lazy { build() }

    fun forId(id: String): Demo = all[id] ?: all.getValue("curl")

    /** Worked muscles to colour on the figure: main muscle strong, helpers lighter. */
    fun highlight(ex: Exercise): Map<Part, Role> {
        val m = mutableMapOf<Part, Role>()
        ex.secondary.forEach { mu -> partsOf(mu).forEach { m[it] = Role.SECONDARY } }
        partsOf(ex.primary).forEach { m[it] = Role.PRIMARY }
        return m
    }

    private fun partsOf(m: Muscle): List<Part> = when (m) {
        Muscle.CHEST, Muscle.BACK, Muscle.CORE -> listOf(Part.TORSO)
        Muscle.SHOULDERS -> listOf(Part.SHOULDER)
        Muscle.BICEPS, Muscle.TRICEPS -> listOf(Part.UPPER_ARM)
        Muscle.QUADS, Muscle.HAMSTRINGS -> listOf(Part.THIGH)
        Muscle.GLUTES -> listOf(Part.GLUTE)
        Muscle.CALVES -> listOf(Part.SHIN)
    }

    val ids: Set<String> get() = all.keys

    private fun build(): Map<String, Demo> = mapOf(

        "chest_press" to run {
            fun pose(x: Float) = Pose(
                0f, 0.3f, Anchor.HIP, torso = 98f, neck = 95f,
                armL = Arm(tx = x, ty = 0.6f, tOut = 0.09f, pole = v(-0.3f, -1f, 1f)),
                legL = Leg(0f, 272f),
            )
            Demo(pose(0.07f), pose(0.28f), yaw = 34f) { b ->
                box(-0.14f, 0.195f, -0.15f, 0.14f, 0.222f, 0.15f)
                box(-0.16f, 0.3f, -0.14f, -0.11f, 0.8f, 0.14f)
                cap(v(0f, 0.195f), v(0f, 0f), 0.022f, Role.FRAME)
                box(-0.32f, 0f, -0.06f, -0.24f, 0.98f, 0.06f, Role.FRAME, bias = -0.3f)
                for (i in 0..1) {
                    val h = b.hand[i]
                    cap(h + v(0f, -0.05f), h + v(0f, 0.05f), 0.016f, Role.FRAME)
                    cap(h + v(0f, -0.05f), v(-0.05f, 0.45f, h.z * 1.5f), 0.012f, Role.FRAME)
                    cap(v(-0.05f, 0.45f, h.z * 1.5f), v(-0.3f, 0.45f, h.z * 1.5f), 0.012f, Role.FRAME)
                }
            }
        },

        "hammer_curl" to Demo(
            Pose(0f, 0f, torso = 89f, armL = Arm(272f, -88f, 5f, 5f)),
            Pose(0f, 0f, torso = 89f, armL = Arm(278f, 78f, 5f, 3f)),
            yaw = 32f,
        ) { b ->
            for (i in 0..1) {
                val f = (b.hand[i] - b.elbow[i]).norm()
                dumbbell(b.hand[i], v(-f.y, f.x, 0f))
            }
        },

        "db_overhead_ext" to Demo(
            Pose(0f, 0f, torso = 90f, armL = Arm(96f, 252f, 12f, -16f)),
            Pose(0f, 0f, torso = 90f, armL = Arm(94f, 92f, 12f, -14f)),
            yaw = 36f,
        ) { b ->
            val axis = (b.hands - mid(b.elbow[0], b.elbow[1])).norm()
            dumbbell(b.hands + axis * 0.03f, axis)
        },

        "cable_lateral_raise" to Demo(
            Pose(0f, 0f, torso = 88f, armL = Arm(250f, 320f, 28f, -30f), armR = Arm(270f, 270f, 8f, 8f)),
            Pose(0f, 0f, torso = 88f, armL = Arm(250f, 320f, 28f, -30f), armR = Arm(270f, 272f, 80f, 74f)),
            yaw = 78f, pitch = 10f,
        ) { b ->
            box(-0.05f, 0f, -0.5f, 0.05f, 1.0f, -0.4f, Role.FRAME, bias = -0.3f)
            val pulley = v(0f, 0.08f, -0.38f)
            pulley(pulley)
            cap(b.hand[1] + v(0f, -0.02f), b.hand[1] + v(0f, 0.02f), 0.014f)
            wire(b.hand[1], pulley)
        },

        "rear_delt_fly" to Demo(
            Pose(0f, 0f, torso = 20f, neck = 0f, legL = Leg(288f, 266f), armL = Arm(270f, 270f, 6f, 4f)),
            Pose(0f, 0f, torso = 20f, neck = 0f, legL = Leg(288f, 266f), armL = Arm(270f, 272f, 80f, 72f)),
            yaw = 55f, pitch = 14f,
        ) { b -> for (i in 0..1) dumbbell(b.hand[i], v(1f, 0f, 0f)) },

        "squat" to run {
            val grip = Arm(tx = -0.07f, ty = 0.0f, tOut = 0.12f, pole = v(-0.2f, -1f, 0.6f), rel = true)
            Demo(
                Pose(0f, 0f, torso = 84f, neck = 88f, armL = grip, legL = Leg(out = 4f)),
                Pose(0f, 0f, torso = 50f, neck = 72f, armL = grip.copy(tx = -0.05f, ty = 0.04f), legL = Leg(350f, 250f, out = 10f)),
                yaw = 32f,
            ) { b -> barbell(b.hands, plateR = 0.11f) }
        },

        "goblet_squat" to Demo(
            Pose(0f, 0f, torso = 86f, armL = Arm(285f, 100f, 18f, -28f), legL = Leg(out = 5f)),
            Pose(0f, 0f, torso = 66f, neck = 78f, armL = Arm(300f, 115f, 18f, -28f), legL = Leg(352f, 252f, out = 14f)),
            yaw = 32f,
        ) { b ->
            val c = b.hands + v(0.02f, 0.02f)
            dumbbell(c, v(0f, 1f, 0f))
        },

        "leg_press" to run {
            val hip = v(0f, 0.3f)
            val bent = hip + dir(42f) * 0.24f
            val straight = hip + dir(42f) * 0.405f
            fun pose(f: V3) = Pose(
                hip.x, hip.y, Anchor.HIP, torso = 138f, neck = 112f,
                armL = Arm(300f, 340f, 18f, 0f),
                legL = Leg(tx = f.x, ty = f.y, tOut = 0.03f, foot = 132f, pole = v(-0.3f, 1f, 0.25f)),
            )
            Demo(pose(bent), pose(straight), yaw = 12f, pitch = 10f) { b ->
                // Seat, back pad and base frame.
                box(-0.16f, 0.195f, -0.17f, 0.08f, 0.225f, 0.17f)
                slab(hip + dir(138f) * 0.2f + dir(228f) * 0.1f, 138f, 0.38f, 0.04f, 0.34f)
                box(-0.5f, 0f, -0.25f, 0.7f, 0.04f, 0.25f, Role.FRAME, bias = -0.3f)
                cap(v(-0.04f, 0.195f), v(-0.04f, 0.04f), 0.02f, Role.FRAME)
                // Rails along the sled path.
                for (s in floatArrayOf(-1f, 1f)) {
                    val off = dir(312f) * 0.12f + v(0f, 0f, s * 0.24f)
                    cap(hip + dir(42f) * 0.12f + off, hip + dir(42f) * 0.72f + off, 0.01f, Role.FRAME)
                    cap(hip + dir(42f) * 0.12f + off, v((hip + dir(42f) * 0.12f + off).x, 0.04f, s * 0.24f), 0.014f, Role.FRAME)
                }
                // Sled plate under the feet, with weight plates on its sides.
                val sole = b.ankles + dir(42f) * 0.03f + dir(132f) * 0.04f
                slab(sole, 132f, 0.22f, 0.025f, 0.36f, Role.METAL, bias = -0.01f)
                // Handles by the hips.
                for (i in 0..1) cap(b.hand[i] + v(0f, -0.03f), b.hand[i] + v(0f, -0.12f), 0.012f, Role.FRAME)
            }
        },

        "rdl" to Demo(
            Pose(0f, 0f, torso = 88f, armL = hang, legL = Leg(272f, 268f)),
            Pose(0f, 0f, torso = 18f, neck = -8f, armL = hang, legL = Leg(290f, 266f)),
            yaw = 28f,
        ) { b -> barbell(b.hands, plateR = 0.11f) },

        "deadlift" to Demo(
            Pose(0f, 0f, torso = 25f, neck = 18f, armL = hang, legL = Leg(330f, 255f)),
            Pose(0f, 0f, torso = 90f, armL = hang, legL = Leg(270f, 270f)),
            yaw = 28f,
        ) { b -> barbell(b.hands, plateR = 0.12f) },

        "lunge" to run {
            fun pose(hy: Float) = Pose(
                0f, hy, Anchor.HIP, torso = 90f, armL = hang,
                legL = Leg(tx = -0.2f, ty = 0.06f, tOut = 0.01f, foot = 330f, pole = v(0.3f, -1f, 0f)),
                legR = Leg(tx = 0.17f, ty = 0.03f, tOut = 0.01f, pole = v(1f, 0.2f, 0f)),
            )
            Demo(pose(0.41f), pose(0.25f), yaw = 30f) { b ->
                for (i in 0..1) dumbbell(b.hand[i] + v(0f, -0.01f), v(1f, 0f, 0f))
            }
        },

        // Face down, so the head is toward +x: that way the knees bend up behind the body.
        "leg_curl" to Demo(
            Pose(0f, 0.36f, Anchor.HIP, torso = 0f, neck = 15f, armL = Arm(312f, 5f, 22f, 0f), legL = Leg(180f, 180f, foot = 250f)),
            Pose(0f, 0.36f, Anchor.HIP, torso = 0f, neck = 15f, armL = Arm(312f, 5f, 22f, 0f), legL = Leg(180f, 75f, foot = 145f)),
            yaw = 26f, pitch = 16f,
        ) { b ->
            box(-0.24f, 0.24f, -0.14f, 0.42f, 0.28f, 0.14f)
            box(-0.2f, 0f, -0.08f, 0.38f, 0.24f, 0.08f, Role.FRAME, bias = -0.3f)
            val roller = b.ankles + (b.ankles - b.knee[1]).norm().let { v(it.y, -it.x) } * 0.045f
            cap(v(roller.x, roller.y, -0.13f), v(roller.x, roller.y, 0.13f), 0.035f, Role.PAD)
            cap(v(b.knee[1].x, 0.3f, 0.17f), v(roller.x, roller.y, 0.17f), 0.012f, Role.FRAME)
            for (i in 0..1) cap(b.hand[i] + v(0f, 0f, -0.03f), b.hand[i] + v(0f, 0f, 0.03f), 0.014f, Role.FRAME)
        },

        // Angles keep counting past 360 so the shin swings forward and up, not backwards through the knee.
        "leg_extension" to Demo(
            Pose(0f, 0.34f, Anchor.HIP, torso = 98f, neck = 94f, armL = Arm(270f, 300f, 16f, 0f), legL = Leg(0f, 275f, foot = 0f)),
            Pose(0f, 0.34f, Anchor.HIP, torso = 98f, neck = 94f, armL = Arm(270f, 300f, 16f, 0f), legL = Leg(0f, 356f, foot = 81f)),
            yaw = 30f,
        ) { b ->
            box(-0.08f, 0.24f, -0.16f, 0.2f, 0.27f, 0.16f)
            box(-0.14f, 0.3f, -0.15f, -0.09f, 0.72f, 0.15f)
            cap(v(0.02f, 0.24f), v(0.02f, 0f), 0.022f, Role.FRAME)
            box(-0.2f, 0f, -0.15f, 0.25f, 0.03f, 0.15f, Role.FRAME, bias = -0.3f)
            val sv = (b.ankles - b.knee[1]).norm()
            val roller = b.ankles + v(sv.y * -1f, sv.x) * 0.045f
            cap(v(roller.x, roller.y, -0.13f), v(roller.x, roller.y, 0.13f), 0.035f, Role.PAD)
            cap(v(b.knee[1].x, b.knee[1].y, 0.17f), v(roller.x, roller.y, 0.17f), 0.012f, Role.FRAME)
            for (i in 0..1) cap(b.hand[i], b.hand[i] + v(0f, -0.06f), 0.012f, Role.FRAME)
        },

        "calf_raise" to Demo(
            Pose(0f, 0.075f, torso = 90f, armL = Arm(280f, 88f, 22f, 0f), legL = Leg(foot = 15f)),
            Pose(0.015f, 0.14f, torso = 90f, armL = Arm(280f, 88f, 22f, 0f), legL = Leg(foot = -40f)),
            yaw = 30f,
        ) { b ->
            box(0.04f, 0f, -0.2f, 0.18f, 0.085f, 0.2f, Role.FRAME)
            val pad = b.chest + v(0f, 0.05f)
            cap(pad + v(0f, 0f, -0.2f), pad + v(0f, 0f, 0.2f), 0.035f, Role.PAD)
            for (s in floatArrayOf(-1f, 1f)) cap(pad + v(-0.12f, 0f, s * 0.2f), v(pad.x - 0.12f, 0f, s * 0.2f), 0.016f, Role.FRAME)
            cap(pad + v(0f, 0f, -0.2f), pad + v(-0.12f, 0f, -0.2f), 0.016f, Role.FRAME)
            cap(pad + v(0f, 0f, 0.2f), pad + v(-0.12f, 0f, 0.2f), 0.016f, Role.FRAME)
        },

        "bench" to benchPress(barbell = true, incline = false),
        "db_bench" to benchPress(barbell = false, incline = false),
        "incline_db" to benchPress(barbell = false, incline = true),

        "pushup" to Demo(
            Pose(-0.38f, 0.07f, torso = 22f, neck = 22f, legL = Leg(202f, 202f, foot = 292f),
                armL = Arm(tx = 0.3f, ty = 0.03f, tOut = 0.06f, pole = v(-1f, 0.6f, 0.8f))),
            Pose(-0.38f, 0.075f, torso = 7f, neck = 8f, legL = Leg(187f, 187f, foot = 277f),
                armL = Arm(tx = 0.3f, ty = 0.03f, tOut = 0.06f, pole = v(-1f, 0.6f, 0.8f))),
            yaw = 26f, pitch = 14f,
        ),

        "ohp" to Demo(
            Pose(0f, 0f, torso = 91f, armL = Arm(tx = 0.1f, ty = 0.72f, tOut = 0.1f, pole = v(0.4f, -1f, 0.5f))),
            Pose(0f, 0f, torso = 94f, armL = Arm(tx = 0.02f, ty = 1.0f, tOut = 0.1f, pole = v(0.4f, -1f, 0.5f))),
            yaw = 32f,
        ) { b -> barbell(b.hands, plateR = 0.1f) },

        "db_shoulder_press" to run {
            fun pose(tx: Float, ty: Float, out: Float) = Pose(
                0f, 0.34f, Anchor.HIP, torso = 92f,
                armL = Arm(tx = tx, ty = ty, tOut = out, pole = v(0f, -1f, 1f)),
                legL = Leg(tx = 0.25f, ty = 0.03f, tOut = 0.07f, pole = v(1f, 1f, 0f)),
            )
            Demo(pose(0.02f, 0.72f, 0.15f), pose(0f, 0.98f, 0.05f), yaw = 34f) { b ->
                box(-0.12f, 0.235f, -0.15f, 0.14f, 0.265f, 0.15f)
                box(-0.15f, 0.3f, -0.14f, -0.1f, 0.78f, 0.14f)
                cap(v(0.01f, 0.235f), v(0.01f, 0f), 0.022f, Role.FRAME)
                for (i in 0..1) dumbbell(b.hand[i], v(0f, 0f, 1f))
            }
        },

        "lateral_raise" to Demo(
            Pose(0f, 0f, torso = 88f, armL = Arm(270f, 270f, 8f, 8f)),
            Pose(0f, 0f, torso = 88f, armL = Arm(270f, 272f, 82f, 76f)),
            yaw = 78f, pitch = 10f,
        ) { b -> for (i in 0..1) dumbbell(b.hand[i], v(1f, 0f, 0f)) },

        "row" to Demo(
            Pose(0f, 0f, torso = 28f, neck = 12f, legL = Leg(290f, 268f), armL = Arm(tx = 0.18f, ty = 0.26f, tOut = 0.08f, pole = v(-1f, 1f, 0.3f))),
            Pose(0f, 0f, torso = 28f, neck = 12f, legL = Leg(290f, 268f), armL = Arm(tx = 0.1f, ty = 0.45f, tOut = 0.08f, pole = v(-1f, 1f, 0.3f))),
            yaw = 28f,
        ) { b -> barbell(b.hands, plateR = 0.11f) },

        "db_row" to run {
            fun pose(row: Arm) = Pose(
                0f, 0.4f, Anchor.HIP, torso = 10f, neck = -2f,
                armL = Arm(tx = 0.3f, ty = 0.25f, tOut = 0f, pole = v(-1f, 0f, 0f)),
                armR = row,
                legL = Leg(tx = -0.2f, ty = 0.25f, tOut = 0f, foot = 180f, pole = v(1f, -1f, 0f)),
                legR = Leg(tx = -0.1f, ty = 0.03f, tOut = 0.04f, pole = v(1f, 0f, 0f)),
            )
            Demo(pose(Arm(272f, 270f)), pose(Arm(158f, 266f)), yaw = 22f, pitch = 14f) { b ->
                box(-0.32f, 0.19f, -0.26f, 0.4f, 0.225f, -0.01f)
                for (x in floatArrayOf(-0.25f, 0.32f)) cap(v(x, 0.19f, -0.135f), v(x, 0f, -0.135f), 0.018f, Role.FRAME)
                dumbbell(b.hand[1], v(1f, 0f, 0f))
            }
        },

        "cable_row" to run {
            fun pose(torso: Float, hx: Float, hy: Float) = Pose(
                0f, 0.24f, Anchor.HIP, torso = torso, neck = torso,
                armL = Arm(tx = hx, ty = hy, tOut = -0.05f, pole = v(-1f, -0.4f, 0.4f)),
                legL = Leg(tx = 0.4f, ty = 0.2f, tOut = 0.03f, foot = 95f, pole = v(0.2f, 1f, 0.2f)),
            )
            Demo(pose(72f, 0.37f, 0.42f), pose(96f, 0.12f, 0.36f), yaw = 32f) { b ->
                box(-0.22f, 0.145f, -0.13f, 0.24f, 0.17f, 0.13f)
                box(-0.18f, 0f, -0.06f, 0.2f, 0.145f, 0.06f, Role.FRAME, bias = -0.3f)
                box(0.43f, 0.08f, -0.15f, 0.46f, 0.32f, 0.15f, Role.METAL)
                box(0.56f, 0f, -0.08f, 0.66f, 0.95f, 0.08f, Role.FRAME, bias = -0.2f)
                val pulley = v(0.53f, 0.36f)
                pulley(pulley)
                val handle = b.hands + v(0.03f, 0f)
                cap(b.hand[0], b.hand[1], 0.014f, Role.METAL)
                cap(handle, b.hands, 0.01f)
                wire(handle, pulley)
            }
        },

        "lat_pulldown" to run {
            fun pose(tx: Float, ty: Float) = Pose(
                0f, 0.28f, Anchor.HIP, torso = 100f, neck = 95f,
                armL = Arm(tx = tx, ty = ty, tOut = 0.2f, pole = v(0f, -1f, 1f)),
                legL = Leg(0f, 270f),
            )
            Demo(pose(0f, 0.86f), pose(0.06f, 0.6f), yaw = 34f) { b ->
                box(-0.14f, 0.18f, -0.15f, 0.14f, 0.205f, 0.15f)
                cap(v(0.02f, 0.18f), v(0.02f, 0f), 0.022f, Role.FRAME)
                cap(v(0.2f, 0.38f, -0.15f), v(0.2f, 0.38f, 0.15f), 0.035f, Role.PAD)
                box(-0.36f, 0f, -0.06f, -0.28f, 1.12f, 0.06f, Role.FRAME, bias = -0.3f)
                cap(v(-0.32f, 1.1f), v(0.04f, 1.1f), 0.02f, Role.FRAME)
                val pulley = v(0.03f, 1.06f)
                pulley(pulley)
                val bar = b.hands
                cap(bar + v(0f, 0f, -0.38f), bar, 0.012f)
                cap(bar, bar + v(0f, 0f, 0.38f), 0.012f)
                wire(bar, pulley)
            }
        },

        "pullup" to Demo(
            Pose(-0.02f, 0.46f, Anchor.HIP, torso = 92f, neck = 92f, legL = Leg(285f, 230f),
                armL = Arm(tx = 0.02f, ty = 1.02f, tOut = 0.16f, pole = v(0.3f, -1f, 0.6f))),
            Pose(-0.02f, 0.7f, Anchor.HIP, torso = 92f, neck = 95f, legL = Leg(285f, 230f),
                armL = Arm(tx = 0.02f, ty = 1.02f, tOut = 0.16f, pole = v(0.3f, -1f, 0.6f))),
            yaw = 30f, pitch = 8f,
        ) { _ ->
            cap(v(0.02f, 1.02f, -0.46f), v(0.02f, 1.02f, 0f), 0.014f)
            cap(v(0.02f, 1.02f, 0f), v(0.02f, 1.02f, 0.46f), 0.014f)
            for (s in floatArrayOf(-1f, 1f)) cap(v(0.02f, 1.02f, s * 0.46f), v(0.02f, 0f, s * 0.46f), 0.018f, Role.FRAME)
        },

        "face_pull" to run {
            fun pose(torso: Float, arm: Arm) = Pose(0f, 0f, torso = torso, armL = arm)
            Demo(
                pose(92f, Arm(tx = 0.3f, ty = 0.74f, tOut = -0.06f, pole = v(-0.3f, -1f, 0.5f))),
                pose(96f, Arm(tx = 0.03f, ty = 0.84f, tOut = 0.08f, pole = v(-0.6f, 0.15f, 1f))),
                yaw = 48f, pitch = 12f,
            ) { b ->
                box(0.62f, 0f, -0.07f, 0.72f, 1.05f, 0.07f, Role.FRAME, bias = -0.3f)
                val pulley = v(0.6f, 0.82f)
                pulley(pulley)
                val knot = b.hands + (pulley - b.hands).norm() * 0.09f
                for (i in 0..1) cap(b.hand[i], knot, 0.012f, Role.CABLE)
                wire(knot, pulley)
            }
        },

        "curl" to Demo(
            Pose(0f, 0f, torso = 89f, armL = Arm(272f, -88f, 5f, 5f)),
            Pose(0f, 0f, torso = 89f, armL = Arm(278f, 78f, 5f, 3f)),
            yaw = 32f,
        ) { b -> for (i in 0..1) dumbbell(b.hand[i], v(0f, 0f, 1f)) },

        "pushdown" to Demo(
            Pose(0f, 0f, torso = 84f, armL = Arm(268f, 40f, 6f, -6f)),
            Pose(0f, 0f, torso = 84f, armL = Arm(268f, -86f, 6f, -6f)),
            yaw = 32f,
        ) { b ->
            box(0.42f, 0f, -0.07f, 0.52f, 1.16f, 0.07f, Role.FRAME, bias = -0.3f)
            val pulley = v(0.4f, 1.12f)
            pulley(pulley)
            cap(b.hand[0] + v(0f, 0f, -0.03f), b.hand[1] + v(0f, 0f, 0.03f), 0.012f)
            wire(b.hands, pulley)
        },

        "plank" to Demo(
            Pose(-0.42f, 0.07f, torso = 12f, neck = 14f, armL = Arm(266f, 0f, 6f, -4f), legL = Leg(192f, 192f, foot = 282f)),
            Pose(-0.42f, 0.07f, torso = 13f, neck = 16f, armL = Arm(266f, 0f, 6f, -4f), legL = Leg(193f, 193f, foot = 283f)),
            yaw = 26f, pitch = 14f,
        ),
    )

    private fun benchPress(barbell: Boolean, incline: Boolean): Demo {
        val torso = if (incline) 145f else 180f
        val hip = v(0f, 0.36f)
        val chest = hip + dir(torso) * TORSO
        val top = chest + v(if (incline) 0.03f else 0.01f, 0.28f)
        val low = chest + v(if (incline) 0.03f else 0.01f, 0.075f)
        val grip = if (barbell) 0.13f else 0.12f
        fun pose(h: V3, g: Float) = Pose(
            hip.x, hip.y, Anchor.HIP, torso = torso, neck = torso,
            armL = Arm(tx = h.x, ty = h.y, tOut = g, pole = v(0.15f, -1f, 1f)),
            legL = Leg(tx = 0.28f, ty = 0.03f, tOut = 0.08f, pole = v(0.2f, 1f, 0.2f)),
        )
        return Demo(pose(top, if (barbell) grip else 0.04f), pose(low, grip), yaw = 30f, pitch = 20f) { b ->
            if (incline) {
                box(-0.08f, 0.255f, -0.13f, 0.16f, 0.285f, 0.13f)
                slab(hip + dir(torso) * 0.2f + dir(torso + 90f) * 0.095f, torso, 0.46f, 0.035f, 0.28f)
                cap(v(0f, 0.255f), v(0f, 0f), 0.022f, Role.FRAME)
                cap(v(-0.3f, 0.45f), v(-0.3f, 0f), 0.022f, Role.FRAME)
            } else {
                box(-0.5f, 0.255f, -0.13f, 0.18f, 0.285f, 0.13f)
                for (x in floatArrayOf(-0.42f, 0.1f)) cap(v(x, 0.255f), v(x, 0f), 0.022f, Role.FRAME)
            }
            if (barbell) barbell(b.hands, plateR = 0.11f) else for (i in 0..1) dumbbell(b.hand[i], v(0f, 0f, 1f))
        }
    }
}
