package com.myfit.app.domain

import com.myfit.app.data.Profile
import com.myfit.app.data.ageYears
import kotlin.math.max
import kotlin.math.roundToInt

data class NutritionTargets(
    val kcal: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int,
    /** Maintenance calories before the goal adjustment. */
    val maintenanceKcal: Int,
)

object Nutrition {
    /**
     * Mifflin-St Jeor BMR × activity, then adjusted for the goal.
     * Protein is set per kg of body weight, fat at 25% of calories, carbs fill the rest.
     */
    fun targets(profile: Profile, weightKg: Float?): NutritionTargets? {
        val w = weightKg ?: return null
        val bmr = 10f * w + 6.25f * profile.heightCm - 5f * profile.ageYears() + if (profile.sex == Sex.MALE) 5f else -161f
        val maintenance = bmr * profile.activity.factor
        val goalFactor = when (profile.goal.diet) {
            Goal.FAT_LOSS, Goal.MUSCLE_FAT_LOSS -> 0.80f
            Goal.MUSCLE -> 1.10f
            Goal.STRENGTH -> 1.05f
            Goal.GENERAL -> 1.00f
        }
        val kcal = ((maintenance * goalFactor) / 10f).roundToInt() * 10
        val proteinPerKg = when (profile.goal.diet) {
            Goal.FAT_LOSS, Goal.MUSCLE_FAT_LOSS -> 2.2f
            Goal.MUSCLE -> 2.0f
            Goal.STRENGTH -> 1.8f
            Goal.GENERAL -> 1.6f
        }
        val protein = (w * proteinPerKg).roundToInt()
        val fat = (kcal * 0.25f / 9f).roundToInt()
        val carbs = max(0, ((kcal - protein * 4 - fat * 9) / 4f).roundToInt())
        return NutritionTargets(kcal, protein, carbs, fat, maintenance.roundToInt())
    }

    fun goalNote(goal: Goal): String = when (goal) {
        Goal.FAT_LOSS -> "20% below maintenance, with high protein to keep muscle"
        Goal.MUSCLE -> "10% above maintenance to fuel muscle growth"
        Goal.STRENGTH -> "Slightly above maintenance"
        Goal.GENERAL -> "Maintenance"
        Goal.MUSCLE_FAT_LOSS -> "20% below maintenance with high protein, while you train for muscle"
    }
}
