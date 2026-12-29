package com.myfit.app.data

import com.myfit.app.domain.PlanGenerator
import com.myfit.app.health.BodyReading
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate

data class PlanDayFull(
    val day: PlanDay,
    val slot: ScheduleSlot?,
    val exercises: List<PlanExercise>,
)

class FitRepository(private val dao: FitDao) {

    val profile: Flow<Profile> = dao.profile().map { it ?: Profile() }
    val bodyEntries: Flow<List<BodyEntry>> = dao.bodyEntries()
    val schedule: Flow<List<ScheduleSlot>> = dao.schedule()
    val finishedSessions: Flow<List<WorkoutSession>> = dao.finishedSessions()
    val finishedSets: Flow<List<SetLog>> = dao.finishedSets()

    val plan: Flow<List<PlanDayFull>> =
        combine(dao.planDays(), dao.planExercises(), dao.schedule()) { days, exercises, slots ->
            days.sortedBy { com.myfit.app.domain.Week.index(it.dayOfWeek) }.map { d ->
                PlanDayFull(
                    day = d,
                    slot = slots.find { it.dayOfWeek == d.dayOfWeek },
                    exercises = exercises.filter { it.dayOfWeek == d.dayOfWeek },
                )
            }
        }

    suspend fun saveProfile(profile: Profile) {
        val old = dao.profileOnce()
        dao.upsertProfile(profile.copy(id = 1))
        // Only the training side of the goal and experience shape the plan, so a name or height change keeps any exercise swaps.
        if (old == null || old.goal.training != profile.goal.training || old.experience != profile.experience) regeneratePlan()
    }

    suspend fun latestWeight(): Float? = dao.latestWeight()

    suspend fun logBody(day: Long, weightKg: Float?, bodyFatPct: Float?) {
        val old = dao.bodyEntry(day)
        dao.upsertBody(
            BodyEntry(
                epochDay = day,
                weightKg = weightKg ?: old?.weightKg,
                bodyFatPct = bodyFatPct ?: old?.bodyFatPct,
                fromHealthConnect = false,
            )
        )
    }

    suspend fun deleteBody(day: Long) = dao.deleteBody(day)

    /** Imports Health Connect readings, never overwriting what you typed in yourself. Returns rows changed. */
    suspend fun importBody(readings: List<BodyReading>): Int {
        var changed = 0
        for (r in readings) {
            val old = dao.bodyEntry(r.epochDay)
            if (old != null && !old.fromHealthConnect) continue
            val merged = BodyEntry(
                epochDay = r.epochDay,
                weightKg = r.weightKg ?: old?.weightKg,
                bodyFatPct = r.bodyFatPct ?: old?.bodyFatPct,
                fromHealthConnect = true,
            )
            if (merged != old) {
                dao.upsertBody(merged)
                changed++
            }
        }
        return changed
    }

    suspend fun setSlot(dayOfWeek: Int, minuteOfDay: Int?) {
        if (minuteOfDay == null) dao.deleteSlot(dayOfWeek)
        else dao.upsertSlot(ScheduleSlot(dayOfWeek, minuteOfDay))
        regeneratePlan()
    }

    suspend fun regeneratePlan() {
        val profile = dao.profileOnce() ?: Profile()
        val slots = dao.scheduleOnce()
        val generated = PlanGenerator.generate(slots.map { it.dayOfWeek }, profile.goal, profile.experience)
        dao.replacePlan(
            days = generated.map { PlanDay(it.dayOfWeek, it.title) },
            items = generated.flatMap { day ->
                day.exercises.mapIndexed { i, e ->
                    PlanExercise(
                        dayOfWeek = day.dayOfWeek, position = i, exerciseId = e.exerciseId,
                        sets = e.sets, repsMin = e.repsMin, repsMax = e.repsMax, restSec = e.restSec,
                    )
                }
            },
        )
    }

    suspend fun planFor(dayOfWeek: Int): List<PlanExercise> = dao.planExercisesFor(dayOfWeek)

    /** Permanently replaces one exercise in the plan (same sets, reps and rest). */
    suspend fun swapPlanExercise(planExerciseId: Long, exerciseId: String) = dao.swapPlanExercise(planExerciseId, exerciseId)

    /** Re-opens today's unfinished workout for that day, or starts a new one. */
    suspend fun startOrResume(dayOfWeek: Int): Long {
        val today = LocalDate.now().toEpochDay()
        dao.openSession(today, dayOfWeek)?.let { return it.id }
        val title = dao.planDay(dayOfWeek)?.title ?: "Workout"
        return dao.insertSession(
            WorkoutSession(epochDay = today, dayOfWeek = dayOfWeek, title = title, startedAt = System.currentTimeMillis())
        )
    }

    suspend fun session(id: Long): WorkoutSession? = dao.session(id)
    fun setsFor(sessionId: Long): Flow<List<SetLog>> = dao.setsForSession(sessionId)
    suspend fun setsForOnce(sessionId: Long): List<SetLog> = dao.setsForSessionOnce(sessionId)
    suspend fun history(exerciseId: String, excludeSession: Long): List<SetLog> = dao.recentSets(exerciseId, excludeSession)

    suspend fun logSet(sessionId: Long, exerciseId: String, weightKg: Float, reps: Int) {
        dao.insertSet(
            SetLog(sessionId = sessionId, exerciseId = exerciseId, weightKg = weightKg, reps = reps, loggedAt = System.currentTimeMillis())
        )
    }

    suspend fun updateSets(sets: List<SetLog>) = dao.updateSets(sets)
    suspend fun deleteSet(id: Long) = dao.deleteSet(id)

    suspend fun finish(sessionId: Long): WorkoutSession? {
        dao.finishSession(sessionId, System.currentTimeMillis())
        return dao.session(sessionId)
    }

    suspend fun deleteSession(sessionId: Long) = dao.deleteSession(sessionId)

    suspend fun unlinkedSessions(fromDay: Long): List<WorkoutSession> = dao.unlinkedSessions(fromDay)
    suspend fun linkedWatchIds(): List<String> = dao.linkedWatchIds()

    /** Uses the watch workout's times, heart rate and calories for this session. */
    suspend fun attachWatch(sessionId: Long, w: com.myfit.app.health.WatchWorkout): WorkoutSession? {
        dao.attachWatch(sessionId, w.start.toEpochMilli(), w.end.toEpochMilli(), w.avgHr, w.maxHr, w.kcal, w.id)
        return dao.session(sessionId)
    }

    // Food
    fun foodFor(day: Long): Flow<List<FoodEntry>> = dao.foodForDay(day)
    fun dayTotals(fromDay: Long): Flow<List<DayTotal>> = dao.dayTotals(fromDay)
    val savedMeals: Flow<List<SavedMeal>> = dao.savedMeals()

    suspend fun addFood(entry: FoodEntry) = dao.insertFood(entry)
    suspend fun updateFood(entry: FoodEntry) = dao.updateFood(entry)
    suspend fun deleteFood(id: Long) = dao.deleteFood(id)
    suspend fun saveMeal(meal: SavedMeal) = dao.insertSavedMeal(meal)
    suspend fun deleteSavedMeal(id: Long) = dao.deleteSavedMeal(id)
}
