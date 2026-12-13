package com.myfit.app.health

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Mass
import androidx.health.connect.client.units.Percentage
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

data class BodyReading(val epochDay: Long, val weightKg: Float?, val bodyFatPct: Float?)

/** Steps today from one app (watch, phone…) as stored in Health Connect. */
data class StepSource(val pkg: String, val label: String, val steps: Long, val lastAt: Instant?)

/** A workout recorded by another app (the Zepp watch) and stored in Health Connect. */
data class WatchWorkout(
    val id: String,
    val title: String,
    val source: String,
    val start: Instant,
    val end: Instant,
    val avgHr: Int?,
    val maxHr: Int?,
    val kcal: Int?,
) {
    val minutes: Long get() = Duration.between(start, end).toMinutes()
}

data class HealthSnapshot(
    val stepsToday: Long?,
    /** Which app the step count comes from, and when it last sent data. */
    val stepsSource: String? = null,
    val stepsAt: Instant? = null,
    val stepSources: List<StepSource> = emptyList(),
    val activeKcalToday: Double?,
    val sleepLastNight: Duration?,
    val restingHr: Long?,
)

/**
 * Talks to Health Connect, Android's shared health store.
 * The Zepp app (Amazfit Balance 2) writes its watch data there; this app reads it back.
 */
class HealthConnectManager(private val context: Context) {

    enum class Status { AVAILABLE, NEEDS_INSTALL, UNAVAILABLE }

    val permissions: Set<String> = setOf(
        HealthPermission.getReadPermission(WeightRecord::class),
        HealthPermission.getWritePermission(WeightRecord::class),
        HealthPermission.getReadPermission(BodyFatRecord::class),
        HealthPermission.getWritePermission(BodyFatRecord::class),
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(RestingHeartRateRecord::class),
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getWritePermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
    )

