package com.myfit.app.domain

enum class Goal(val label: String) {
    STRENGTH("Get stronger"),
    MUSCLE("Build muscle"),
    FAT_LOSS("Lose fat"),
    GENERAL("General fitness"),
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
