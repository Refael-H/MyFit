package com.myfit.app.domain

data class GeneratedExercise(
    val exerciseId: String,
    val sets: Int,
    val repsMin: Int,
    val repsMax: Int,
    val restSec: Int,
)

data class GeneratedDay(
    val dayOfWeek: Int,
    val title: String,
    val exercises: List<GeneratedExercise>,
)

/** Turns "which days I go to the gym" into a weekly program. */
object PlanGenerator {

    private enum class Template(val title: String, val ids: List<String>) {
        FULL_A("Full body A", listOf("squat", "bench", "row", "lateral_raise", "curl", "pushdown", "plank")),
        FULL_B("Full body B", listOf("rdl", "ohp", "lat_pulldown", "lunge", "pushdown", "hammer_curl", "plank")),
        FULL_C("Full body C", listOf("leg_press", "incline_db", "cable_row", "leg_curl", "face_pull", "db_shoulder_press", "plank")),
        UPPER_A("Upper A", listOf("bench", "row", "ohp", "lat_pulldown", "pushdown", "curl")),
        UPPER_B("Upper B", listOf("incline_db", "cable_row", "db_shoulder_press", "lateral_raise", "face_pull", "curl")),
        LOWER_A("Lower A", listOf("squat", "rdl", "leg_curl", "calf_raise", "plank")),
        LOWER_B("Lower B", listOf("deadlift", "leg_press", "lunge", "leg_extension", "calf_raise")),
        PUSH("Push", listOf("bench", "ohp", "incline_db", "lateral_raise", "pushdown")),
        PULL("Pull", listOf("row", "lat_pulldown", "db_row", "face_pull", "curl")),
        LEGS("Legs", listOf("squat", "rdl", "leg_press", "leg_curl", "calf_raise")),
        CONDITIONING("Conditioning & core", listOf("goblet_squat", "pushup", "db_row", "lunge", "plank")),
    }

    private data class Scheme(val sets: Int, val min: Int, val max: Int, val rest: Int)

    fun splitName(days: Int): String = when (days) {
        0 -> "Pick at least one gym day"
        1, 2, 3 -> "Full body split — best for $days day${if (days > 1) "s" else ""} a week"
        4 -> "Upper / lower split"
        5 -> "Upper / lower + push / pull / legs"
        6 -> "Push / pull / legs, twice a week"
        else -> "Push / pull / legs twice + a conditioning day"
    }

    private fun split(days: Int): List<Template> = when (days) {
        0 -> emptyList()
        1 -> listOf(Template.FULL_A)
        2 -> listOf(Template.FULL_A, Template.FULL_B)
        3 -> listOf(Template.FULL_A, Template.FULL_B, Template.FULL_C)
        4 -> listOf(Template.UPPER_A, Template.LOWER_A, Template.UPPER_B, Template.LOWER_B)
        5 -> listOf(Template.UPPER_A, Template.LOWER_A, Template.PUSH, Template.PULL, Template.LEGS)
        6 -> listOf(Template.PUSH, Template.PULL, Template.LEGS, Template.PUSH, Template.PULL, Template.LEGS)
        else -> listOf(
            Template.PUSH, Template.PULL, Template.LEGS, Template.PUSH, Template.PULL, Template.LEGS,
            Template.CONDITIONING,
        )
    }

    private fun scheme(goal: Goal, ex: Exercise, experience: Experience): Scheme {
        if (ex.timed) {
            return if (experience == Experience.BEGINNER) Scheme(3, 20, 40, 60) else Scheme(3, 30, 60, 60)
        }
        val s = when (goal.training) {
            Goal.STRENGTH -> if (ex.compound) Scheme(5, 3, 6, 180) else Scheme(3, 8, 12, 90)
            Goal.MUSCLE -> if (ex.compound) Scheme(4, 6, 10, 120) else Scheme(3, 10, 15, 75)
            Goal.FAT_LOSS -> if (ex.compound) Scheme(3, 8, 12, 75) else Scheme(3, 12, 15, 45)
            Goal.GENERAL -> if (ex.compound) Scheme(3, 8, 12, 90) else Scheme(3, 10, 15, 60)
            Goal.MUSCLE_FAT_LOSS -> error("mapped to MUSCLE by Goal.training")
        }
        return if (experience == Experience.BEGINNER && s.sets > 3) s.copy(sets = s.sets - 1) else s
    }

    /** Sets, reps and rest for an exercise added by hand to a workout. */
    fun extra(ex: Exercise, goal: Goal, experience: Experience): GeneratedExercise {
        val s = scheme(goal, ex, experience)
        return GeneratedExercise(ex.id, s.sets, s.min, s.max, s.rest)
    }

    /** Rest after finishing all sets of one exercise, before starting the next. */
    fun restBetweenExercises(goal: Goal): Int = when (goal.training) {
        Goal.STRENGTH -> 180
        Goal.MUSCLE, Goal.MUSCLE_FAT_LOSS -> 120
        Goal.FAT_LOSS -> 60
        Goal.GENERAL -> 90
    }

    fun generate(daysOfWeek: List<Int>, goal: Goal, experience: Experience): List<GeneratedDay> {
        val days = daysOfWeek.distinct().sortedBy { Week.index(it) }
        return days.zip(split(days.size)).map { (day, template) ->
            val g = if (template == Template.CONDITIONING) Goal.FAT_LOSS else goal
            GeneratedDay(
                dayOfWeek = day,
                title = template.title,
                exercises = template.ids.map { id ->
                    val s = scheme(g, Exercises.get(id), experience)
                    GeneratedExercise(id, s.sets, s.min, s.max, s.rest)
                },
            )
        }
    }
}
