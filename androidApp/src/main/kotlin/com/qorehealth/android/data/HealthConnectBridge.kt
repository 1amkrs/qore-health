package com.qorehealth.android.data

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.qorehealth.core.domain.model.ActivityRecord
import com.qorehealth.core.domain.model.DataSource
import com.qorehealth.core.domain.model.HeartRateSample
import com.qorehealth.core.domain.model.HourlySteps
import com.qorehealth.core.domain.model.SleepSession
import com.qorehealth.core.domain.model.SleepStageSegment
import com.qorehealth.core.domain.model.SleepStageType
import com.qorehealth.core.domain.model.SyncCheckpoint
import com.qorehealth.core.domain.model.VitalsSummary
import com.qorehealth.core.domain.model.WorkoutSession
import com.qorehealth.core.domain.repository.HealthRepository
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import java.time.Duration
import kotlin.math.roundToInt

enum class HealthConnectAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE
}

data class HealthConnectSyncResult(
    val recordsSynced: Int,
    val message: String,
    val syncedEpochMs: Long = System.currentTimeMillis(),
    val succeeded: Boolean = true
)

/**
 * Privacy-first Android Health Connect sync bridge.
 * Reads only user-approved health records locally from Health Connect and saves
 * them into Qore Health's on-device database with DataSource.HEALTH_CONNECT.
 * Never invents missing values or sleep stages.
 */
class HealthConnectBridge(private val context: Context) {

