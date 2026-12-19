package com.myfit.app.domain

enum class Muscle(val label: String) {
    CHEST("Chest"), BACK("Back"), SHOULDERS("Shoulders"), BICEPS("Biceps"), TRICEPS("Triceps"),
    QUADS("Quads"), HAMSTRINGS("Hamstrings"), GLUTES("Glutes"), CALVES("Calves"), CORE("Core"),
}

enum class Equipment { BARBELL, DUMBBELL, MACHINE, CABLE, BODYWEIGHT }

/** Which animation to show. */
enum class MovePattern {
    SQUAT, HINGE, LUNGE, BENCH, PUSH_UP, OVERHEAD, ROW, PULL_UP, CURL, PUSHDOWN,
    RAISE, KNEE_EXTENSION, LEG_CURL, CALF_RAISE, PLANK,
}

data class Exercise(
    val id: String,
    val name: String,
    val primary: Muscle,
    val secondary: List<Muscle>,
    val equipment: Equipment,
    val pattern: MovePattern,
    val compound: Boolean,
    /** Weight added per progression step, kg. */
    val increment: Float,
    /** Beginner 10-rep working weight as a fraction of body weight (per dumbbell). 0 = body weight only. */
    val startRatio: Float,
    val cues: List<String>,
    /** Held for time instead of reps (plank). */
    val timed: Boolean = false,
) {
    val isBodyweight: Boolean get() = startRatio == 0f
    val muscles: List<Muscle> get() = listOf(primary) + secondary

    /** True if this exercise works any of the [sore] muscles, so it is left out of a temporary plan. */
    fun hits(sore: Set<Muscle>): Boolean = muscles.any { it in sore }
}

