package com.qorehealth.android.data

import android.content.Context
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
import androidx.health.connect.client.request.AggregateGroupByDurationRequest
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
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
import com.qorehealth.core.domain.usecase.HealthMath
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
    val sources: List<String> = emptyList(),
    val truncated: Boolean = false
)

/**
 * Privacy-first Android Health Connect sync bridge.
 *
 * - Uses official deduplicating aggregation APIs aligned to local midnight.
 * - Tracks query failures explicitly and never wipes local data if Health Connect fails.
 * - Never mixes Active Calories and Total (BMR) Calories in the same series.
 * - Paginates newest-first via pageToken so recent readings are never truncated.
 */
class HealthConnectBridge(private val context: Context) {

    val readPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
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

    suspend fun hasAnyReadPermission(): Boolean =
        getGrantedPermissions().any { it in readPermissions }

    suspend fun getMissingPermissions(): Set<String> {
        val granted = getGrantedPermissions()
        return readPermissions - granted
    }

    suspend fun syncLastDays(
        days: Int = 30,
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
            .getOrElse {
                return HealthConnectSyncResult(
                    recordsSynced = 0,
                    message = "Couldn't check Health Connect permissions.",
                    succeeded = false
                )
            }
        if (granted.none { it in readPermissions }) {
            return HealthConnectSyncResult(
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

        val periodFilter = TimeRangeFilter.between(startLdt, dayEndExclusiveLdt)
        val instantFilter = TimeRangeFilter.between(
            startLdt.atZone(zoneId).toInstant(),
            nowLdt.atZone(zoneId).toInstant()
        )
        // Detailed hourly/sample window covers the last 14 days for fast sync + accurate drill-down
        val detailStartLdt = todayJava.minusDays(13).atStartOfDay()
        val detailFilter = TimeRangeFilter.between(
            detailStartLdt.atZone(zoneId).toInstant(),
            nowLdt.atZone(zoneId).toInstant()
        )

        fun toKDate(d: java.time.LocalDate): LocalDate = LocalDate(d.year, d.monthValue, d.dayOfMonth)
        fun toKDate(inst: java.time.Instant): LocalDate =
            Instant.fromEpochMilliseconds(inst.toEpochMilli()).toLocalDateTime(tz).date

        var succeededQueries = 0
        var failedQueries = 0
        var anyTruncated = false
        val originPackages = linkedSetOf<String>()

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
        val hrSamplesByEpoch = LinkedHashMap<Long, HeartRateSample>()
        val hrAvgByDate = mutableMapOf<LocalDate, Int>()
        val hrMinByDate = mutableMapOf<LocalDate, Int>()
        val hrMaxByDate = mutableMapOf<LocalDate, Int>()
        val hrBpmRawByDate = mutableMapOf<LocalDate, MutableList<Int>>()
        val restingHrRawByDate = mutableMapOf<LocalDate, MutableList<Int>>()
        val spo2RawByDate = mutableMapOf<LocalDate, MutableList<Int>>()
        val hrvRawByDate = mutableMapOf<LocalDate, MutableList<Int>>()
        val sleepCandidates = mutableMapOf<LocalDate, MutableList<SleepSession>>()

        // 1. Daily + hourly steps (deduplicated)
        if (HealthPermission.getReadPermission(StepsRecord::class) in granted) {
            trackQuery {
                client.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(
                        metrics = setOf(StepsRecord.COUNT_TOTAL),
                        timeRangeFilter = periodFilter,
                        timeRangeSlicer = Period.ofDays(1)
                    )
                )
            }?.forEach { bucket ->
                bucket.result.dataOrigins.forEach { originPackages += it.packageName }
                val count = bucket.result[StepsRecord.COUNT_TOTAL]
                if (count != null && count > 0L) {
                    stepsByDate[toKDate(bucket.startTime.toLocalDate())] = count
                }
            }

            trackQuery {
                client.aggregateGroupByDuration(
                    AggregateGroupByDurationRequest(
                        metrics = setOf(StepsRecord.COUNT_TOTAL),
                        timeRangeFilter = detailFilter,
                        timeRangeSlicer = Duration.ofHours(1)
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

        // 2. Daily distance (deduplicated)
        if (HealthPermission.getReadPermission(DistanceRecord::class) in granted) {
            trackQuery {
                client.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(
                        metrics = setOf(DistanceRecord.DISTANCE_TOTAL),
                        timeRangeFilter = periodFilter,
                        timeRangeSlicer = Period.ofDays(1)
                    )
                )
            }?.forEach { bucket ->
                bucket.result.dataOrigins.forEach { originPackages += it.packageName }
                val meters = bucket.result[DistanceRecord.DISTANCE_TOTAL]?.inMeters
                if (meters != null && meters > 0.0) {
                    distanceByDate[toKDate(bucket.startTime.toLocalDate())] = meters
                }
            }
        }

        // 3. Daily calories: kept strictly consistent across the whole series (never mixes active & BMR)
        if (HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class) in granted) {
            trackQuery {
                client.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(
                        metrics = setOf(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL),
                        timeRangeFilter = periodFilter,
                        timeRangeSlicer = Period.ofDays(1)
                    )
                )
            }?.forEach { bucket ->
                bucket.result.dataOrigins.forEach { originPackages += it.packageName }
                val kcal = bucket.result[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories
                if (kcal != null && kcal > 0.0) {
                    activeCaloriesByDate[toKDate(bucket.startTime.toLocalDate())] = kcal
                }
            }
        }
        if (HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class) in granted) {
            trackQuery {
                client.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(
                        metrics = setOf(TotalCaloriesBurnedRecord.ENERGY_TOTAL),
                        timeRangeFilter = periodFilter,
                        timeRangeSlicer = Period.ofDays(1)
                    )
                )
            }?.forEach { bucket ->
                bucket.result.dataOrigins.forEach { originPackages += it.packageName }
                val kcal = bucket.result[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories
                if (kcal != null && kcal > 0.0) {
                    totalCaloriesByDate[toKDate(bucket.startTime.toLocalDate())] = kcal
                }
            }
        }

        // 4. Exercise duration + workouts
        if (HealthPermission.getReadPermission(ExerciseSessionRecord::class) in granted) {
            trackQuery {
                client.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(
                        metrics = setOf(ExerciseSessionRecord.EXERCISE_DURATION_TOTAL),
                        timeRangeFilter = periodFilter,
                        timeRangeSlicer = Period.ofDays(1)
                    )
                )
            }?.forEach { bucket ->
                bucket.result.dataOrigins.forEach { originPackages += it.packageName }
                val dur = bucket.result[ExerciseSessionRecord.EXERCISE_DURATION_TOTAL]
                if (dur != null && !dur.isZero && !dur.isNegative) {
                    activeMinutesByDate[toKDate(bucket.startTime.toLocalDate())] = dur.toMinutes().toInt()
                }
            }

            readAllRecords(client, ExerciseSessionRecord::class, instantFilter)?.let { (recs, trunc) ->
                succeededQueries++
                if (trunc) anyTruncated = true
                recs.forEach { rec ->
                    originPackages += rec.metadata.dataOrigin.packageName
                    val durationMin = Duration.between(rec.startTime, rec.endTime).toMinutes().toInt().coerceAtLeast(1)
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
            } ?: run { failedQueries++ }
        }

        // 5. Daily Heart Rate aggregates + paginated samples (newest-first, last 14 days)
        if (HealthPermission.getReadPermission(HeartRateRecord::class) in granted) {
            trackQuery {
                client.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(
                        metrics = setOf(
                            HeartRateRecord.BPM_AVG,
                            HeartRateRecord.BPM_MIN,
                            HeartRateRecord.BPM_MAX
                        ),
                        timeRangeFilter = periodFilter,
                        timeRangeSlicer = Period.ofDays(1)
                    )
                )
            }?.forEach { bucket ->
                bucket.result.dataOrigins.forEach { originPackages += it.packageName }
                val d = toKDate(bucket.startTime.toLocalDate())
                bucket.result[HeartRateRecord.BPM_AVG]?.let { hrAvgByDate[d] = it.toInt() }
                bucket.result[HeartRateRecord.BPM_MIN]?.let { hrMinByDate[d] = it.toInt() }
                bucket.result[HeartRateRecord.BPM_MAX]?.let { hrMaxByDate[d] = it.toInt() }
            }

            readAllRecords(client, HeartRateRecord::class, detailFilter)?.let { (recs, trunc) ->
                succeededQueries++
                if (trunc) anyTruncated = true
                recs.forEach { rec ->
                    originPackages += rec.metadata.dataOrigin.packageName
                    rec.samples.forEach { sample ->
                        val bpm = sample.beatsPerMinute.toInt()
                        if (bpm in 25..240) {
                            val epoch = sample.time.toEpochMilli()
                            val d = toKDate(sample.time)
                            hrBpmRawByDate.getOrPut(d) { mutableListOf() } += bpm
                            hrSamplesByEpoch.putIfAbsent(
                                epoch,
                                HeartRateSample(
                                    id = "hc-hr-$epoch",
                                    timestampEpochMs = epoch,
                                    timeZoneId = tz.id,
                                    bpm = bpm,
                                    source = DataSource.HEALTH_CONNECT
                                )
                            )
                        }
                    }
                }
            } ?: run { failedQueries++ }
        }

        // 6. Resting Heart Rate (median per day)
        if (HealthPermission.getReadPermission(RestingHeartRateRecord::class) in granted) {
            readAllRecords(client, RestingHeartRateRecord::class, instantFilter)?.let { (recs, trunc) ->
                succeededQueries++
                if (trunc) anyTruncated = true
                recs.forEach { rec ->
                    val bpm = rec.beatsPerMinute.toInt()
                    if (bpm in 25..150) {
                        originPackages += rec.metadata.dataOrigin.packageName
                        restingHrRawByDate.getOrPut(toKDate(rec.time)) { mutableListOf() } += bpm
                    }
                }
            } ?: run { failedQueries++ }
        }

        // 7. Oxygen Saturation (median per day)
        if (HealthPermission.getReadPermission(OxygenSaturationRecord::class) in granted) {
            readAllRecords(client, OxygenSaturationRecord::class, instantFilter)?.let { (recs, trunc) ->
                succeededQueries++
                if (trunc) anyTruncated = true
                recs.forEach { rec ->
                    val pct = HealthMath.normalizeSpo2Percent(rec.percentage.value)
                    if (pct != null) {
                        spo2RawByDate.getOrPut(toKDate(rec.time)) { mutableListOf() } += pct
                    }
                }
            } ?: run { failedQueries++ }
        }

        // 8. HRV RMSSD (median per day)
        if (HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class) in granted) {
            readAllRecords(client, HeartRateVariabilityRmssdRecord::class, instantFilter)?.let { (recs, trunc) ->
                succeededQueries++
                if (trunc) anyTruncated = true
                recs.forEach { rec ->
                    val ms = HealthMath.normalizeHrvMillis(rec.heartRateVariabilityMillis)
                    if (ms != null) {
                        hrvRawByDate.getOrPut(toKDate(rec.time)) { mutableListOf() } += ms
                    }
                }
            } ?: run { failedQueries++ }
        }

        // 9. Sleep sessions (actual asleep time excluding AWAKE stages; best session per wake date)
        if (HealthPermission.getReadPermission(SleepSessionRecord::class) in granted) {
            readAllRecords(client, SleepSessionRecord::class, instantFilter)?.let { (recs, trunc) ->
                succeededQueries++
                if (trunc) anyTruncated = true
                recs.forEach { rec ->
                    originPackages += rec.metadata.dataOrigin.packageName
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

                    val hasRealStages = mappedStages.isNotEmpty()
                    fun sumStageMinutes(t: SleepStageType): Int? {
                        if (!hasRealStages) return null
                        val total = mappedStages.filter { it.stage == t }
                            .sumOf { ((it.endEpochMs - it.startEpochMs) / 60_000L).coerceAtLeast(0L) }
                            .toInt()
                        return total.takeIf { it > 0 }
                    }

                    val rawSpanMin = Duration.between(rec.startTime, rec.endTime).toMinutes().toInt().coerceAtLeast(1)
                    val deep = sumStageMinutes(SleepStageType.DEEP)?.coerceAtMost(rawSpanMin)
                    val light = sumStageMinutes(SleepStageType.LIGHT)?.coerceAtMost(rawSpanMin)
                    val rem = sumStageMinutes(SleepStageType.REM)?.coerceAtMost(rawSpanMin)
                    val awake = sumStageMinutes(SleepStageType.AWAKE)?.coerceAtMost(rawSpanMin)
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

        // Fail-safe guard: NEVER wipe local data if Health Connect queries failed
        if (succeededQueries == 0) {
            return HealthConnectSyncResult(
                recordsSynced = 0,
                message = "Couldn't read data from Health Connect. Your saved data was kept.",
                succeeded = false
            )
        }

        // Use ONE consistent calorie source across the whole series; only prefer Active Calories
        // when it covers at least half of recorded days so non-workout days aren't zeroed out.
        val useActiveCalories = HealthMath.shouldUseActiveCalories(
            activeDays = activeCaloriesByDate.size,
            totalDays = totalCaloriesByDate.size,
            stepDays = stepsByDate.size
        )
        val chosenCaloriesByDate = if (useActiveCalories) activeCaloriesByDate else totalCaloriesByDate

        healthRepo.deleteHealthConnectData()

        var totalSaved = 0
        val syncTs = System.currentTimeMillis()

        val allActivityDates = (
            stepsByDate.keys + distanceByDate.keys +
                chosenCaloriesByDate.keys + activeMinutesByDate.keys
            )
        for (date in allActivityDates) {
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
            val rawKcal = chosenCaloriesByDate[date] ?: 0.0
            val normalizedKcal = HealthMath.normalizeEnergyToKcal(
                rawKcal = rawKcal,
                stepsForDay = daySteps,
                isTotalCalories = !useActiveCalories
            )
            healthRepo.upsertActivity(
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
            )
            totalSaved++
        }

        for (w in workouts) {
            healthRepo.upsertWorkout(w)
            totalSaved++
        }

        val uniqueHrSamples = hrSamplesByEpoch.values.sortedBy { it.timestampEpochMs }
        if (uniqueHrSamples.isNotEmpty()) {
            healthRepo.upsertHeartRateSamples(uniqueHrSamples)
            totalSaved += uniqueHrSamples.size
        }

        val allVitalDates = (
            hrAvgByDate.keys + hrMinByDate.keys + hrMaxByDate.keys + hrBpmRawByDate.keys +
                restingHrRawByDate.keys + spo2RawByDate.keys + hrvRawByDate.keys
            )
        for (date in allVitalDates) {
            val rawBpms = hrBpmRawByDate[date]
            val avg = hrAvgByDate[date] ?: rawBpms?.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
            val min = hrMinByDate[date] ?: rawBpms?.minOrNull()
            val max = hrMaxByDate[date] ?: rawBpms?.maxOrNull()
            healthRepo.upsertVitals(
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
            )
            totalSaved++
        }

        for ((_, candidates) in sleepCandidates) {
            val best = HealthMath.selectBestSleepSession(candidates)
            if (best != null) {
                healthRepo.upsertSleep(best)
                totalSaved++
            }
        }

        val sourceLabels = originPackages.map { shortSourceName(it) }.distinct()
        val msg = buildString {
            if (totalSaved > 0) {
                append("Synced $totalSaved records")
                if (sourceLabels.isNotEmpty()) {
                    append(" from ${sourceLabels.take(3).joinToString(", ")}")
                }
                if (failedQueries > 0) append(" ($failedQueries partial)")
                if (anyTruncated) append(" (capped)")
                append(".")
            } else {
                append("Connected. No recent records found in Health Connect.")
            }
        }

        healthRepo.saveSyncCheckpoint(
            SyncCheckpoint(
                deviceAddress = "HEALTH_CONNECT",
                lastSyncEpochMs = syncTs,
                lastSyncTimeZoneId = tz.id,
                recordsSynced = totalSaved,
                statusMessage = msg
            )
        )

        return HealthConnectSyncResult(
            recordsSynced = totalSaved,
            message = msg,
            syncedEpochMs = syncTs,
            succeeded = true,
            sources = sourceLabels,
            truncated = anyTruncated
        )
    }

    private suspend fun <T : Record> readAllRecords(
        client: HealthConnectClient,
        recordType: KClass<T>,
        filter: TimeRangeFilter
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
                        ascendingOrder = false,
                        pageSize = 1000,
                        pageToken = pageToken
                    )
                )
            }.getOrNull() ?: return if (all.isEmpty()) null else (all to true)
            all += response.records
            pageToken = response.pageToken
            if (!pageToken.isNullOrEmpty() && all.size >= 20_000) {
                truncated = true
                break
            }
        } while (!pageToken.isNullOrEmpty())
        return all to truncated
    }

    private fun shortSourceName(pkg: String): String = when {
        pkg.contains("fitbit", true) -> "Fitbit"
        pkg.contains("samsung", true) -> "Samsung Health"
        pkg.contains("fitness", true) -> "Google Fit"
        pkg.contains("pebble", true) -> "Pebble"
        pkg.contains("garmin", true) -> "Garmin"
        pkg.contains("xiaomi", true) || pkg.contains("huami", true) || pkg.contains("zepp", true) -> "Zepp"
        else -> pkg.substringAfterLast('.')
            .replaceFirstChar { it.uppercase() }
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
}