    val readPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(RestingHeartRateRecord::class),
        HealthPermission.getReadPermission(OxygenSaturationRecord::class),
        HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class)
    )

    fun checkAvailability(): HealthConnectAvailability =
        when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED ->
                HealthConnectAvailability.UPDATE_REQUIRED
            else -> HealthConnectAvailability.UNAVAILABLE
        }

    suspend fun getGrantedPermissions(): Set<String> {
        if (checkAvailability() != HealthConnectAvailability.AVAILABLE) return emptySet()
        return runCatching {
            HealthConnectClient.getOrCreate(context).permissionController.getGrantedPermissions()
        }.getOrDefault(emptySet())
    }

    suspend fun hasAnyReadPermission(): Boolean {
        val granted = getGrantedPermissions()
        return granted.any { it in readPermissions }
    }

    suspend fun syncLastDays(
        days: Int = 14,
        healthRepo: HealthRepository
    ): HealthConnectSyncResult {
        if (checkAvailability() != HealthConnectAvailability.AVAILABLE) {
            return HealthConnectSyncResult(
                recordsSynced = 0,
                message = "Health Connect isn't available on this phone.",
                succeeded = false
            )
        }

        val client = runCatching { HealthConnectClient.getOrCreate(context) }.getOrElse {
            return HealthConnectSyncResult(
                recordsSynced = 0,
                message = "Couldn't open Health Connect.",
                succeeded = false
            )
        }

        val granted = runCatching { client.permissionController.getGrantedPermissions() }
            .getOrDefault(emptySet())
        if (granted.none { it in readPermissions }) {
            return HealthConnectSyncResult(
                recordsSynced = 0,
                message = "Allow Health Connect access to sync your data.",
                succeeded = false
            )
        }

        val now = java.time.Instant.now()
        val start = now.minus(Duration.ofDays(days.toLong()))
        val filter = TimeRangeFilter.between(start, now)
        val tz = TimeZone.currentSystemDefault()

        fun localDateOf(instant: java.time.Instant): LocalDate =
            Instant.fromEpochMilliseconds(instant.toEpochMilli()).toLocalDateTime(tz).date

        fun localHourOf(instant: java.time.Instant): Int =
            Instant.fromEpochMilliseconds(instant.toEpochMilli()).toLocalDateTime(tz).hour

        val stepsByDate = mutableMapOf<LocalDate, Long>()
        val hourlyByDate = mutableMapOf<LocalDate, MutableMap<Int, Int>>()
        val distanceByDate = mutableMapOf<LocalDate, Double>()
        val caloriesByDate = mutableMapOf<LocalDate, Double>()
        val activeMinutesByDate = mutableMapOf<LocalDate, Int>()
        val lastActivityTs = mutableMapOf<LocalDate, Long>()

        val workouts = mutableListOf<WorkoutSession>()
        val hrSamples = mutableListOf<HeartRateSample>()
        val hrBpmByDate = mutableMapOf<LocalDate, MutableList<Int>>()
        val restingHrByDate = mutableMapOf<LocalDate, Int>()
        val spo2ByDate = mutableMapOf<LocalDate, Int>()
        val hrvByDate = mutableMapOf<LocalDate, Int>()
        val lastVitalsTs = mutableMapOf<LocalDate, Long>()
        val sleepSessions = mutableListOf<SleepSession>()

        if (HealthPermission.getReadPermission(StepsRecord::class) in granted) {
            runCatching {
                client.readRecords(ReadRecordsRequest(StepsRecord::class, filter)).records
            }.getOrDefault(emptyList()).forEach { rec ->
                val date = localDateOf(rec.startTime)
                stepsByDate[date] = (stepsByDate[date] ?: 0L) + rec.count
                val hourMap = hourlyByDate.getOrPut(date) { mutableMapOf() }
                val hr = localHourOf(rec.startTime)
                hourMap[hr] = (hourMap[hr] ?: 0) + rec.count.toInt()
                lastActivityTs[date] = maxOf(lastActivityTs[date] ?: 0L, rec.endTime.toEpochMilli())
            }
        }

        if (HealthPermission.getReadPermission(DistanceRecord::class) in granted) {
            runCatching {
                client.readRecords(ReadRecordsRequest(DistanceRecord::class, filter)).records
            }.getOrDefault(emptyList()).forEach { rec ->
                val date = localDateOf(rec.startTime)
                distanceByDate[date] = (distanceByDate[date] ?: 0.0) + rec.distance.inMeters
                lastActivityTs[date] = maxOf(lastActivityTs[date] ?: 0L, rec.endTime.toEpochMilli())
            }
        }

        if (HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class) in granted) {
            runCatching {
                client.readRecords(ReadRecordsRequest(TotalCaloriesBurnedRecord::class, filter)).records
            }.getOrDefault(emptyList()).forEach { rec ->
                val date = localDateOf(rec.startTime)
                caloriesByDate[date] = (caloriesByDate[date] ?: 0.0) + rec.energy.inKilocalories
                lastActivityTs[date] = maxOf(lastActivityTs[date] ?: 0L, rec.endTime.toEpochMilli())
            }
        }

        if (HealthPermission.getReadPermission(ExerciseSessionRecord::class) in granted) {
            runCatching {
                client.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, filter)).records
            }.getOrDefault(emptyList()).forEach { rec ->
                val date = localDateOf(rec.startTime)
                val durationMin = Duration.between(rec.startTime, rec.endTime).toMinutes().toInt().coerceAtLeast(1)
                activeMinutesByDate[date] = (activeMinutesByDate[date] ?: 0) + durationMin
                lastActivityTs[date] = maxOf(lastActivityTs[date] ?: 0L, rec.endTime.toEpochMilli())
                val label = exerciseTypeLabel(rec.exerciseType)
                workouts += WorkoutSession(
                    id = "hc-workout-${rec.metadata.id}",
                    title = rec.title?.takeIf { it.isNotBlank() } ?: label,
                    category = label,
                    startEpochMs = rec.startTime.toEpochMilli(),
                    durationMinutes = durationMin,
                    distanceMeters = null,
                    caloriesKcal = null,
                    avgHeartRateBpm = null,
                    timeZoneId = tz.id,
                    source = DataSource.HEALTH_CONNECT
                )
            }
        }

        if (HealthPermission.getReadPermission(HeartRateRecord::class) in granted) {
            runCatching {
                client.readRecords(ReadRecordsRequest(HeartRateRecord::class, filter)).records
            }.getOrDefault(emptyList()).forEach { rec ->
                rec.samples.forEach { sample ->
                    val bpm = sample.beatsPerMinute.toInt()
                    val date = localDateOf(sample.time)
                    val epoch = sample.time.toEpochMilli()
                    hrBpmByDate.getOrPut(date) { mutableListOf() } += bpm
                    lastVitalsTs[date] = maxOf(lastVitalsTs[date] ?: 0L, epoch)
                    hrSamples += HeartRateSample(
                        id = "hc-hr-$epoch",
                        timestampEpochMs = epoch,
                        timeZoneId = tz.id,
                        bpm = bpm,
                        source = DataSource.HEALTH_CONNECT
                    )
                }
            }
        }

        if (HealthPermission.getReadPermission(RestingHeartRateRecord::class) in granted) {
            runCatching {
                client.readRecords(ReadRecordsRequest(RestingHeartRateRecord::class, filter)).records
            }.getOrDefault(emptyList()).sortedBy { it.time }.forEach { rec ->
                val date = localDateOf(rec.time)
                restingHrByDate[date] = rec.beatsPerMinute.toInt()
                lastVitalsTs[date] = maxOf(lastVitalsTs[date] ?: 0L, rec.time.toEpochMilli())
            }
        }

        if (HealthPermission.getReadPermission(OxygenSaturationRecord::class) in granted) {
            runCatching {
                client.readRecords(ReadRecordsRequest(OxygenSaturationRecord::class, filter)).records
            }.getOrDefault(emptyList()).sortedBy { it.time }.forEach { rec ->
                val date = localDateOf(rec.time)
                spo2ByDate[date] = rec.percentage.value.roundToInt()
                lastVitalsTs[date] = maxOf(lastVitalsTs[date] ?: 0L, rec.time.toEpochMilli())
            }
        }

        if (HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class) in granted) {
            runCatching {
                client.readRecords(ReadRecordsRequest(HeartRateVariabilityRmssdRecord::class, filter)).records
            }.getOrDefault(emptyList()).sortedBy { it.time }.forEach { rec ->
                val date = localDateOf(rec.time)
                hrvByDate[date] = rec.heartRateVariabilityMillis.roundToInt()
                lastVitalsTs[date] = maxOf(lastVitalsTs[date] ?: 0L, rec.time.toEpochMilli())
            }
        }

        if (HealthPermission.getReadPermission(SleepSessionRecord::class) in granted) {
            runCatching {
                client.readRecords(ReadRecordsRequest(SleepSessionRecord::class, filter)).records
            }.getOrDefault(emptyList()).forEach { rec ->
                val totalMin = Duration.between(rec.startTime, rec.endTime).toMinutes().toInt().coerceAtLeast(1)
                val endDate = localDateOf(rec.endTime)
                val mappedStages = rec.stages.mapNotNull { st ->
                    val type = when (st.stage) {
                        SleepSessionRecord.STAGE_TYPE_DEEP -> SleepStageType.DEEP
                        SleepSessionRecord.STAGE_TYPE_LIGHT -> SleepStageType.LIGHT
                        SleepSessionRecord.STAGE_TYPE_REM -> SleepStageType.REM
                        SleepSessionRecord.STAGE_TYPE_AWAKE,
                        SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED -> SleepStageType.AWAKE
                        else -> null
                    }
                    type?.let {
                        SleepStageSegment(
                            stage = it,
                            startEpochMs = st.startTime.toEpochMilli(),
                            endEpochMs = st.endTime.toEpochMilli()
                        )
                    }
                }
                val hasRealStages = mappedStages.isNotEmpty()
                fun sumStageMinutes(t: SleepStageType): Int? {
                    if (!hasRealStages) return null
                    val total = mappedStages.filter { it.stage == t }
                        .sumOf { ((it.endEpochMs - it.startEpochMs) / 60_000L).coerceAtLeast(0L) }
                        .toInt()
                    return total.takeIf { it > 0 }
                }

                sleepSessions += SleepSession(
                    id = "hc-sleep-$endDate",
                    date = endDate,
                    startEpochMs = rec.startTime.toEpochMilli(),
                    endEpochMs = rec.endTime.toEpochMilli(),
                    timeZoneId = tz.id,
                    totalDurationMinutes = totalMin,
                    deepMinutes = sumStageMinutes(SleepStageType.DEEP),
                    lightMinutes = sumStageMinutes(SleepStageType.LIGHT),
                    remMinutes = sumStageMinutes(SleepStageType.REM),
                    awakeMinutes = sumStageMinutes(SleepStageType.AWAKE),
                    sleepScore = null,
                    stages = mappedStages,
                    source = DataSource.HEALTH_CONNECT
                )
            }
        }

        var totalSaved = 0

        val allActivityDates = (stepsByDate.keys + distanceByDate.keys + caloriesByDate.keys + activeMinutesByDate.keys)
        for (date in allActivityDates) {
            val hourly = hourlyByDate[date]
                ?.entries
                ?.sortedBy { it.key }
                ?.map { HourlySteps(it.key, it.value) }
                ?: emptyList()
            healthRepo.upsertActivity(
                ActivityRecord(
                    id = "hc-activity-$date",
                    timestampEpochMs = lastActivityTs[date] ?: now.toEpochMilli(),
                    timeZoneId = tz.id,
                    date = date,
                    steps = (stepsByDate[date] ?: 0L).toInt(),
                    distanceMeters = distanceByDate[date] ?: 0.0,
                    caloriesKcal = (caloriesByDate[date] ?: 0.0).roundToInt(),
                    activeMinutes = activeMinutesByDate[date] ?: 0,
                    hourlyBreakdown = hourly,
                    source = DataSource.HEALTH_CONNECT
                )
            )
            totalSaved++
        }

        for (w in workouts) {
            healthRepo.upsertWorkout(w)
            totalSaved++
        }

        if (hrSamples.isNotEmpty()) {
            healthRepo.upsertHeartRateSamples(hrSamples)
            totalSaved += hrSamples.size
        }

        val allVitalDates = (hrBpmByDate.keys + restingHrByDate.keys + spo2ByDate.keys + hrvByDate.keys)
        for (date in allVitalDates) {
            val bpms = hrBpmByDate[date]
            val avg = bpms?.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
            val min = bpms?.minOrNull()
            val max = bpms?.maxOrNull()
            healthRepo.upsertVitals(
                VitalsSummary(
                    id = "hc-vitals-$date",
                    timestampEpochMs = lastVitalsTs[date] ?: now.toEpochMilli(),
                    timeZoneId = tz.id,
                    date = date,
                    avgHeartRateBpm = avg,
                    restingHeartRateBpm = restingHrByDate[date],
                    minHeartRateBpm = min,
                    maxHeartRateBpm = max,
                    hrvMs = hrvByDate[date],
                    spo2Percent = spo2ByDate[date],
                    stressScore = null,
                    source = DataSource.HEALTH_CONNECT
                )
            )
            totalSaved++
        }

        for (session in sleepSessions.sortedBy { it.totalDurationMinutes }) {
            healthRepo.upsertSleep(session)
            totalSaved++
        }

        val syncedAt = System.currentTimeMillis()
        val msg = if (totalSaved > 0) {
            "Synced $totalSaved records from Health Connect."
        } else {
            "Connected. No recent records found in Health Connect."
        }

        healthRepo.saveSyncCheckpoint(
            SyncCheckpoint(
                deviceAddress = "HEALTH_CONNECT",
                lastSyncEpochMs = syncedAt,
                lastSyncTimeZoneId = tz.id,
                recordsSynced = totalSaved,
                statusMessage = msg
            )
        )

        return HealthConnectSyncResult(
            recordsSynced = totalSaved,
            message = msg,
            syncedEpochMs = syncedAt,
            succeeded = true
        )
    }

    private fun exerciseTypeLabel(type: Int): String = when (type) {
        ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "Walk"
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> "Run"
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING,
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> "Cycle"
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL,
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> "Swim"
        ExerciseSessionRecord.EXERCISE_TYPE_YOGA -> "Yoga"
        ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
        ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING -> "Strength"
        ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> "Hike"
        ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> "HIIT"
        else -> "Workout"
    }
}