object Exercises {
    val all: List<Exercise> = listOf(
        Exercise(
            "squat", "Barbell back squat", Muscle.QUADS, listOf(Muscle.GLUTES, Muscle.CORE),
            Equipment.BARBELL, MovePattern.SQUAT, true, 5f, 0.6f,
            listOf(
                "Feet shoulder-width apart, toes slightly out",
                "Big breath and brace your core before each rep",
                "Sit down between your hips, knees follow your toes",
                "Drive up through the whole foot, chest stays up",
            ),
        ),
        Exercise(
            "goblet_squat", "Goblet squat", Muscle.QUADS, listOf(Muscle.GLUTES),
            Equipment.DUMBBELL, MovePattern.SQUAT, true, 2f, 0.2f,
            listOf("Hold the dumbbell against your chest", "Elbows go inside your knees at the bottom", "Keep your heels down"),
        ),
        Exercise(
            "leg_press", "Leg press", Muscle.QUADS, listOf(Muscle.GLUTES),
            Equipment.MACHINE, MovePattern.SQUAT, true, 10f, 1.2f,
            listOf("Feet mid-platform, shoulder-width", "Lower until knees reach about 90°", "Don't lock your knees at the top"),
        ),
        Exercise(
            "rdl", "Romanian deadlift", Muscle.HAMSTRINGS, listOf(Muscle.GLUTES, Muscle.BACK),
            Equipment.BARBELL, MovePattern.HINGE, true, 5f, 0.55f,
            listOf("Soft knees, push your hips back", "Bar slides down close to your legs", "Stop when you feel a hamstring stretch", "Squeeze your glutes to stand up"),
        ),
        Exercise(
            "deadlift", "Deadlift", Muscle.GLUTES, listOf(Muscle.HAMSTRINGS, Muscle.BACK),
            Equipment.BARBELL, MovePattern.HINGE, true, 5f, 0.9f,
            listOf("Bar over mid-foot, shins close", "Flat back, chest up, brace hard", "Push the floor away, then hips through", "Lower the bar the same way it came up"),
        ),
        Exercise(
            "lunge", "Dumbbell lunge", Muscle.QUADS, listOf(Muscle.GLUTES),
            Equipment.DUMBBELL, MovePattern.LUNGE, true, 2f, 0.12f,
            listOf("Long step forward, torso tall", "Back knee lowers toward the floor", "Push through the front heel to return", "Reps count per leg"),
        ),
        Exercise(
            "leg_curl", "Lying leg curl", Muscle.HAMSTRINGS, emptyList(),
            Equipment.MACHINE, MovePattern.LEG_CURL, false, 2.5f, 0.3f,
            listOf("Hips pressed into the pad", "Curl your heels toward your glutes", "Lower slowly, 2–3 seconds"),
        ),
        Exercise(
            "leg_extension", "Leg extension", Muscle.QUADS, emptyList(),
            Equipment.MACHINE, MovePattern.KNEE_EXTENSION, false, 2.5f, 0.35f,
            listOf("Knees line up with the machine's pivot", "Straighten fully and squeeze for a second", "Lower with control"),
        ),
        Exercise(
            "calf_raise", "Standing calf raise", Muscle.CALVES, emptyList(),
            Equipment.MACHINE, MovePattern.CALF_RAISE, false, 5f, 0.6f,
            listOf("Full stretch at the bottom", "Rise as high as you can and pause", "No bouncing"),
        ),
        Exercise(
            "bench", "Barbell bench press", Muscle.CHEST, listOf(Muscle.TRICEPS, Muscle.SHOULDERS),
            Equipment.BARBELL, MovePattern.BENCH, true, 2.5f, 0.5f,
            listOf("Eyes under the bar, feet planted", "Squeeze shoulder blades together", "Lower to mid-chest, elbows about 45°", "Press up and slightly back"),
        ),
        Exercise(
            "db_bench", "Dumbbell bench press", Muscle.CHEST, listOf(Muscle.TRICEPS, Muscle.SHOULDERS),
            Equipment.DUMBBELL, MovePattern.BENCH, true, 2f, 0.18f,
            listOf("Dumbbells start over your chest", "Lower until elbows are just below the bench", "Press up and together"),
        ),
        Exercise(
            "incline_db", "Incline dumbbell press", Muscle.CHEST, listOf(Muscle.SHOULDERS, Muscle.TRICEPS),
            Equipment.DUMBBELL, MovePattern.BENCH, true, 2f, 0.15f,
            listOf("Bench at 30–45°", "Lower to upper chest", "Keep your shoulder blades pinned back"),
        ),
        Exercise(
            "pushup", "Push-up", Muscle.CHEST, listOf(Muscle.TRICEPS, Muscle.SHOULDERS, Muscle.CORE),
            Equipment.BODYWEIGHT, MovePattern.PUSH_UP, true, 0f, 0f,
            listOf("Hands just wider than shoulders", "Body in one straight line", "Chest to a fist's height off the floor"),
        ),
        Exercise(
            "ohp", "Overhead press", Muscle.SHOULDERS, listOf(Muscle.TRICEPS),
            Equipment.BARBELL, MovePattern.OVERHEAD, true, 2.5f, 0.3f,
            listOf("Bar on your front shoulders, grip just outside them", "Squeeze glutes, don't lean back", "Press straight up, head through at the top"),
        ),
        Exercise(
            "db_shoulder_press", "Dumbbell shoulder press", Muscle.SHOULDERS, listOf(Muscle.TRICEPS),
            Equipment.DUMBBELL, MovePattern.OVERHEAD, true, 2f, 0.12f,
            listOf("Dumbbells at ear height to start", "Press up without clanking them together", "Ribs down, no arching"),
        ),
        Exercise(
            "lateral_raise", "Lateral raise", Muscle.SHOULDERS, emptyList(),
            Equipment.DUMBBELL, MovePattern.RAISE, false, 1f, 0.05f,
            listOf("Slight bend in the elbows", "Raise out to the sides to shoulder height", "Lead with the elbows, lower slowly"),
        ),
        Exercise(
            "row", "Barbell row", Muscle.BACK, listOf(Muscle.BICEPS),
            Equipment.BARBELL, MovePattern.ROW, true, 2.5f, 0.45f,
            listOf("Hinge forward, back flat", "Pull the bar to your belly button", "Squeeze shoulder blades, lower with control"),
        ),
        Exercise(
            "db_row", "One-arm dumbbell row", Muscle.BACK, listOf(Muscle.BICEPS),
            Equipment.DUMBBELL, MovePattern.ROW, true, 2f, 0.2f,
            listOf("Free hand and knee on the bench", "Pull the dumbbell toward your hip", "Reps count per arm"),
        ),
        Exercise(
            "cable_row", "Seated cable row", Muscle.BACK, listOf(Muscle.BICEPS),
            Equipment.CABLE, MovePattern.ROW, true, 2.5f, 0.45f,
            listOf("Sit tall, slight knee bend", "Pull the handle to your stomach", "Let shoulders stretch forward on the way back"),
        ),
        Exercise(
            "lat_pulldown", "Lat pulldown", Muscle.BACK, listOf(Muscle.BICEPS),
            Equipment.CABLE, MovePattern.PULL_UP, true, 2.5f, 0.5f,
            listOf("Grip a bit wider than shoulders", "Pull the bar to your upper chest", "Elbows drive down toward your hips"),
        ),
        Exercise(
            "pullup", "Pull-up", Muscle.BACK, listOf(Muscle.BICEPS),
            Equipment.BODYWEIGHT, MovePattern.PULL_UP, true, 0f, 0f,
            listOf("Start from a dead hang", "Pull until your chin is over the bar", "Lower all the way down"),
        ),
        Exercise(
            "face_pull", "Face pull", Muscle.SHOULDERS, listOf(Muscle.BACK),
            Equipment.CABLE, MovePattern.ROW, false, 2.5f, 0.15f,
            listOf("Rope at face height", "Pull toward your forehead, hands apart", "Finish with elbows high"),
        ),
        Exercise(
            "curl", "Dumbbell curl", Muscle.BICEPS, emptyList(),
            Equipment.DUMBBELL, MovePattern.CURL, false, 1f, 0.1f,
            listOf("Elbows stay by your sides", "Curl up, turning palms toward you", "Lower slowly, no swinging"),
        ),
        Exercise(
            "pushdown", "Triceps pushdown", Muscle.TRICEPS, emptyList(),
            Equipment.CABLE, MovePattern.PUSHDOWN, false, 2.5f, 0.2f,
            listOf("Elbows pinned to your sides", "Push down until your arms are straight", "Only the forearms move"),
        ),
        Exercise(
            "plank", "Plank", Muscle.CORE, emptyList(),
            Equipment.BODYWEIGHT, MovePattern.PLANK, false, 0f, 0f,
            listOf("Elbows under shoulders", "Squeeze glutes, ribs down", "Straight line from head to heels", "Log the seconds you held it"),
            timed = true,
        ),
        // Extra exercises, mainly as swaps when a machine is taken.
        Exercise(
            "chest_press", "Machine chest press", Muscle.CHEST, listOf(Muscle.TRICEPS, Muscle.SHOULDERS),
            Equipment.MACHINE, MovePattern.BENCH, true, 5f, 0.5f,
            listOf("Handles at mid-chest height", "Shoulder blades back against the pad", "Press until arms are almost straight", "Come back slowly"),
        ),
        Exercise(
            "hammer_curl", "Hammer curl", Muscle.BICEPS, emptyList(),
            Equipment.DUMBBELL, MovePattern.CURL, false, 1f, 0.11f,
            listOf("Palms face each other the whole time", "Elbows stay by your sides", "Lower slowly"),
        ),
        Exercise(
            "db_overhead_ext", "Overhead triceps extension", Muscle.TRICEPS, emptyList(),
            Equipment.DUMBBELL, MovePattern.PUSHDOWN, false, 1f, 0.12f,
            listOf("Hold one dumbbell with both hands overhead", "Lower it behind your head, elbows pointing up", "Straighten your arms without flaring the elbows"),
        ),
        Exercise(
            "cable_lateral_raise", "Cable lateral raise", Muscle.SHOULDERS, emptyList(),
            Equipment.CABLE, MovePattern.RAISE, false, 1.25f, 0.04f,
            listOf("Pulley low, on the opposite side", "Raise your arm out to shoulder height", "Slight bend in the elbow, lower slowly"),
        ),
        Exercise(
            "rear_delt_fly", "Rear delt fly", Muscle.SHOULDERS, listOf(Muscle.BACK),
            Equipment.DUMBBELL, MovePattern.RAISE, false, 1f, 0.04f,
            listOf("Hinge forward, flat back", "Raise the dumbbells out to the sides", "Squeeze your shoulder blades, lower slowly"),
        ),
    )

