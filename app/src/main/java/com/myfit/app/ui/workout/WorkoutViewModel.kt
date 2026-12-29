package com.myfit.app.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.myfit.app.MyFitApp
import com.myfit.app.health.WatchSync
import com.myfit.app.data.PlanExercise
import com.myfit.app.data.Profile
import com.myfit.app.data.SetLog
import com.myfit.app.domain.Exercise
import com.myfit.app.domain.Exercises
import com.myfit.app.domain.PlanGenerator
import com.myfit.app.domain.Progression
import com.myfit.app.domain.Recommendation
import com.myfit.app.ui.fmtKg
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant

data class ExerciseBlock(
    val plan: PlanExercise,
    val exercise: Exercise,
    val rec: Recommendation,
    val sets: List<SetLog>,
    /** Set when this exercise replaces the planned one (machine taken). */
    val swappedFrom: Exercise? = null,
    /** Added by hand for this workout only. */
    val extra: Boolean = false,
)

data class WorkoutUi(
    val loading: Boolean = true,
    val sessionId: Long = 0,
    val title: String = "",
    val blocks: List<ExerciseBlock> = emptyList(),
    val restEndsAt: Long? = null,
    val restTotalSec: Int = 0,
    val restLabel: String = "",
)

class WorkoutViewModel(private val app: MyFitApp, private val dayOfWeek: Int) : ViewModel() {
    private val repo = app.repo
    private val _state = MutableStateFlow(WorkoutUi())
    val state: StateFlow<WorkoutUi> = _state.asStateFlow()

    private var restBetweenExercises = 120
    private var restJob: Job? = null
    private var planned: List<PlanExercise> = emptyList()
    private var profile: Profile = Profile()
    private var bodyWeight: Float? = null
    private val recCache = mutableMapOf<Pair<Long, String>, Recommendation>()

    /** Today's swaps: plan-exercise id → exercise done instead. */
    private val swaps = MutableStateFlow<Map<Long, String>>(emptyMap())

    /** Exercises added by hand today, on top of the plan. */
    private val extras = MutableStateFlow<List<String>>(emptyList())

    init {
        viewModelScope.launch {
            val id = repo.startOrResume(dayOfWeek)
            val session = repo.session(id) ?: return@launch
            val sore = app.settings.sore.value[dayOfWeek].orEmpty()
            planned = Exercises.tempPlan(repo.planFor(dayOfWeek), sore).map { it.first }
            profile = repo.profile.first()
            restBetweenExercises = PlanGenerator.restBetweenExercises(profile.goal)
            bodyWeight = repo.latestWeight()
            val logged = repo.setsForOnce(id).map { it.exerciseId }.toSet()
            val added = app.settings.extras(id)
            swaps.value = inferSwaps(logged - added.toSet())
            // Anything logged that is neither planned nor a swap is an extra too, so no logged set is ever hidden.
            extras.value = (added + (logged - planned.map { it.exerciseId }.toSet() - swaps.value.values.toSet())).distinct()
            combine(repo.setsFor(id), swaps, extras) { sets, sw, ex -> Triple(sets, sw, ex) }.collect { (sets, sw, extraIds) ->
                val blocks = planned.mapNotNull { pe ->
                    val exId = sw[pe.id] ?: pe.exerciseId
                    val ex = Exercises.find(exId) ?: return@mapNotNull null
                    val p = pe.copy(exerciseId = exId)
                    ExerciseBlock(
                        p, ex, rec(p, ex, id), sets.filter { it.exerciseId == exId },
                        swappedFrom = Exercises.find(pe.exerciseId).takeIf { exId != pe.exerciseId },
                    )
                } + extraIds.mapNotNull { exId ->
                    val ex = Exercises.find(exId) ?: return@mapNotNull null
                    val p = extraPlan(ex)
                    ExerciseBlock(p, ex, rec(p, ex, id), sets.filter { it.exerciseId == exId }, extra = true)
                }
                _state.update { st -> st.copy(loading = false, sessionId = id, title = session.title, blocks = blocks) }
            }
        }
    }

    /** A stand-in plan line for an extra. Its id is negative, so it never clashes with a real plan line. */
    private fun extraPlan(ex: Exercise): PlanExercise {
        val g = PlanGenerator.extra(ex, profile.goal, profile.experience)
        return PlanExercise(
            id = -1L - Exercises.all.indexOf(ex), dayOfWeek = dayOfWeek, position = 0, exerciseId = ex.id,
            sets = g.sets, repsMin = g.repsMin, repsMax = g.repsMax, restSec = g.restSec,
        )
    }

    fun addExtra(exerciseId: String) = setExtras(extras.value + exerciseId)

    fun removeExtra(block: ExerciseBlock) = setExtras(extras.value - block.exercise.id)

    private fun setExtras(ids: List<String>) {
        extras.value = ids.distinct()
        app.settings.setExtras(_state.value.sessionId, extras.value)
    }

    private suspend fun rec(pe: PlanExercise, ex: Exercise, sessionId: Long): Recommendation =
        recCache.getOrPut(pe.id to ex.id) {
            Progression.recommend(ex, pe, repo.history(ex.id, sessionId), bodyWeight, profile)
        }

