package com.myfit.app.health

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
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

data class HealthSnapshot(
    val stepsToday: Long?,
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

    suspend fun snapshot(): HealthSnapshot {
        val now = Instant.now()
        val startOfDay = LocalDate.now().atStartOfDay(zone).toInstant()
        val today = TimeRangeFilter.between(startOfDay, now)

        val steps = runCatching {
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

        return HealthSnapshot(steps, kcal, sleep, rhr)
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
