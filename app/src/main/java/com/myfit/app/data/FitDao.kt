package com.myfit.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
abstract class FitDao {
    // Profile
    @Query("SELECT * FROM profile WHERE id = 1")
    abstract fun profile(): Flow<Profile?>

    @Query("SELECT * FROM profile WHERE id = 1")
    abstract suspend fun profileOnce(): Profile?

    @Upsert
    abstract suspend fun upsertProfile(profile: Profile)

    // Body
    @Query("SELECT * FROM body_entry ORDER BY epochDay")
    abstract fun bodyEntries(): Flow<List<BodyEntry>>

    @Query("SELECT * FROM body_entry WHERE epochDay = :day")
    abstract suspend fun bodyEntry(day: Long): BodyEntry?

    @Query("SELECT weightKg FROM body_entry WHERE weightKg IS NOT NULL ORDER BY epochDay DESC LIMIT 1")
    abstract suspend fun latestWeight(): Float?

    @Upsert
    abstract suspend fun upsertBody(entry: BodyEntry)

    @Query("DELETE FROM body_entry WHERE epochDay = :day")
    abstract suspend fun deleteBody(day: Long)

    // Schedule
    @Query("SELECT * FROM schedule_slot ORDER BY dayOfWeek")
    abstract fun schedule(): Flow<List<ScheduleSlot>>

    @Query("SELECT * FROM schedule_slot ORDER BY dayOfWeek")
    abstract suspend fun scheduleOnce(): List<ScheduleSlot>

    @Upsert
    abstract suspend fun upsertSlot(slot: ScheduleSlot)

    @Query("DELETE FROM schedule_slot WHERE dayOfWeek = :day")
    abstract suspend fun deleteSlot(day: Int)

    // Plan
    @Query("SELECT * FROM plan_day ORDER BY dayOfWeek")
    abstract fun planDays(): Flow<List<PlanDay>>

    @Query("SELECT * FROM plan_exercise ORDER BY dayOfWeek, position")
    abstract fun planExercises(): Flow<List<PlanExercise>>

    @Query("SELECT * FROM plan_exercise WHERE dayOfWeek = :day ORDER BY position")
    abstract suspend fun planExercisesFor(day: Int): List<PlanExercise>

    @Query("SELECT * FROM plan_day WHERE dayOfWeek = :day")
    abstract suspend fun planDay(day: Int): PlanDay?

    @Query("UPDATE plan_exercise SET exerciseId = :exerciseId WHERE id = :id")
    abstract suspend fun swapPlanExercise(id: Long, exerciseId: String)

    @Query("DELETE FROM plan_day")
    abstract suspend fun clearPlanDays()

    @Query("DELETE FROM plan_exercise")
    abstract suspend fun clearPlanExercises()

    @Insert
    abstract suspend fun insertPlanDays(days: List<PlanDay>)

    @Insert
    abstract suspend fun insertPlanExercises(items: List<PlanExercise>)

    @Transaction
    open suspend fun replacePlan(days: List<PlanDay>, items: List<PlanExercise>) {
        clearPlanDays()
        clearPlanExercises()
        insertPlanDays(days)
        insertPlanExercises(items)
    }

    // Sessions
    @Insert
    abstract suspend fun insertSession(session: WorkoutSession): Long

    @Query("SELECT * FROM workout_session WHERE id = :id")
    abstract suspend fun session(id: Long): WorkoutSession?

    @Query("SELECT * FROM workout_session WHERE epochDay = :day AND dayOfWeek = :dow AND finishedAt IS NULL ORDER BY id DESC LIMIT 1")
    abstract suspend fun openSession(day: Long, dow: Int): WorkoutSession?

    @Query("UPDATE workout_session SET finishedAt = :at WHERE id = :id")
    abstract suspend fun finishSession(id: Long, at: Long)

    @Query("UPDATE workout_session SET startedAt = :start, finishedAt = :end, avgHr = :avgHr, maxHr = :maxHr, kcal = :kcal, watchId = :watchId WHERE id = :id")
    abstract suspend fun attachWatch(id: Long, start: Long, end: Long, avgHr: Int?, maxHr: Int?, kcal: Int?, watchId: String)

    @Query("DELETE FROM workout_session WHERE id = :id")
    abstract suspend fun deleteSession(id: Long)

    @Query("SELECT * FROM workout_session WHERE finishedAt IS NOT NULL ORDER BY startedAt DESC")
    abstract fun finishedSessions(): Flow<List<WorkoutSession>>

    @Query("SELECT * FROM workout_session WHERE finishedAt IS NOT NULL AND watchId IS NULL AND epochDay >= :fromDay")
    abstract suspend fun unlinkedSessions(fromDay: Long): List<WorkoutSession>

    @Query("SELECT watchId FROM workout_session WHERE watchId IS NOT NULL")
    abstract suspend fun linkedWatchIds(): List<String>

    // Sets
    @Insert
    abstract suspend fun insertSet(set: SetLog): Long

    @Update
    abstract suspend fun updateSets(sets: List<SetLog>)

    @Query("DELETE FROM set_log WHERE id = :id")
    abstract suspend fun deleteSet(id: Long)

    @Query("SELECT * FROM set_log WHERE sessionId = :sessionId ORDER BY loggedAt")
    abstract fun setsForSession(sessionId: Long): Flow<List<SetLog>>

    @Query("SELECT * FROM set_log WHERE sessionId = :sessionId ORDER BY loggedAt")
    abstract suspend fun setsForSessionOnce(sessionId: Long): List<SetLog>

    @Query("SELECT * FROM set_log WHERE exerciseId = :exerciseId AND sessionId != :excludeSession ORDER BY loggedAt DESC LIMIT 60")
    abstract suspend fun recentSets(exerciseId: String, excludeSession: Long): List<SetLog>

    @Query(
        "SELECT set_log.* FROM set_log INNER JOIN workout_session ON workout_session.id = set_log.sessionId " +
            "WHERE workout_session.finishedAt IS NOT NULL ORDER BY set_log.loggedAt"
    )
    abstract fun finishedSets(): Flow<List<SetLog>>

    // Food
    @Query("SELECT * FROM food_entry WHERE epochDay = :day ORDER BY createdAt")
    abstract fun foodForDay(day: Long): Flow<List<FoodEntry>>

    @Query(
        "SELECT epochDay, SUM(kcal) AS kcal, SUM(proteinG) AS proteinG, SUM(carbsG) AS carbsG, SUM(fatG) AS fatG " +
            "FROM food_entry WHERE epochDay >= :fromDay GROUP BY epochDay ORDER BY epochDay"
    )
    abstract fun dayTotals(fromDay: Long): Flow<List<DayTotal>>

    @Insert
    abstract suspend fun insertFood(entry: FoodEntry): Long

    @Update
    abstract suspend fun updateFood(entry: FoodEntry)

    @Query("DELETE FROM food_entry WHERE id = :id")
    abstract suspend fun deleteFood(id: Long)

    @Query("SELECT * FROM saved_meal ORDER BY title COLLATE NOCASE")
    abstract fun savedMeals(): Flow<List<SavedMeal>>

    @Insert
    abstract suspend fun insertSavedMeal(meal: SavedMeal): Long

    @Query("DELETE FROM saved_meal WHERE id = :id")
    abstract suspend fun deleteSavedMeal(id: Long)
}