    private val byId = all.associateBy { it.id }

    fun find(id: String): Exercise? = byId[id]
    fun get(id: String): Exercise = byId[id] ?: error("Unknown exercise: $id")

    /** Good swaps for each exercise (same muscles, other equipment), best first. */
    private val swaps: Map<String, List<String>> = mapOf(
        "squat" to listOf("goblet_squat", "leg_press", "lunge"),
        "goblet_squat" to listOf("squat", "leg_press", "lunge"),
        "leg_press" to listOf("squat", "goblet_squat", "lunge"),
        "rdl" to listOf("deadlift", "leg_curl"),
        "deadlift" to listOf("rdl", "leg_press"),
        "lunge" to listOf("goblet_squat", "leg_press", "squat"),
        "leg_curl" to listOf("rdl"),
        "leg_extension" to listOf("goblet_squat", "lunge", "leg_press"),
        "calf_raise" to emptyList(),
        "bench" to listOf("db_bench", "chest_press", "pushup", "incline_db"),
        "db_bench" to listOf("bench", "chest_press", "pushup"),
        "incline_db" to listOf("db_bench", "bench", "chest_press"),
        "chest_press" to listOf("db_bench", "bench", "pushup"),
        "pushup" to listOf("db_bench", "chest_press"),
        "ohp" to listOf("db_shoulder_press"),
        "db_shoulder_press" to listOf("ohp"),
        "lateral_raise" to listOf("cable_lateral_raise"),
        "cable_lateral_raise" to listOf("lateral_raise"),
        "row" to listOf("db_row", "cable_row"),
        "db_row" to listOf("row", "cable_row"),
        "cable_row" to listOf("db_row", "row", "lat_pulldown"),
        "lat_pulldown" to listOf("pullup", "cable_row", "db_row"),
        "pullup" to listOf("lat_pulldown"),
        "face_pull" to listOf("rear_delt_fly"),
        "rear_delt_fly" to listOf("face_pull"),
        "curl" to listOf("hammer_curl"),
        "hammer_curl" to listOf("curl"),
        "pushdown" to listOf("db_overhead_ext"),
        "db_overhead_ext" to listOf("pushdown"),
    )