    /** Needed to pull watch workouts; added in 3.0, so older installs must allow them once. */
    val workoutPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
    )

    private val client by lazy { HealthConnectClient.getOrCreate(context) }
    private val zone: ZoneId get() = ZoneId.systemDefault()

    fun status(): Status = when (HealthConnectClient.getSdkStatus(context)) {
        HealthConnectClient.SDK_AVAILABLE -> Status.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> Status.NEEDS_INSTALL
        else -> Status.UNAVAILABLE
    }

    /** Opens the Play Store page for Health Connect (only needed on Android 13 and older). */
    fun installIntent(): Intent =
        Intent(Intent.ACTION_VIEW).apply {
            setPackage("com.android.vending")
            data = Uri.parse("market://details?id=com.google.android.apps.healthdata&url=healthconnect%3A%2F%2Fonboarding")
            putExtra("overlay", true)
            putExtra("callerId", context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    suspend fun granted(): Set<String> =
        if (status() != Status.AVAILABLE) emptySet()
        else runCatching { client.permissionController.getGrantedPermissions() }.getOrDefault(emptySet())

    suspend fun readBody(days: Long = 120): List<BodyReading> {
        val since = Instant.now().minus(Duration.ofDays(days))
        val weights = runCatching {
            client.readRecords(ReadRecordsRequest(WeightRecord::class, TimeRangeFilter.after(since))).records
        }.getOrDefault(emptyList())
        val fats = runCatching {
            client.readRecords(ReadRecordsRequest(BodyFatRecord::class, TimeRangeFilter.after(since))).records
        }.getOrDefault(emptyList())

        // Sorted oldest→newest so the newest reading of each day wins.
        val weightByDay = weights.sortedBy { it.time }
            .associate { it.time.atZone(zone).toLocalDate().toEpochDay() to it.weight.inKilograms.toFloat() }
        val fatByDay = fats.sortedBy { it.time }
            .associate { it.time.atZone(zone).toLocalDate().toEpochDay() to it.percentage.value.toFloat() }

        return (weightByDay.keys + fatByDay.keys).sorted().map { day ->
            BodyReading(day, weightByDay[day], fatByDay[day])
        }
    }

    /**
     * Today's steps per app. Health Connect's combined total can mix the phone's own step counter with the watch,
     * which is why it may not match the watch. Reading per app lets us show exactly the watch's number.
     */
    suspend fun stepSources(): List<StepSource> {
        val start = LocalDate.now().atStartOfDay(zone).toInstant()
        val records = mutableListOf<StepsRecord>()
        var token: String? = null
        do {
            val page = client.readRecords(
                ReadRecordsRequest(StepsRecord::class, TimeRangeFilter.between(start, Instant.now()), pageToken = token)
            )
            records += page.records
            token = page.pageToken
        } while (token != null)
        return records.groupBy { it.metadata.dataOrigin.packageName }.map { (pkg, rs) ->
            StepSource(pkg, appLabel(pkg), rs.sumOf { it.count }, rs.maxOfOrNull { it.endTime })
        }.sortedByDescending { it.steps }
    }

    /**
     * Workouts other apps (Zepp) saved to Health Connect since [since], newest first, with heart rate and calories.
     * Zepp shares the time, type, heart rate and calories of a workout, but not the weights or reps.
     */
    suspend fun watchWorkouts(since: Instant): List<WatchWorkout> {
        val sessions = client.readRecords(
            ReadRecordsRequest(ExerciseSessionRecord::class, TimeRangeFilter.between(since, Instant.now()))
        ).records.filter { it.metadata.dataOrigin.packageName != context.packageName }
        return sessions.map { r ->
            val range = TimeRangeFilter.between(r.startTime, r.endTime)
            val hr = runCatching {
                client.aggregate(AggregateRequest(setOf(HeartRateRecord.BPM_AVG, HeartRateRecord.BPM_MAX), range))
            }.getOrNull()
            val kcal = runCatching {
                client.aggregate(AggregateRequest(setOf(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL), range))[
                    ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL
                ]?.inKilocalories
            }.getOrNull()
            WatchWorkout(
                id = r.metadata.id,
                title = r.title?.takeIf { it.isNotBlank() } ?: typeName(r.exerciseType),
                source = appLabel(r.metadata.dataOrigin.packageName),
                start = r.startTime,
                end = r.endTime,
                avgHr = hr?.get(HeartRateRecord.BPM_AVG)?.toInt(),
                maxHr = hr?.get(HeartRateRecord.BPM_MAX)?.toInt(),
                kcal = kcal?.toInt()?.takeIf { it > 0 },
            )
        }.sortedByDescending { it.start }
    }

    private fun typeName(type: Int): String = when (type) {
        ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING -> "Strength training"
        ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING -> "Weightlifting"
        ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS -> "Calisthenics"
        ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> "HIIT"
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING, ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> "Run"
        ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "Walk"
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING, ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> "Cycling"
        else -> "Workout"
    }

    /** The watch workout that best matches a MyFit session (most time overlapping, or nearest on the same day). */
    fun bestMatch(workouts: List<WatchWorkout>, start: Instant, end: Instant): WatchWorkout? {
        val day = start.atZone(zone).toLocalDate()
        return workouts.filter { it.start.atZone(zone).toLocalDate() == day }.maxByOrNull { w ->
            val overlap = Duration.between(maxOf(w.start, start), minOf(w.end, end)).toMinutes()
            if (overlap > 0) 100_000 + overlap else -Duration.between(w.end, start).abs().toMinutes()
        }
    }

    private fun appLabel(pkg: String): String = KNOWN[pkg] ?: runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    /** [preferredPkg]: the app to take steps from; null picks Zepp when it has data. */
    suspend fun snapshot(preferredPkg: String? = null): HealthSnapshot {
        val now = Instant.now()
        val startOfDay = LocalDate.now().atStartOfDay(zone).toInstant()
        val today = TimeRangeFilter.between(startOfDay, now)

        val sources = runCatching { stepSources() }.getOrDefault(emptyList())
        val chosen = sources.firstOrNull { it.pkg == preferredPkg }
            ?: sources.firstOrNull { it.pkg == ZEPP }
        val steps = chosen?.steps ?: runCatching {
            client.aggregate(AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), today))[StepsRecord.COUNT_TOTAL]
        }.getOrNull()

        val kcal = runCatching {
            client.aggregate(AggregateRequest(setOf(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL), today))[
                ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL
            ]?.inKilocalories
        }.getOrNull()

        val sleepFrom = LocalDate.now().minusDays(1).atTime(18, 0).atZone(zone).toInstant()
        val sleep = runCatching {
            client.readRecords(ReadRecordsRequest(SleepSessionRecord::class, TimeRangeFilter.between(sleepFrom, now)))
                .records
                .fold(Duration.ZERO) { acc, r -> acc.plus(Duration.between(r.startTime, r.endTime)) }
        }.getOrNull()?.takeIf { !it.isZero }

        val rhr = runCatching {
            client.readRecords(
                ReadRecordsRequest(RestingHeartRateRecord::class, TimeRangeFilter.after(now.minus(Duration.ofDays(7))))
            ).records.maxByOrNull { it.time }?.beatsPerMinute
        }.getOrNull()

        return HealthSnapshot(
            stepsToday = steps,
            stepsSource = chosen?.label ?: if (sources.size > 1) "all apps combined" else sources.firstOrNull()?.label,
            stepsAt = chosen?.lastAt ?: sources.maxOfOrNull { it.lastAt ?: Instant.EPOCH },
            stepSources = sources,
            activeKcalToday = kcal,
            sleepLastNight = sleep,
            restingHr = rhr,
        )
    }

    companion object {
        const val ZEPP = "com.huami.watch.hmwatchmanager"
        private val KNOWN = mapOf(
            ZEPP to "Zepp (your watch)",
            "com.google.android.apps.fitness" to "Google Fit",
            "com.google.android.apps.healthdata" to "This phone",
            "com.sec.android.app.shealth" to "Samsung Health",
            "com.myfit.app" to "MyFit",
        )
    }

    private fun offset(at: Instant): ZoneOffset = zone.rules.getOffset(at)

    /** Writes a weigh-in so Zepp and other apps can see it too. */
    suspend fun writeBody(epochDay: Long, weightKg: Float?, bodyFatPct: Float?): Boolean {
        val time = if (epochDay == LocalDate.now().toEpochDay()) Instant.now()
        else LocalDate.ofEpochDay(epochDay).atTime(12, 0).atZone(zone).toInstant()
        val records = buildList<Record> {
            weightKg?.let { add(WeightRecord(time = time, zoneOffset = offset(time), weight = Mass.kilograms(it.toDouble()))) }
            bodyFatPct?.let { add(BodyFatRecord(time = time, zoneOffset = offset(time), percentage = Percentage(it.toDouble()))) }
        }
        if (records.isEmpty()) return false
        return runCatching { client.insertRecords(records) }.isSuccess
    }

    /** Saves a finished gym session as a strength-training workout. */
    suspend fun writeWorkout(title: String, start: Instant, end: Instant): Boolean =
        runCatching {
            client.insertRecords(
                listOf(
                    ExerciseSessionRecord(
                        startTime = start,
                        startZoneOffset = offset(start),
                        endTime = end,
                        endZoneOffset = offset(end),
                        exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
                        title = title,
                    )
                )
            )
        }.isSuccess
}