    /** When a workout is resumed, sets logged for a swap tell us which swap was made. */
    private fun inferSwaps(logged: Set<String>): Map<Long, String> {
        val out = mutableMapOf<Long, String>()
        for (exId in logged - planned.map { it.exerciseId }.toSet()) {
            planned.firstOrNull { pe ->
                pe.id !in out && pe.exerciseId !in logged && Exercises.alternatives(pe.exerciseId).any { it.id == exId }
            }?.let { out[it.id] = exId }
        }
        return out
    }

    /** Do [exerciseId] instead of the planned exercise today, and in the plan from now on if [always]. */
    fun swap(block: ExerciseBlock, exerciseId: String, always: Boolean) {
        val planId = block.plan.id
        val original = planned.firstOrNull { it.id == planId } ?: return
        viewModelScope.launch {
            if (always) {
                repo.swapPlanExercise(planId, exerciseId)
                planned = planned.map { if (it.id == planId) it.copy(exerciseId = exerciseId) else it }
                swaps.update { it + (planId to exerciseId) }
            } else {
                swaps.update { if (exerciseId == original.exerciseId) it - planId else it + (planId to exerciseId) }
            }
        }
    }

    fun undoSwap(block: ExerciseBlock) {
        swaps.update { it - block.plan.id }
    }

    fun logSet(block: ExerciseBlock, weightKg: Float, reps: Int) {
        viewModelScope.launch {
            repo.logSet(_state.value.sessionId, block.exercise.id, weightKg, reps)
            val done = block.sets.size + 1
            val blocks = _state.value.blocks
            val index = blocks.indexOfFirst { it.plan.id == block.plan.id }
            when {
                done < block.plan.sets ->
                    startRest(block.plan.restSec, "Set ${done + 1} of ${block.exercise.name}")
                index in 0 until blocks.lastIndex ->
                    startRest(restBetweenExercises, "Next exercise: ${blocks[index + 1].exercise.name}")
            }
        }
    }

    /** Logging after a Zepp workout: records the remaining sets at the suggested weight and reps, without rest timers. */
    fun logAsSuggested(block: ExerciseBlock) {
        viewModelScope.launch {
            repeat((block.plan.sets - block.sets.size).coerceAtLeast(0)) {
                repo.logSet(_state.value.sessionId, block.exercise.id, block.rec.weightKg, block.plan.repsMax)
            }
        }
    }

    fun updateSets(sets: List<SetLog>) {
        viewModelScope.launch { repo.updateSets(sets) }
    }

    fun deleteSet(set: SetLog) {
        viewModelScope.launch { repo.deleteSet(set.id) }
    }

    fun startRest(seconds: Int, label: String) {
        restJob?.cancel()
        _state.update {
            it.copy(restEndsAt = System.currentTimeMillis() + seconds * 1000L, restTotalSec = seconds, restLabel = label)
        }
        restJob = viewModelScope.launch {
            while (true) {
                val end = _state.value.restEndsAt ?: return@launch
                val left = end - System.currentTimeMillis()
                if (left <= 0) break
                delay(minOf(left, 500L))
            }
            RestNotifier.restOver(app, _state.value.restLabel)
            _state.update { it.copy(restEndsAt = null) }
        }
    }

    fun addRest(seconds: Int) {
        _state.update { s ->
            val end = s.restEndsAt ?: return@update s
            s.copy(restEndsAt = end + seconds * 1000L, restTotalSec = s.restTotalSec + seconds)
        }
    }

    fun skipRest() {
        restJob?.cancel()
        _state.update { it.copy(restEndsAt = null) }
    }

    /** Saves the workout (and sends it to Health Connect), then reports a one-line summary. */
    fun finish(onFinished: (String) -> Unit) {
        viewModelScope.launch {
            restJob?.cancel()
            val id = _state.value.sessionId
            val sets = repo.setsForOnce(id)
            if (sets.isEmpty()) {
                repo.deleteSession(id)
                onFinished("Workout discarded. No sets were logged.")
                return@launch
            }
            val session = repo.finish(id)
            // The temporary plan for sore muscles was for this one workout.
            app.settings.setSore(dayOfWeek, emptySet())
            // If Zepp recorded this workout, take its time, heart rate and calories, and don't add a second
            // copy to Health Connect. Otherwise save MyFit's own session there.
            val watch = WatchSync.recent(app.health, days = 30)
            val linked = WatchSync.link(repo, app.health, watch).firstOrNull { it.id == id }
            val synced = if (linked != null || watch.isNotEmpty()) false else session?.finishedAt?.let { end ->
                app.health.writeWorkout(session.title, Instant.ofEpochMilli(session.startedAt), Instant.ofEpochMilli(end))
            } ?: false
            val s = linked ?: session
            val volume = sets.sumOf { (it.weightKg * it.reps).toDouble() }.toFloat()
            val minutes = s?.finishedAt?.let { (it - s.startedAt) / 60_000 } ?: 0
            onFinished(
                "Workout saved: ${sets.size} sets, ${fmtKg(volume)} kg lifted, $minutes min" +
                    when {
                        linked != null -> " · matched your Zepp workout" +
                            (linked.avgHr?.let { ", avg $it bpm" } ?: "") + (linked.kcal?.let { ", $it kcal" } ?: "")
                        synced -> " · sent to Health Connect"
                        else -> ""
                    }
            )
        }
    }

    companion object {
        fun factory(dayOfWeek: Int): ViewModelProvider.Factory = viewModelFactory {
            initializer { WorkoutViewModel(this[APPLICATION_KEY] as MyFitApp, dayOfWeek) }
        }
    }
}
