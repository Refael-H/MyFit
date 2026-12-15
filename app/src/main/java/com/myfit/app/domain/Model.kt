package com.myfit.app.domain

enum class Goal(val label: String) {
    STRENGTH("Get stronger"),
    MUSCLE("Build muscle"),
    FAT_LOSS("Lose fat"),
    /** Both at once: trains like [MUSCLE], eats like [FAT_LOSS]. */
    MUSCLE_FAT_LOSS("Build muscle + lose fat"),
    GENERAL("General fitness"),
    ;

    /** The goal whose sets, reps and rest the plan uses. */
    val training: Goal get() = if (this == MUSCLE_FAT_LOSS) MUSCLE else this

    /** The goal whose calories and protein the food targets use. */
    val diet: Goal get() = if (this == MUSCLE_FAT_LOSS) FAT_LOSS else this
}

enum class Experience(val label: String, val loadFactor: Float) {
    BEGINNER("Beginner (under 1 year)", 1.0f),
    INTERMEDIATE("Intermediate (1–3 years)", 1.4f),
    ADVANCED("Advanced (3+ years)", 1.8f),
}

enum class Sex(val label: String) {
    MALE("Male"),
    FEMALE("Female"),
}

/** Everyday activity outside the gym, used for the calorie target. */
enum class ActivityLevel(val label: String, val factor: Float) {
    SEDENTARY("Desk job, little walking", 1.2f),
    LIGHT("Lightly active", 1.375f),
    MODERATE("Active (gym 3–5×/week)", 1.55f),
    VERY("Very active / physical job", 1.725f),
}

enum class MealType(val label: String) {
    BREAKFAST("Breakfast"),
    LUNCH("Lunch"),
    DINNER("Dinner"),
    SNACK("Snack");

    companion object {
        /** A sensible default for the time of day. */
        fun forHour(hour: Int): MealType = when (hour) {
            in 4..10 -> BREAKFAST
            in 11..15 -> LUNCH
            in 17..22 -> DINNER
            else -> SNACK
        }
    }
}

/** The week runs Sunday to Saturday. Days use java.time numbering: 1 = Monday … 7 = Sunday. */
object Week {
    /** Day numbers in display order, Sunday first. */
    val DAYS: List<Int> = listOf(7, 1, 2, 3, 4, 5, 6)

    /** 0 for Sunday, 6 for Saturday. */
    fun index(dayOfWeek: Int): Int = dayOfWeek % 7

    /** The Sunday on or before [date]. */
    fun start(date: java.time.LocalDate): java.time.LocalDate = date.minusDays(index(date.dayOfWeek.value).toLong())
}
