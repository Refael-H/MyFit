package com.myfit.app.health

import com.myfit.app.data.FitRepository
import com.myfit.app.data.WorkoutSession
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/**
 * Brings Zepp workouts into MyFit. Zepp records the session on the watch (time, heart rate, calories) and
 * copies it to Health Connect; MyFit holds the sets. Each finished MyFit session from the last week is
 * linked to the watch workout done the same day, so it shows the watch's time, heart rate and calories.
 */
object WatchSync {

    /** Watch workouts from the last [days] days, or empty if they can't be read (no permission yet). */
    suspend fun recent(health: HealthConnectManager, days: Long = 7): List<WatchWorkout> {
        if (!health.granted().containsAll(health.workoutPermissions)) return emptyList()
        return runCatching { health.watchWorkouts(Instant.now().minus(Duration.ofDays(days))) }.getOrDefault(emptyList())
    }

    /** Links unlinked sessions to watch workouts. Returns the sessions that were linked. */
    suspend fun link(repo: FitRepository, health: HealthConnectManager, workouts: List<WatchWorkout>): List<WorkoutSession> {
        if (workouts.isEmpty()) return emptyList()
        val since = LocalDate.now().minusDays(7).toEpochDay()
        val used = repo.linkedWatchIds().toMutableSet()
        val linked = mutableListOf<WorkoutSession>()
        for (s in repo.unlinkedSessions(since)) {
            val free = workouts.filter { it.id !in used }
            val end = s.finishedAt ?: continue
            val match = health.bestMatch(free, Instant.ofEpochMilli(s.startedAt), Instant.ofEpochMilli(end)) ?: continue
            used += match.id
            repo.attachWatch(s.id, match)?.let { linked += it }
        }
        return linked
    }
}
