package com.myfit.app.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.myfit.app.MyFitApp
import com.myfit.app.data.PlanExercise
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant

data class ExerciseBlock(
    val plan: PlanExercise,
    val exercise: Exercise,
    val rec: Recommendation,
    val sets: List<SetLog>,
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

    init {
        viewModelScope.launch {
            val id = repo.startOrResume(dayOfWeek)
            val session = repo.session(id) ?: return@launch
            val planned = repo.planFor(dayOfWeek)
            val profile = repo.profile.first()
            restBetweenExercises = PlanGenerator.restBetweenExercises(profile.goal)
            val bodyWeight = repo.latestWeight()
            val recs = planned.associate { pe ->
                pe.id to Progression.recommend(
                    Exercises.get(pe.exerciseId), pe, repo.history(pe.exerciseId, id), bodyWeight, profile,
                )
            }
            repo.setsFor(id).collect { sets ->
                _state.update { st ->
                    st.copy(
                        loading = false,
                        sessionId = id,
                        title = session.title,
                        blocks = planned.mapNotNull { pe ->
                            val ex = Exercises.find(pe.exerciseId) ?: return@mapNotNull null
                            ExerciseBlock(pe, ex, recs.getValue(pe.id), sets.filter { it.exerciseId == pe.exerciseId })
                        },
                    )
                }
            }
        }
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
            val synced = session?.finishedAt?.let { end ->
                app.health.writeWorkout(session.title, Instant.ofEpochMilli(session.startedAt), Instant.ofEpochMilli(end))
            } ?: false
            val volume = sets.sumOf { (it.weightKg * it.reps).toDouble() }.toFloat()
            val minutes = session?.finishedAt?.let { (it - session.startedAt) / 60_000 } ?: 0
            onFinished(
                "Workout saved: ${sets.size} sets, ${fmtKg(volume)} kg lifted, $minutes min" +
                    if (synced) " · sent to Health Connect" else ""
            )
        }
    }

    companion object {
        fun factory(dayOfWeek: Int): ViewModelProvider.Factory = viewModelFactory {
            initializer { WorkoutViewModel(this[APPLICATION_KEY] as MyFitApp, dayOfWeek) }
        }
    }
}
