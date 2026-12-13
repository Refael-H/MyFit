package com.myfit.app.domain

import com.myfit.app.data.PlanExercise
import com.myfit.app.data.Profile
import com.myfit.app.data.SetLog
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

data class Recommendation(
    val weightKg: Float,
    val note: String,
    val isEstimate: Boolean,
)

/** Progressive overload: decides what weight to use next time, based on what you logged. */
object Progression {

    /**
     * @param history this exercise's earlier sets, newest first.
     */
    fun recommend(
        ex: Exercise,
        plan: PlanExercise,
        history: List<SetLog>,
        bodyWeightKg: Float?,
        profile: Profile,
    ): Recommendation {
        // groupBy keeps first-seen order, so sessions[0] is the most recent one.
        val sessions = history.groupBy { it.sessionId }.values.toList()
        val unit = if (ex.timed) "seconds" else "reps"

        if (sessions.isEmpty()) {
            if (ex.isBodyweight) {
                return Recommendation(0f, "Aim for ${plan.repsMin}–${plan.repsMax} $unit per set.", false)
            }
            return startingEstimate(ex, plan, bodyWeightKg, profile)
        }

        val last = sessions[0]
        val lastWeight = last.maxOf { it.weightKg }
        val topSets = last.filter { it.weightKg == lastWeight }
        val hitAll = topSets.size >= plan.sets && topSets.all { it.reps >= plan.repsMax }

        if (ex.isBodyweight && lastWeight == 0f) {
            return if (hitAll) {
                Recommendation(0f, "You hit ${plan.repsMax}+ $unit on every set. Go for more, or add weight.", false)
            } else {
                Recommendation(0f, "Beat last time: aim for ${plan.repsMax} $unit on every set.", false)
            }
        }

        if (hitAll) {
            val next = lastWeight + max(ex.increment, 1f)
            return Recommendation(next, "You hit all reps at ${kg(lastWeight)} kg last time. Go up!", false)
        }

        if (sessions.size >= 2) {
            val prev = sessions[1]
            val prevWeight = prev.maxOf { it.weightKg }
            if (prevWeight == lastWeight && missedReps(last, plan) && missedReps(prev, plan)) {
                val lighter = roundTo(lastWeight * 0.9f, ex.increment)
                return Recommendation(lighter, "Missed reps twice in a row. Drop 10% and build back up.", false)
            }
        }

        return Recommendation(
            lastWeight,
            "Stay at ${kg(lastWeight)} kg until you hit ${plan.repsMax} reps on all ${plan.sets} sets.",
            false,
        )
    }

    private fun missedReps(sets: List<SetLog>, plan: PlanExercise): Boolean {
        val w = sets.maxOf { it.weightKg }
        return sets.filter { it.weightKg == w }.any { it.reps < plan.repsMin }
    }

    private fun startingEstimate(ex: Exercise, plan: PlanExercise, bodyWeightKg: Float?, profile: Profile): Recommendation {
        val female = profile.sex == Sex.FEMALE
        val bw = bodyWeightKg ?: if (female) 62f else 78f
        var factor = profile.experience.loadFactor * (if (female) 0.65f else 1f)
        // The ratios assume ~10 reps; heavier for low-rep work, lighter for high-rep work.
        factor *= 1f + (10 - plan.repsMax) * 0.03f
        val raw = bw * ex.startRatio * factor
        val w = max(roundTo(raw, ex.increment), ex.increment)
        return Recommendation(
            w,
            "Starting estimate. If the last rep feels too easy or too hard, adjust it. The app learns from what you log.",
            true,
        )
    }

    fun roundTo(value: Float, step: Float): Float =
        if (step <= 0f) value else (value / step).roundToInt() * step

    /** Estimated one-rep max (Epley formula). */
    fun e1rm(weightKg: Float, reps: Int): Float =
        if (reps <= 1) weightKg else weightKg * (1f + reps / 30f)

    private fun kg(w: Float): String = if (w % 1f == 0f) w.toInt().toString() else "%.1f".format(w)
}

object BodyMath {
    fun bmi(weightKg: Float, heightCm: Float): Float = weightKg / (heightCm / 100f).pow(2)

    fun bmiCategory(bmi: Float): String = when {
        bmi < 18.5f -> "Underweight"
        bmi < 25f -> "Healthy"
        bmi < 30f -> "Overweight"
        else -> "Obese"
    }

    /** 7-day trailing average for each day that has a weight. */
    fun movingAverage(points: List<Pair<Long, Float>>, window: Int = 7): List<Pair<Long, Float>> =
        points.map { (day, _) ->
            val inWindow = points.filter { it.first in (day - window + 1)..day }
            day to inWindow.map { it.second }.average().toFloat()
        }
}
