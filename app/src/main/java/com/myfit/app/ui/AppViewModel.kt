package com.myfit.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.myfit.app.MyFitApp
import com.myfit.app.ai.AiProvider
import com.myfit.app.ai.MealAis
import com.myfit.app.data.BodyEntry
import com.myfit.app.data.DayTotal
import com.myfit.app.domain.Nutrition
import com.myfit.app.domain.NutritionTargets
import com.myfit.app.data.PlanDayFull
import com.myfit.app.data.Profile
import com.myfit.app.data.ScheduleSlot
import com.myfit.app.data.SetLog
import com.myfit.app.data.WorkoutSession
import com.myfit.app.domain.Exercises
import com.myfit.app.domain.Progression
import com.myfit.app.domain.Recommendation
import com.myfit.app.health.HealthConnectManager
import com.myfit.app.health.HealthSnapshot
import com.myfit.app.health.WatchSync
import com.myfit.app.health.WatchWorkout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class HealthState { CHECKING, UNAVAILABLE, NEEDS_INSTALL, NOT_CONNECTED, CONNECTED }

/** Shared state for the five main tabs. */
class AppViewModel(private val app: MyFitApp) : ViewModel() {
    private val repo = app.repo
    val health: HealthConnectManager = app.health

    val profile: StateFlow<Profile?> = repo.profile.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val body: StateFlow<List<BodyEntry>> = repo.bodyEntries.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val schedule: StateFlow<List<ScheduleSlot>> = repo.schedule.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val plan: StateFlow<List<PlanDayFull>> = repo.plan.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val sessions: StateFlow<List<WorkoutSession>> = repo.finishedSessions.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val sets: StateFlow<List<SetLog>> = repo.finishedSets.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Suggested weight for every exercise in the plan, keyed by plan-exercise id. */
    val recommendations: StateFlow<Map<Long, Recommendation>> =
        combine(repo.plan, repo.finishedSets, repo.profile, repo.bodyEntries, app.settings.sore) { plan, sets, profile, body, sore ->
            val bodyWeight = body.lastOrNull { it.weightKg != null }?.weightKg
            val byExercise = sets.groupBy { it.exerciseId }.mapValues { (_, v) -> v.sortedByDescending { it.loggedAt } }
            plan.flatMap { d -> Exercises.tempPlan(d.exercises, sore[d.day.dayOfWeek].orEmpty()).map { it.first } }.mapNotNull { pe ->
                val ex = Exercises.find(pe.exerciseId) ?: return@mapNotNull null
                pe.id to Progression.recommend(ex, pe, byExercise[pe.exerciseId].orEmpty(), bodyWeight, profile)
            }.toMap()
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /** Per exercise id, the heaviest set of the last finished workout that had it. */
    val lastSets: StateFlow<Map<String, SetLog>> =
        repo.finishedSets.map { sets ->
            sets.groupBy { it.exerciseId }.mapValues { (_, v) ->
                val lastSession = v.maxBy { it.loggedAt }.sessionId
                v.filter { it.sessionId == lastSession }.maxWith(compareBy<SetLog> { it.weightKg }.thenBy { it.reps })
            }
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /** Corrects sets of a finished workout. Charts, "last" weights and suggestions follow by themselves. */
    fun updateSets(sets: List<SetLog>) {
        viewModelScope.launch { repo.updateSets(sets) }
    }

    fun deleteSet(set: SetLog) {
        viewModelScope.launch { repo.deleteSet(set.id) }
    }

    /** Sore muscles per gym day; their exercises are skipped in a temporary plan. */
    val sore: StateFlow<Map<Int, Set<com.myfit.app.domain.Muscle>>> = app.settings.sore

    fun setSore(dayOfWeek: Int, muscles: Set<com.myfit.app.domain.Muscle>) = app.settings.setSore(dayOfWeek, muscles)

    /** Daily calorie and macro targets from profile + latest weight. */
    val targets: StateFlow<NutritionTargets?> =
        combine(repo.profile, repo.bodyEntries) { profile, body ->
            Nutrition.targets(profile, body.lastOrNull { it.weightKg != null }?.weightKg)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Food totals for the last 14 days (today included). */
    val dayTotals: StateFlow<List<DayTotal>> =
        repo.dayTotals(LocalDate.now().toEpochDay() - 13).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _bodySection = MutableStateFlow(false)

    /** Whether the Progress tab shows the Body section (true) or Lifts (false). */
    val bodySection: StateFlow<Boolean> = _bodySection.asStateFlow()

    fun showBody(body: Boolean) {
        _bodySection.value = body
    }

    val apiKey: StateFlow<String> = app.settings.apiKey

    val aiProvider: StateFlow<AiProvider> = app.settings.provider
    val aiKeys: StateFlow<Map<AiProvider, String>> = app.settings.keys
    val aiModels: StateFlow<Map<AiProvider, String>> = app.settings.models

    fun setAiProvider(p: AiProvider) {
        app.settings.setProvider(p)
        toast("Meals are now estimated with ${p.label}")
    }

    fun setAiKey(p: AiProvider, key: String) {
        app.settings.setKey(p, key)
        toast(if (key.isBlank()) "${p.label} key removed" else "${p.label} key saved")
    }

    fun setAiModel(p: AiProvider, model: String) {
        app.settings.setModel(p, model)
    }

    /** Models the saved key for [p] can use (asks the provider, so new models show up by themselves). */
    suspend fun listModels(p: AiProvider): List<String> = MealAis.listModels(p, app.settings.keys.value[p].orEmpty())

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _healthState = MutableStateFlow(HealthState.CHECKING)
    val healthState: StateFlow<HealthState> = _healthState.asStateFlow()

    private val _healthData = MutableStateFlow<HealthSnapshot?>(null)
    val healthData: StateFlow<HealthSnapshot?> = _healthData.asStateFlow()

    /** Recent workouts recorded on the watch (Zepp), newest first. */
    private val _watchWorkouts = MutableStateFlow<List<WatchWorkout>>(emptyList())
    val watchWorkouts: StateFlow<List<WatchWorkout>> = _watchWorkouts.asStateFlow()

    /** False until the person allows MyFit to read workouts and heart rate (new in 3.0). */
    private val _canReadWorkouts = MutableStateFlow(true)
    val canReadWorkouts: StateFlow<Boolean> = _canReadWorkouts.asStateFlow()

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    fun toast(message: String) {
        _messages.tryEmit(message)
    }

    /** Checks Health Connect, then pulls body readings and today's watch data. */
    fun refreshHealth(silent: Boolean = false) {
        if (_syncing.value) return
        viewModelScope.launch {
            _syncing.value = true
            try {
                _healthState.value = when (health.status()) {
                    HealthConnectManager.Status.UNAVAILABLE -> HealthState.UNAVAILABLE
                    HealthConnectManager.Status.NEEDS_INSTALL -> HealthState.NEEDS_INSTALL
                    HealthConnectManager.Status.AVAILABLE ->
                        if (health.granted().isEmpty()) HealthState.NOT_CONNECTED else HealthState.CONNECTED
                }
                if (_healthState.value != HealthState.CONNECTED) return@launch
                val imported = repo.importBody(health.readBody())
                _healthData.value = health.snapshot(app.settings.stepSource.value)
                _canReadWorkouts.value = health.granted().containsAll(health.workoutPermissions)
                val workouts = WatchSync.recent(health)
                _watchWorkouts.value = workouts
                val linked = WatchSync.link(repo, health, workouts)
                if (linked.isNotEmpty()) toast("Added Zepp heart rate and calories to ${linked.size} workout(s)")
                if (!silent) {
                    toast(if (imported > 0) "Synced. Imported $imported body reading(s)." else "Synced with Health Connect")
                }
            } catch (e: Exception) {
                if (!silent) toast("Sync failed: ${e.message}")
            } finally {
                _syncing.value = false
            }
        }
    }

    val stepSource: StateFlow<String?> = app.settings.stepSource

    fun setStepSource(pkg: String?) {
        app.settings.setStepSource(pkg)
        refreshHealth(silent = true)
    }

    fun saveProfile(profile: Profile, currentWeightKg: Float?) {
        viewModelScope.launch {
            repo.saveProfile(profile)
            if (currentWeightKg != null && currentWeightKg != repo.latestWeight()) {
                logBodyInternal(LocalDate.now().toEpochDay(), currentWeightKg, null)
            }
            toast("Profile saved")
        }
    }

    fun logBody(epochDay: Long, weightKg: Float?, bodyFatPct: Float?) {
        viewModelScope.launch {
            logBodyInternal(epochDay, weightKg, bodyFatPct)
            toast("Saved")
        }
    }

    private suspend fun logBodyInternal(epochDay: Long, weightKg: Float?, bodyFatPct: Float?) {
        repo.logBody(epochDay, weightKg, bodyFatPct)
        if (_healthState.value == HealthState.CONNECTED) health.writeBody(epochDay, weightKg, bodyFatPct)
    }

    fun deleteBody(epochDay: Long) {
        viewModelScope.launch { repo.deleteBody(epochDay) }
    }

    fun setSlot(dayOfWeek: Int, minuteOfDay: Int?) {
        viewModelScope.launch { repo.setSlot(dayOfWeek, minuteOfDay) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { AppViewModel(this[APPLICATION_KEY] as MyFitApp) }
        }
    }
}
