package com.qorehealth.android.data

import android.content.Context
import android.content.Intent
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateGroupByDurationRequest
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.qorehealth.core.domain.model.ActivityRecord
import com.qorehealth.core.domain.model.CalorieMode
import com.qorehealth.core.domain.model.DataSource
import com.qorehealth.core.domain.model.HealthConnectMetricPermission
import com.qorehealth.core.domain.model.HealthConnectSourceSummary
import com.qorehealth.core.domain.model.HealthConnectSyncPrefs
import com.qorehealth.core.domain.model.HeartRateSample
import com.qorehealth.core.domain.model.HourlySteps
import com.qorehealth.core.domain.model.SleepSession
import com.qorehealth.core.domain.model.SleepStageSegment
import com.qorehealth.core.domain.model.SleepStageType
import com.qorehealth.core.domain.model.SyncCheckpoint
import com.qorehealth.core.domain.model.VitalsSummary
import com.qorehealth.core.domain.model.WorkoutSession
import com.qorehealth.core.domain.repository.HealthRepository
import com.qorehealth.core.domain.usecase.HealthMath
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import java.time.Duration
import java.time.LocalDateTime
import java.time.Period
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlin.reflect.KClass

enum class HealthConnectAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE
}

data class HealthConnectSyncResult(
    val recordsSynced: Int,
    val message: String,
    val syncedEpochMs: Long = System.currentTimeMillis(),
    val succeeded: Boolean = true,
    val resolvedCalorieMode: CalorieMode = CalorieMode.ACTIVE,
    val sources: List<HealthConnectSourceSummary> = emptyList(),
    val truncated: Boolean = false
)

/**
 * Production-grade, privacy-first Android Health Connect sync engine.
 *
 * Features:
 * - Serialized via Mutex so auto-sync and manual sync never race.
 * - Optional per-app source pinning (`dataOriginFilter`) across every metric.
 * - Per-source today's preview with real Android app labels and unit-anomaly warnings.
 * - Deduplicating local-midnight aggregation for daily/hourly activity and heart rate.
 * - Real workout metrics (distance, calories, avg HR) aggregated per session origin.
 * - Interval-merged sleep stages, 1-minute HR downsampling, and fail-safe atomic DB swaps.
 */
class HealthConnectBridge(private val context: Context) {

    private val syncMutex = Mutex()

