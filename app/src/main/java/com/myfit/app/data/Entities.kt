package com.myfit.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.myfit.app.domain.ActivityLevel
import com.myfit.app.domain.Experience
import com.myfit.app.domain.Goal
import com.myfit.app.domain.MealType
import com.myfit.app.domain.Sex

@Entity(tableName = "profile")
data class Profile(
    @PrimaryKey val id: Int = 1,
    val name: String = "",
    val age: Int = 30,
    val heightCm: Float = 175f,
    val sex: Sex = Sex.MALE,
    val goal: Goal = Goal.MUSCLE,
    val experience: Experience = Experience.BEGINNER,
    @ColumnInfo(defaultValue = "MODERATE")
    val activity: ActivityLevel = ActivityLevel.MODERATE,
    /** Date of birth as an epoch day. Age is worked out from it, so it never goes stale. */
    val birthEpochDay: Long? = null,
)

/** Age today, from the date of birth (or the old stored age if there is no date yet). */
fun Profile.ageYears(today: java.time.LocalDate = java.time.LocalDate.now()): Int =
    birthEpochDay?.let { java.time.Period.between(java.time.LocalDate.ofEpochDay(it), today).years } ?: age

/** One logged meal or snack. */
@Entity(tableName = "food_entry", indices = [Index("epochDay")])
data class FoodEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val meal: MealType,
    val title: String,
    /** The food items, one per line, e.g. "2 eggs (100 g) · 143 kcal". */
    val details: String,
    val kcal: Int,
    val proteinG: Float,
    val carbsG: Float,
    val fatG: Float,
    val createdAt: Long,
)

/** A favourite meal for one-tap logging. */
@Entity(tableName = "saved_meal")
data class SavedMeal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val details: String,
    val kcal: Int,
    val proteinG: Float,
    val carbsG: Float,
    val fatG: Float,
    val createdAt: Long,
)

/** Daily food totals (query result, not a table). */
data class DayTotal(
    val epochDay: Long,
    val kcal: Int,
    val proteinG: Float,
    val carbsG: Float,
    val fatG: Float,
)

/** One row per day. Manual entries win over Health Connect imports. */
@Entity(tableName = "body_entry")
data class BodyEntry(
    @PrimaryKey val epochDay: Long,
    val weightKg: Float?,
    val bodyFatPct: Float?,
    val fromHealthConnect: Boolean = false,
)

/** A gym day: 1 = Monday … 7 = Sunday, time as minutes after midnight. */
@Entity(tableName = "schedule_slot")
data class ScheduleSlot(
    @PrimaryKey val dayOfWeek: Int,
    val minuteOfDay: Int,
)

@Entity(tableName = "plan_day")
data class PlanDay(
    @PrimaryKey val dayOfWeek: Int,
    val title: String,
)

@Entity(tableName = "plan_exercise", indices = [Index("dayOfWeek")])
data class PlanExercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dayOfWeek: Int,
    val position: Int,
    val exerciseId: String,
    val sets: Int,
    val repsMin: Int,
    val repsMax: Int,
    val restSec: Int,
)

@Entity(tableName = "workout_session")
data class WorkoutSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val dayOfWeek: Int,
    val title: String,
    val startedAt: Long,
    val finishedAt: Long? = null,
    /** Filled in from a matching watch (Zepp) workout in Health Connect. */
    val avgHr: Int? = null,
    val maxHr: Int? = null,
    val kcal: Int? = null,
    val watchId: String? = null,
)

/** One logged set. For timed exercises (plank) [reps] holds seconds. */
@Entity(tableName = "set_log", indices = [Index("sessionId"), Index("exerciseId")])
data class SetLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: String,
    val weightKg: Float,
    val reps: Int,
    val loggedAt: Long,
)