    /** Alternatives for [id]: the curated swaps, then anything else for the same main muscle. */
    fun alternatives(id: String): List<Exercise> {
        val ex = find(id) ?: return emptyList()
        val curated = swaps[id].orEmpty().mapNotNull { find(it) }
        val sameMuscle = all.filter { it.id != id && it.primary == ex.primary && it !in curated && it.timed == ex.timed }
        return curated + sameMuscle
    }

    /**
     * A stand-in for [id] that works none of the [sore] muscles and isn't in [taken] (the day's other exercises).
     * Prefers the curated swaps, then the same kind of move (compound or isolation, reps or time),
     * then a muscle the day doesn't already train. Null if nothing fits.
     */
    fun replacementFor(id: String, sore: Set<Muscle>, taken: Set<String>, dayMuscles: Set<Muscle>): Exercise? {
        val ex = find(id) ?: return null
        val alts = alternatives(id).map { it.id }
        return all
            .filter { it.id != id && it.id !in taken && !it.hits(sore) && it.timed == ex.timed }
            .sortedWith(
                compareBy<Exercise>(
                    { if (it.id in alts) alts.indexOf(it.id) else Int.MAX_VALUE },
                    { if (it.compound == ex.compound) 0 else 1 },
                    { if (it.primary in dayMuscles) 1 else 0 },
                    { if (it.equipment == ex.equipment) 0 else 1 },
                )
            )
            .firstOrNull()
    }

    /**
     * The day's exercises with each one that works a [sore] muscle swapped for a stand-in
     * (same sets, reps and rest). Exercises with no stand-in are left out.
     * Returns pairs of (exercise to do, original it replaces or null).
     */
    fun tempPlan(items: List<com.myfit.app.data.PlanExercise>, sore: Set<Muscle>): List<Pair<com.myfit.app.data.PlanExercise, Exercise?>> {
        if (sore.isEmpty()) return items.map { it to null }
        val taken = items.map { it.exerciseId }.toMutableSet()
        val dayMuscles = items.mapNotNull { find(it.exerciseId) }.filter { !it.hits(sore) }.map { it.primary }.toMutableSet()
        return items.mapNotNull { pe ->
            val ex = find(pe.exerciseId) ?: return@mapNotNull null
            if (!ex.hits(sore)) return@mapNotNull pe to null
            val rep = replacementFor(ex.id, sore, taken, dayMuscles) ?: return@mapNotNull null
            taken += rep.id
            dayMuscles += rep.primary
            pe.copy(exerciseId = rep.id) to ex
        }
    }
}