    private val permissionCatalog: List<Pair<String, String>> = listOf(
        HealthPermission.getReadPermission(StepsRecord::class) to "Steps",
        HealthPermission.getReadPermission(DistanceRecord::class) to "Distance",
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class) to "Active kcal",
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class) to "Total kcal",
        HealthPermission.getReadPermission(ExerciseSessionRecord::class) to "Workouts",
        HealthPermission.getReadPermission(HeartRateRecord::class) to "Heart rate",
        HealthPermission.getReadPermission(RestingHeartRateRecord::class) to "Resting HR",
        HealthPermission.getReadPermission(OxygenSaturationRecord::class) to "Blood oxygen",
        HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class) to "HRV",
        HealthPermission.getReadPermission(SleepSessionRecord::class) to "Sleep"
    )

    val readPermissions: Set<String> = permissionCatalog.map { it.first }.toSet()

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

    suspend fun getMissingPermissions(): Set<String> = readPermissions - getGrantedPermissions()

    suspend fun getPermissionStatuses(): List<HealthConnectMetricPermission> {
        val granted = getGrantedPermissions()
        return permissionCatalog.map { (perm, label) ->
            HealthConnectMetricPermission(
                permissionKey = perm,
                label = label,
                granted = perm in granted
            )
        }
    }

    fun openHealthConnectSettings(): Boolean = runCatching {
        val intent = Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    suspend fun sync(
        prefs: HealthConnectSyncPrefs,
        healthRepo: HealthRepository,
        onStage: (String) -> Unit = {}
    ): HealthConnectSyncResult = syncMutex.withLock {
        val days = prefs.syncWindowDays.coerceIn(7, 30)
        val originFilter: Set<DataOrigin> = prefs.preferredSourcePackage
            ?.takeIf { it.isNotBlank() }
            ?.let { setOf(DataOrigin(it)) }
            ?: emptySet()

        if (checkAvailability() != HealthConnectAvailability.AVAILABLE) {
            return@withLock HealthConnectSyncResult(
                recordsSynced = 0,
                message = "Health Connect isn't available on this phone.",
                succeeded = false
            )
        }

        val client = runCatching { HealthConnectClient.getOrCreate(context) }.getOrElse {
            return@withLock HealthConnectSyncResult(
                recordsSynced = 0,
                message = "Couldn't open Health Connect.",
                succeeded = false
            )
        }

        val granted = runCatching { client.permissionController.getGrantedPermissions() }
            .getOrElse {
                return@withLock HealthConnectSyncResult(
                    recordsSynced = 0,
                    message = "Couldn't check Health Connect permissions.",
                    succeeded = false
                )
            }
        if (granted.none { it in readPermissions }) {
            return@withLock HealthConnectSyncResult(
                recordsSynced = 0,
                message = "Allow Health Connect access to sync your data.",
                succeeded = false
            )
        }

        val zoneId = ZoneId.systemDefault()
        val tz = TimeZone.currentSystemDefault()
        val todayJava = java.time.LocalDate.now(zoneId)
        val startDateJava = todayJava.minusDays((days - 1).toLong())
        val startLdt = startDateJava.atStartOfDay()
        val nowLdt = LocalDateTime.now(zoneId)
        val dayEndExclusiveLdt = todayJava.plusDays(1).atStartOfDay()
        val todayStartLdt = todayJava.atStartOfDay()

        val periodFilter = TimeRangeFilter.between(startLdt, dayEndExclusiveLdt)
        val instantFilter = TimeRangeFilter.between(
            startLdt.atZone(zoneId).toInstant(),
            nowLdt.atZone(zoneId).toInstant()
        )
        val detailDays = minOf(days, 14)
        val detailStartLdt = todayJava.minusDays((detailDays - 1).toLong()).atStartOfDay()
        val detailFilter = TimeRangeFilter.between(
            detailStartLdt.atZone(zoneId).toInstant(),
            nowLdt.atZone(zoneId).toInstant()
        )
        val detailPeriodFilter = TimeRangeFilter.between(detailStartLdt, nowLdt)
        val todayFilter = TimeRangeFilter.between(todayStartLdt, dayEndExclusiveLdt)
        val todayInstantFilter = TimeRangeFilter.between(
            todayStartLdt.atZone(zoneId).toInstant(),
            nowLdt.atZone(zoneId).toInstant()
        )

        fun toKDate(d: java.time.LocalDate): LocalDate = LocalDate(d.year, d.monthValue, d.dayOfMonth)
        fun toKDate(inst: java.time.Instant): LocalDate =
            Instant.fromEpochMilliseconds(inst.toEpochMilli()).toLocalDateTime(tz).date

        var succeededQueries = 0
        var failedQueries = 0
        var anyTruncated = false
        val discoveredPackages = linkedSetOf<String>()

        suspend fun <T> trackQuery(block: suspend () -> T): T? =
            runCatching { block() }.fold(
                onSuccess = {
                    succeededQueries++
                    it
                },
                onFailure = {
                    failedQueries++
                    null
                }
            )

        val stepsByDate = mutableMapOf<LocalDate, Long>()
        val hourlyByDate = mutableMapOf<LocalDate, MutableMap<Int, Int>>()
        val distanceByDate = mutableMapOf<LocalDate, Double>()
        val activeCaloriesByDate = mutableMapOf<LocalDate, Double>()
        val totalCaloriesByDate = mutableMapOf<LocalDate, Double>()
        val activeMinutesByDate = mutableMapOf<LocalDate, Int>()

        val workouts = mutableListOf<WorkoutSession>()
        val rawHrSamples = mutableListOf<HeartRateSample>()
        val hrAvgByDate = mutableMapOf<LocalDate, Int>()
        val hrMinByDate = mutableMapOf<LocalDate, Int>()
        val hrMaxByDate = mutableMapOf<LocalDate, Int>()
        val hrBpmRawByDate = mutableMapOf<LocalDate, MutableList<Int>>()
        val restingHrRawByDate = mutableMapOf<LocalDate, MutableList<Int>>()
        val spo2RawByDate = mutableMapOf<LocalDate, MutableList<Int>>()
        val hrvRawByDate = mutableMapOf<LocalDate, MutableList<Int>>()
        val sleepCandidates = mutableMapOf<LocalDate, MutableList<SleepSession>>()

        // Discover contributing source apps across Health Connect (unfiltered so users can always switch)
        onStage("Checking source apps…")
        val discoverMetrics = buildSet {
            if (HealthPermission.getReadPermission(StepsRecord::class) in granted) add(StepsRecord.COUNT_TOTAL)
            if (HealthPermission.getReadPermission(DistanceRecord::class) in granted) add(DistanceRecord.DISTANCE_TOTAL)
            if (HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class) in granted) {
                add(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)
            }
            if (HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class) in granted) {
                add(TotalCaloriesBurnedRecord.ENERGY_TOTAL)
            }
            if (HealthPermission.getReadPermission(HeartRateRecord::class) in granted) add(HeartRateRecord.BPM_AVG)
            if (HealthPermission.getReadPermission(ExerciseSessionRecord::class) in granted) {
                add(ExerciseSessionRecord.EXERCISE_DURATION_TOTAL)
            }
        }
        if (discoverMetrics.isNotEmpty()) {
            runCatching {
                client.aggregate(
                    AggregateRequest(
                        metrics = discoverMetrics,
                        timeRangeFilter = periodFilter
                    )
                ).dataOrigins.forEach { discoveredPackages += it.packageName }
            }
        }

        // 1. Steps (daily + hourly)
        if (HealthPermission.getReadPermission(StepsRecord::class) in granted) {
            onStage("Reading steps…")
            trackQuery {
                client.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(
                        metrics = setOf(StepsRecord.COUNT_TOTAL),
                        timeRangeFilter = periodFilter,
                        timeRangeSlicer = Period.ofDays(1),
                        dataOriginFilter = originFilter
                    )
                )
            }?.forEach { bucket ->
                bucket.result.dataOrigins.forEach { discoveredPackages += it.packageName }
                val count = bucket.result[StepsRecord.COUNT_TOTAL]
                if (count != null && count > 0L) {
                    stepsByDate[toKDate(bucket.startTime.toLocalDate())] = count
                }
            }

            trackQuery {
                client.aggregateGroupByDuration(
                    AggregateGroupByDurationRequest(
                        metrics = setOf(StepsRecord.COUNT_TOTAL),
                        timeRangeFilter = detailPeriodFilter,
                        timeRangeSlicer = Duration.ofHours(1),
                        dataOriginFilter = originFilter
                    )
                )
            }?.forEach { bucket ->
                val count = bucket.result[StepsRecord.COUNT_TOTAL]
                if (count != null && count > 0L) {
                    val ldt = Instant.fromEpochMilliseconds(bucket.startTime.toEpochMilli())
                        .toLocalDateTime(tz)
                    val hourMap = hourlyByDate.getOrPut(ldt.date) { mutableMapOf() }
                    hourMap[ldt.hour] = (hourMap[ldt.hour] ?: 0) + count.toInt()
                }
            }
        }

        // 2. Distance & Calories
        val hasDistPerm = HealthPermission.getReadPermission(DistanceRecord::class) in granted
        val hasActiveCalPerm = HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class) in granted
        val hasTotalCalPerm = HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class) in granted
        if (hasDistPerm || hasActiveCalPerm || hasTotalCalPerm) {
            onStage("Reading distance & calories…")
        }
        if (hasDistPerm) {
            trackQuery {
                client.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(
                        metrics = setOf(DistanceRecord.DISTANCE_TOTAL),
                        timeRangeFilter = periodFilter,
                        timeRangeSlicer = Period.ofDays(1),
                        dataOriginFilter = originFilter
                    )
                )
            }?.forEach { bucket ->
                bucket.result.dataOrigins.forEach { discoveredPackages += it.packageName }
                val meters = bucket.result[DistanceRecord.DISTANCE_TOTAL]?.inMeters
                if (meters != null && meters > 0.0) {
                    distanceByDate[toKDate(bucket.startTime.toLocalDate())] = meters
                }
            }
        }
        if (hasActiveCalPerm) {
            trackQuery {
                client.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(
                        metrics = setOf(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL),
                        timeRangeFilter = periodFilter,
                        timeRangeSlicer = Period.ofDays(1),
                        dataOriginFilter = originFilter
                    )
                )
            }?.forEach { bucket ->
                bucket.result.dataOrigins.forEach { discoveredPackages += it.packageName }
                val kcal = bucket.result[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories
                if (kcal != null && kcal > 0.0) {
                    activeCaloriesByDate[toKDate(bucket.startTime.toLocalDate())] = kcal
                }
            }
        }
        if (hasTotalCalPerm) {
            trackQuery {
                client.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(
                        metrics = setOf(TotalCaloriesBurnedRecord.ENERGY_TOTAL),
                        timeRangeFilter = periodFilter,
                        timeRangeSlicer = Period.ofDays(1),
                        dataOriginFilter = originFilter
                    )
                )
            }?.forEach { bucket ->
                bucket.result.dataOrigins.forEach { discoveredPackages += it.packageName }
                val kcal = bucket.result[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories
                if (kcal != null && kcal > 0.0) {
                    totalCaloriesByDate[toKDate(bucket.startTime.toLocalDate())] = kcal
                }
            }
        }

        // 3. Workouts + real per-session distance, calories, and avg HR
        if (HealthPermission.getReadPermission(ExerciseSessionRecord::class) in granted) {
            onStage("Reading workouts…")
            trackQuery {
                client.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(
                        metrics = setOf(ExerciseSessionRecord.EXERCISE_DURATION_TOTAL),
                        timeRangeFilter = periodFilter,
                        timeRangeSlicer = Period.ofDays(1),
                        dataOriginFilter = originFilter
                    )
                )
            }?.forEach { bucket ->
                bucket.result.dataOrigins.forEach { discoveredPackages += it.packageName }
                val dur = bucket.result[ExerciseSessionRecord.EXERCISE_DURATION_TOTAL]
                if (dur != null && !dur.isZero && !dur.isNegative) {
                    activeMinutesByDate[toKDate(bucket.startTime.toLocalDate())] = dur.toMinutes().toInt()
                }
            }

            readAllRecords(client, ExerciseSessionRecord::class, instantFilter, originFilter)?.let { (recs, trunc) ->
                succeededQueries++
                if (trunc) anyTruncated = true
                val workoutAggMetrics = buildSet {
                    if (hasDistPerm) add(DistanceRecord.DISTANCE_TOTAL)
                    if (hasActiveCalPerm) add(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)
                    if (hasTotalCalPerm) add(TotalCaloriesBurnedRecord.ENERGY_TOTAL)
                    if (HealthPermission.getReadPermission(HeartRateRecord::class) in granted) {
                        add(HeartRateRecord.BPM_AVG)
                    }
                }
                recs.sortedByDescending { it.startTime }.forEachIndexed { idx, rec ->
                    discoveredPackages += rec.metadata.dataOrigin.packageName
                    val durationMin = Duration.between(rec.startTime, rec.endTime).toMinutes().toInt().coerceAtLeast(1)
                    val label = exerciseTypeLabel(rec.exerciseType)
                    var sessionDist: Double? = null
                    var sessionKcal: Int? = null
                    var sessionAvgHr: Int? = null

                    if (idx < MAX_WORKOUT_DETAIL_AGGREGATES && workoutAggMetrics.isNotEmpty()) {
                        val agg = runCatching {
                            client.aggregate(
                                AggregateRequest(
                                    metrics = workoutAggMetrics,
                                    timeRangeFilter = TimeRangeFilter.between(rec.startTime, rec.endTime),
                                    dataOriginFilter = setOf(rec.metadata.dataOrigin)
                                )
                            )
                        }.getOrNull()
                        if (agg != null) {
                            val rawDist = agg[DistanceRecord.DISTANCE_TOTAL]?.inMeters
                            if (rawDist != null && rawDist > 0.0) {
                                sessionDist = if (rawDist >= 200_000.0) rawDist / 1_000.0 else rawDist
                            }
                            val rawActive = agg[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories
                            val rawTotal = agg[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories
                            val picked = rawActive?.takeIf { it > 0.0 } ?: rawTotal?.takeIf { it > 0.0 }
                            if (picked != null) {
                                sessionKcal = HealthMath.normalizeEnergyToKcal(
                                    rawKcal = picked,
                                    stepsForDay = if (durationMin >= 10) 1_000 else 0,
                                    isTotalCalories = rawActive == null
                                ).roundToInt().takeIf { it > 0 }
                            }
                            sessionAvgHr = agg[HeartRateRecord.BPM_AVG]?.toInt()?.takeIf { it in 25..240 }
                        }
                    }

                    workouts += WorkoutSession(
                        id = "hc-workout-${rec.metadata.id}",
                        title = rec.title?.takeIf { it.isNotBlank() } ?: label,
                        category = label,
                        startEpochMs = rec.startTime.toEpochMilli(),
                        durationMinutes = durationMin,
                        distanceMeters = sessionDist,
                        caloriesKcal = sessionKcal,
                        avgHeartRateBpm = sessionAvgHr,
                        timeZoneId = tz.id,
                        source = DataSource.HEALTH_CONNECT
                    )
                }
            } ?: run { failedQueries++ }
        }

        // 4. Heart Rate (daily aggregates + 1-minute downsampled curve)
        if (HealthPermission.getReadPermission(HeartRateRecord::class) in granted) {
            onStage("Reading heart rate…")
            trackQuery {
                client.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(
                        metrics = setOf(
                            HeartRateRecord.BPM_AVG,
                            HeartRateRecord.BPM_MIN,
                            HeartRateRecord.BPM_MAX
                        ),
                        timeRangeFilter = periodFilter,
                        timeRangeSlicer = Period.ofDays(1),
                        dataOriginFilter = originFilter
                    )
                )
            }?.forEach { bucket ->
                bucket.result.dataOrigins.forEach { discoveredPackages += it.packageName }
                val d = toKDate(bucket.startTime.toLocalDate())
                bucket.result[HeartRateRecord.BPM_AVG]?.let { hrAvgByDate[d] = it.toInt() }
                bucket.result[HeartRateRecord.BPM_MIN]?.let { hrMinByDate[d] = it.toInt() }
                bucket.result[HeartRateRecord.BPM_MAX]?.let { hrMaxByDate[d] = it.toInt() }
            }

            readAllRecords(client, HeartRateRecord::class, detailFilter, originFilter)?.let { (recs, trunc) ->
                succeededQueries++
                if (trunc) anyTruncated = true
                recs.forEach { rec ->
                    discoveredPackages += rec.metadata.dataOrigin.packageName
                    rec.samples.forEach { sample ->
                        val bpm = sample.beatsPerMinute.toInt()
                        if (bpm in 25..240) {
                            val epoch = sample.time.toEpochMilli()
                            val d = toKDate(sample.time)
                            hrBpmRawByDate.getOrPut(d) { mutableListOf() } += bpm
                            rawHrSamples += HeartRateSample(
                                id = "hc-hr-$epoch",
                                timestampEpochMs = epoch,
                                timeZoneId = tz.id,
                                bpm = bpm,
                                source = DataSource.HEALTH_CONNECT
                            )
                        }
                    }
                }
            } ?: run { failedQueries++ }
        }

        // 5. Resting HR, SpO2, HRV
        if (HealthPermission.getReadPermission(RestingHeartRateRecord::class) in granted) {
            readAllRecords(client, RestingHeartRateRecord::class, instantFilter, originFilter)?.let { (recs, trunc) ->
                succeededQueries++
                if (trunc) anyTruncated = true
                recs.forEach { rec ->
                    val bpm = rec.beatsPerMinute.toInt()
                    if (bpm in 25..150) {
                        discoveredPackages += rec.metadata.dataOrigin.packageName
                        restingHrRawByDate.getOrPut(toKDate(rec.time)) { mutableListOf() } += bpm
                    }
                }
            } ?: run { failedQueries++ }
        }
        if (HealthPermission.getReadPermission(OxygenSaturationRecord::class) in granted) {
            readAllRecords(client, OxygenSaturationRecord::class, instantFilter, originFilter)?.let { (recs, trunc) ->
                succeededQueries++
                if (trunc) anyTruncated = true
                recs.forEach { rec ->
                    discoveredPackages += rec.metadata.dataOrigin.packageName
                    val pct = HealthMath.normalizeSpo2Percent(rec.percentage.value)
                    if (pct != null) {
                        spo2RawByDate.getOrPut(toKDate(rec.time)) { mutableListOf() } += pct
                    }
                }
            } ?: run { failedQueries++ }
        }
        if (HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class) in granted) {
            readAllRecords(client, HeartRateVariabilityRmssdRecord::class, instantFilter, originFilter)?.let { (recs, trunc) ->
                succeededQueries++
                if (trunc) anyTruncated = true
                recs.forEach { rec ->
                    discoveredPackages += rec.metadata.dataOrigin.packageName
                    val ms = HealthMath.normalizeHrvMillis(rec.heartRateVariabilityMillis)
                    if (ms != null) {
                        hrvRawByDate.getOrPut(toKDate(rec.time)) { mutableListOf() } += ms
                    }
                }
            } ?: run { failedQueries++ }
        }

        // 6. Sleep sessions (merged non-overlapping stage intervals; glitch filtering)
        if (HealthPermission.getReadPermission(SleepSessionRecord::class) in granted) {
            onStage("Reading sleep…")
            readAllRecords(client, SleepSessionRecord::class, instantFilter, originFilter)?.let { (recs, trunc) ->
                succeededQueries++
                if (trunc) anyTruncated = true
                recs.forEach { rec ->
                    discoveredPackages += rec.metadata.dataOrigin.packageName
                    val endDate = toKDate(rec.endTime)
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
                    }.sortedBy { it.startEpochMs }

                    val rawSpanMin = Duration.between(rec.startTime, rec.endTime).toMinutes().toInt().coerceAtLeast(1)
                    val deep = HealthMath.mergedStageMinutes(mappedStages, SleepStageType.DEEP)?.coerceAtMost(rawSpanMin)
                    val light = HealthMath.mergedStageMinutes(mappedStages, SleepStageType.LIGHT)?.coerceAtMost(rawSpanMin)
                    val rem = HealthMath.mergedStageMinutes(mappedStages, SleepStageType.REM)?.coerceAtMost(rawSpanMin)
                    val awake = HealthMath.mergedStageMinutes(mappedStages, SleepStageType.AWAKE)?.coerceAtMost(rawSpanMin)
                    val asleepSum = (deep ?: 0) + (light ?: 0) + (rem ?: 0)
                    val totalAsleepMin = when {
                        asleepSum > 0 -> asleepSum.coerceAtMost(rawSpanMin)
                        awake != null && rawSpanMin > awake -> rawSpanMin - awake
                        else -> rawSpanMin
                    }

                    sleepCandidates.getOrPut(endDate) { mutableListOf() } += SleepSession(
                        id = "hc-sleep-$endDate",
                        date = endDate,
                        startEpochMs = rec.startTime.toEpochMilli(),
                        endEpochMs = rec.endTime.toEpochMilli(),
                        timeZoneId = tz.id,
                        totalDurationMinutes = totalAsleepMin,
                        deepMinutes = deep,
                        lightMinutes = light,
                        remMinutes = rem,
                        awakeMinutes = awake,
                        sleepScore = null,
                        stages = mappedStages,
                        source = DataSource.HEALTH_CONNECT
                    )
                }
            } ?: run { failedQueries++ }
        }

        // Fail-safe guard: never wipe saved data if every query failed
        if (succeededQueries == 0) {
            return@withLock HealthConnectSyncResult(
                recordsSynced = 0,
                message = "Couldn't read data from Health Connect. Your saved data was kept.",
                succeeded = false
            )
        }

        // Build per-source today's preview for transparent diagnostics & unit-anomaly flags
        onStage("Comparing source apps…")
        val sourceSummaries = buildSourceSummaries(
            client = client,
            packages = discoveredPackages.toList(),
            granted = granted,
            todayFilter = todayFilter,
            todayInstantFilter = todayInstantFilter
        )

        val resolvedCalorieMode = HealthMath.resolveCalorieMode(
            preferred = prefs.calorieMode,
            activeDays = activeCaloriesByDate.size,
            totalDays = totalCaloriesByDate.size,
            stepDays = stepsByDate.size
        )
        val chosenCaloriesByDate = if (resolvedCalorieMode == CalorieMode.ACTIVE) {
            activeCaloriesByDate
        } else {
            totalCaloriesByDate
        }

        onStage("Saving locally…")
        val syncTs = System.currentTimeMillis()
        val allActivityDates = (
            stepsByDate.keys + distanceByDate.keys +
                chosenCaloriesByDate.keys + activeMinutesByDate.keys
            )
        val activitiesToSave = allActivityDates.map { date ->
            val hourly = hourlyByDate[date]
                ?.entries
                ?.sortedBy { it.key }
                ?.map { HourlySteps(it.key, it.value) }
                ?: emptyList()
            val daySteps = (stepsByDate[date] ?: 0L).toInt()
            val normalizedDist = HealthMath.normalizeDistanceMeters(
                rawMeters = distanceByDate[date] ?: 0.0,
                stepsForDay = daySteps
            )
            val normalizedKcal = HealthMath.normalizeEnergyToKcal(
                rawKcal = chosenCaloriesByDate[date] ?: 0.0,
                stepsForDay = daySteps,
                isTotalCalories = resolvedCalorieMode == CalorieMode.TOTAL
            )
            ActivityRecord(
                id = "hc-activity-$date",
                timestampEpochMs = syncTs,
                timeZoneId = tz.id,
                date = date,
                steps = daySteps,
                distanceMeters = normalizedDist,
                caloriesKcal = normalizedKcal.roundToInt(),
                activeMinutes = activeMinutesByDate[date] ?: 0,
                hourlyBreakdown = hourly,
                source = DataSource.HEALTH_CONNECT
            )
        }

        val hrSamplesToSave = HealthMath.downsampleHeartRateByMinute(rawHrSamples)

        val allVitalDates = (
            hrAvgByDate.keys + hrMinByDate.keys + hrMaxByDate.keys + hrBpmRawByDate.keys +
                restingHrRawByDate.keys + spo2RawByDate.keys + hrvRawByDate.keys
            )
        val vitalsToSave = allVitalDates.map { date ->
            val rawBpms = hrBpmRawByDate[date]
            val avg = hrAvgByDate[date] ?: rawBpms?.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
            val min = hrMinByDate[date] ?: rawBpms?.minOrNull()
            val max = hrMaxByDate[date] ?: rawBpms?.maxOrNull()
            VitalsSummary(
                id = "hc-vitals-$date",
                timestampEpochMs = syncTs,
                timeZoneId = tz.id,
                date = date,
                avgHeartRateBpm = avg,
                restingHeartRateBpm = restingHrRawByDate[date]?.medianInt(),
                minHeartRateBpm = min,
                maxHeartRateBpm = max,
                hrvMs = hrvRawByDate[date]?.medianInt(),
                spo2Percent = spo2RawByDate[date]?.medianInt(),
                stressScore = null,
                source = DataSource.HEALTH_CONNECT
            )
        }

        val sleepToSave = sleepCandidates.values.mapNotNull { candidates ->
            val meaningful = candidates.filter { it.totalDurationMinutes >= 20 }.ifEmpty { candidates }
            HealthMath.selectBestSleepSession(meaningful)
        }

        val totalSaved = activitiesToSave.size + workouts.size + hrSamplesToSave.size +
            vitalsToSave.size + sleepToSave.size

        val pinnedLabel = prefs.preferredSourcePackage?.let { appLabel(it) }
        val msg = buildString {
            if (totalSaved > 0) {
                append("Synced $totalSaved records")
                if (pinnedLabel != null) {
                    append(" from $pinnedLabel")
                } else if (sourceSummaries.isNotEmpty()) {
                    append(" from ${sourceSummaries.take(2).joinToString(", ") { it.displayName }}")
                }
                if (failedQueries > 0) append(" ($failedQueries partial)")
                if (anyTruncated) append(" (capped)")
                append(".")
            } else {
                append("Connected. No recent records found in Health Connect.")
            }
        }

        val checkpoint = SyncCheckpoint(
            deviceAddress = "HEALTH_CONNECT",
            lastSyncEpochMs = syncTs,
            lastSyncTimeZoneId = tz.id,
            recordsSynced = totalSaved,
            statusMessage = msg
        )

        healthRepo.replaceHealthConnectSnapshot(
            activities = activitiesToSave,
            workouts = workouts,
            heartRateSamples = hrSamplesToSave,
            vitalsSummaries = vitalsToSave,
            sleepSessions = sleepToSave,
            checkpoint = checkpoint
        )

        HealthConnectSyncResult(
            recordsSynced = totalSaved,
            message = msg,
            syncedEpochMs = syncTs,
            succeeded = true,
            resolvedCalorieMode = resolvedCalorieMode,
            sources = sourceSummaries,
            truncated = anyTruncated
        )
    }

    private suspend fun buildSourceSummaries(
        client: HealthConnectClient,
        packages: List<String>,
        granted: Set<String>,
        todayFilter: TimeRangeFilter,
        todayInstantFilter: TimeRangeFilter
    ): List<HealthConnectSourceSummary> {
        val metrics = buildSet {
            if (HealthPermission.getReadPermission(StepsRecord::class) in granted) add(StepsRecord.COUNT_TOTAL)
            if (HealthPermission.getReadPermission(DistanceRecord::class) in granted) add(DistanceRecord.DISTANCE_TOTAL)
            if (HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class) in granted) {
                add(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)
            }
            if (HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class) in granted) {
                add(TotalCaloriesBurnedRecord.ENERGY_TOTAL)
            }
        }
        return packages.map { pkg ->
            val origin = setOf(DataOrigin(pkg))
            var todaySteps = 0
            var todayDist = 0.0
            var todayActive = 0.0
            var todayTotal = 0.0
            var todaySleepMin = 0

            if (metrics.isNotEmpty()) {
                val agg = runCatching {
                    client.aggregate(
                        AggregateRequest(
                            metrics = metrics,
                            timeRangeFilter = todayFilter,
                            dataOriginFilter = origin
                        )
                    )
                }.getOrNull()
                if (agg != null) {
                    todaySteps = (agg[StepsRecord.COUNT_TOTAL] ?: 0L).toInt()
                    todayDist = agg[DistanceRecord.DISTANCE_TOTAL]?.inMeters ?: 0.0
                    todayActive = agg[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories ?: 0.0
                    todayTotal = agg[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories ?: 0.0
                }
            }
            if (HealthPermission.getReadPermission(SleepSessionRecord::class) in granted) {
                val sleepRecs = runCatching {
                    client.readRecords(
                        ReadRecordsRequest(
                            recordType = SleepSessionRecord::class,
                            timeRangeFilter = todayInstantFilter,
                            dataOriginFilter = origin,
                            pageSize = 20
                        )
                    ).records
                }.getOrDefault(emptyList())
                todaySleepMin = sleepRecs.maxOfOrNull {
                    Duration.between(it.startTime, it.endTime).toMinutes().toInt()
                } ?: 0
            }

            val warning = HealthMath.detectEnergyUnitAnomaly(todayActive, todayTotal, todaySteps)
            HealthConnectSourceSummary(
                packageName = pkg,
                displayName = appLabel(pkg),
                todaySteps = todaySteps,
                todayDistanceMeters = HealthMath.normalizeDistanceMeters(todayDist, todaySteps),
                todayActiveCaloriesKcal = todayActive,
                todayTotalCaloriesKcal = todayTotal,
                todaySleepMinutes = todaySleepMin,
                hasUnitWarning = warning != null,
                warningNote = warning
            )
        }.sortedByDescending { it.todaySteps }
    }

    private suspend fun <T : Record> readAllRecords(
        client: HealthConnectClient,
        recordType: KClass<T>,
        filter: TimeRangeFilter,
        originFilter: Set<DataOrigin>
    ): Pair<List<T>, Boolean>? {
        val all = mutableListOf<T>()
        var pageToken: String? = null
        var truncated = false
        do {
            val response = runCatching {
                client.readRecords(
                    ReadRecordsRequest(
                        recordType = recordType,
                        timeRangeFilter = filter,
                        dataOriginFilter = originFilter,
                        ascendingOrder = false,
                        pageSize = 1000,
                        pageToken = pageToken
                    )
                )
            }.getOrNull() ?: return if (all.isEmpty()) null else (all to true)
            all += response.records
            pageToken = response.pageToken
            if (!pageToken.isNullOrEmpty() && all.size >= MAX_RECORDS_PER_TYPE) {
                truncated = true
                break
            }
        } while (!pageToken.isNullOrEmpty())
        return all to truncated
    }

    private fun appLabel(pkg: String): String {
        val resolved = runCatching {
            val info = context.packageManager.getApplicationInfo(pkg, 0)
            context.packageManager.getApplicationLabel(info).toString()
        }.getOrNull()?.takeIf { it.isNotBlank() }
        if (resolved != null) return resolved
        return when {
            pkg.contains("fitbit", true) -> "Fitbit"
            pkg.contains("samsung", true) -> "Samsung Health"
            pkg.contains("fitness", true) -> "Google Fit"
            pkg.contains("pebble", true) -> "Pebble"
            pkg.contains("garmin", true) -> "Garmin"
            pkg.contains("xiaomi", true) || pkg.contains("huami", true) || pkg.contains("zepp", true) -> "Zepp"
            else -> pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
    }

    private fun List<Int>.medianInt(): Int? {
        if (isEmpty()) return null
        val s = sorted()
        val mid = s.size / 2
        return if (s.size % 2 == 1) s[mid] else ((s[mid - 1] + s[mid]) / 2.0).roundToInt()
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

    companion object {
        private const val MAX_RECORDS_PER_TYPE = 25_000
        private const val MAX_WORKOUT_DETAIL_AGGREGATES = 20
    }
}
