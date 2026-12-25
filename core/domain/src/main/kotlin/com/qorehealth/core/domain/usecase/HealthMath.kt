package com.qorehealth.core.domain.usecase

import com.qorehealth.core.domain.model.ActivityRecord
import com.qorehealth.core.domain.model.CalorieMode
import com.qorehealth.core.domain.model.HeartRateSample
import com.qorehealth.core.domain.model.HourlySteps
import com.qorehealth.core.domain.model.RoutePoint
import com.qorehealth.core.domain.model.SleepSession
import com.qorehealth.core.domain.model.SleepStageSegment
import com.qorehealth.core.domain.model.SleepStageType
import com.qorehealth.core.domain.model.VitalsSummary
import com.qorehealth.core.domain.model.WorkoutGoal
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure, deterministic calendar & chart math helpers shared across UI screens
 * so totals, averages, and bars always align to real calendar days and hours.
 */
object HealthMath {

    /** Expands sparse hourly step entries into a fixed 24-hour array (index = hour 0..23). */
    fun alignHourlyStepsTo24(hourly: List<HourlySteps>): List<Int> {
        val bins = IntArray(24)
        for (entry in hourly) {
            if (entry.hour in 0..23 && entry.steps > 0) {
                bins[entry.hour] += entry.steps
            }
        }
        return bins.toList()
    }

    /** Returns 12 fixed 2-hour buckets `(startHour, totalSteps)` for 0, 2, ..., 22. */
    fun twoHourStepBuckets(hourly: List<HourlySteps>): List<Pair<Int, Int>> {
        val full = alignHourlyStepsTo24(hourly)
        return (0 until 24 step 2).map { startHour ->
            startHour to (full[startHour] + full[startHour + 1])
        }
    }

    /** Returns exact calendar window ending at [endDate], oldest to newest. */
    fun activityCalendarWindow(
        activities: List<ActivityRecord>,
        endDate: LocalDate,
        days: Int
    ): List<Pair<LocalDate, ActivityRecord?>> {
        val byDate = activities.associateBy { it.date }
        return ((days - 1) downTo 0).map { offset ->
            val d = endDate.minus(DatePeriod(days = offset))
            d to byDate[d]
        }
    }

    fun sleepCalendarWindow(
        sessions: List<SleepSession>,
        endDate: LocalDate,
        days: Int
    ): List<Pair<LocalDate, SleepSession?>> {
        val byDate = sessions.associateBy { it.date }
        return ((days - 1) downTo 0).map { offset ->
            val d = endDate.minus(DatePeriod(days = offset))
            d to byDate[d]
        }
    }

    fun vitalsCalendarWindow(
        summaries: List<VitalsSummary>,
        endDate: LocalDate,
        days: Int
    ): List<Pair<LocalDate, VitalsSummary?>> {
        val byDate = summaries.associateBy { it.date }
        return ((days - 1) downTo 0).map { offset ->
            val d = endDate.minus(DatePeriod(days = offset))
            d to byDate[d]
        }
    }

    /** Computes (min, avg, max) heart rate across a list of daily vitals summaries. */
    fun vitalsRangeStats(summaries: List<VitalsSummary>): Triple<Int?, Int?, Int?> {
        val mins = summaries.mapNotNull { it.minHeartRateBpm }
        val avgs = summaries.mapNotNull { it.avgHeartRateBpm }
        val maxs = summaries.mapNotNull { it.maxHeartRateBpm }
        return Triple(
            mins.minOrNull(),
            avgs.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
            maxs.maxOrNull()
        )
    }

    /**
     * Denominator for sleep stage breakdown bars: total recorded time in bed
     * (`deep + light + rem + awake`) when stage durations are present, so stage
     * percentages never exceed 100%.
     */
    fun sleepStageTotalMinutes(session: SleepSession): Int {
        val sum = (session.deepMinutes ?: 0) +
            (session.lightMinutes ?: 0) +
            (session.remMinutes ?: 0) +
            (session.awakeMinutes ?: 0)
        return if (sum > 0) sum else session.totalDurationMinutes.coerceAtLeast(1)
    }

    fun sleepStageFraction(minutes: Int, session: SleepSession): Float {
        val denom = sleepStageTotalMinutes(session).coerceAtLeast(1)
        return (minutes.toFloat() / denom.toFloat()).coerceIn(0f, 1f)
    }

    fun sleepStagePercent(minutes: Int, session: SleepSession): Int =
        (sleepStageFraction(minutes, session) * 100f).roundToInt()

    fun hasAnySleepStage(session: SleepSession): Boolean =
        session.deepMinutes != null ||
            session.lightMinutes != null ||
            session.remMinutes != null ||
            session.awakeMinutes != null

    fun averageSleepMinutes(sessions: List<SleepSession>): Int? {
        if (sessions.isEmpty()) return null
        return sessions.map { it.totalDurationMinutes }.average().roundToInt()
    }

    /**
     * Chooses the best primary sleep session for a night when multiple apps wrote overlapping records.
     * Only prefers a staged session if its duration is at least 75% of the longest session
     * (so a 2-hour partial staged fragment never beats a full 7.5-hour unstaged night).
     */
    fun selectBestSleepSession(candidates: List<SleepSession>): SleepSession? {
        if (candidates.isEmpty()) return null
        val longest = candidates.maxByOrNull { it.totalDurationMinutes } ?: return null
        val threshold = (longest.totalDurationMinutes * 0.75).toInt()
        val bestStaged = candidates
            .filter { hasAnySleepStage(it) && it.totalDurationMinutes >= threshold }
            .maxByOrNull { it.totalDurationMinutes }
        return bestStaged ?: longest
    }

    /**
     * Only switch the entire series to Active Calories when it covers at least half of
     * recorded days; otherwise keep Total Calories so non-workout days aren't zeroed out.
     */
    fun shouldUseActiveCalories(activeDays: Int, totalDays: Int, stepDays: Int): Boolean {
        if (activeDays <= 0) return false
        if (totalDays <= 0) return true
        val reference = maxOf(totalDays, stepDays)
        return activeDays * 2 >= reference
    }

    /**
     * Guards against third-party Health Connect writers confusing dietary kcal
     * with small calories (1,000x off in either direction).
     *
     * - Values >= 20,000 kcal/day were almost certainly written as small calories
     *   via Energy.kilocalories(...), so divide by 1,000.
     * - Total calories in 0.5..10.0 kcal/day (or active calories in 0.01..5.0 kcal/day
     *   when steps >= 500) were written as dietary kcal via Energy.calories(...),
     *   so multiply by 1,000.
     */
    fun normalizeEnergyToKcal(
        rawKcal: Double,
        stepsForDay: Int,
        isTotalCalories: Boolean
    ): Double {
        if (!rawKcal.isFinite() || rawKcal <= 0.0) return 0.0
        if (rawKcal >= 20_000.0) return rawKcal / 1_000.0
        if (isTotalCalories && rawKcal in 0.5..10.0) return rawKcal * 1_000.0
        if (!isTotalCalories && stepsForDay >= 500 && rawKcal in 0.01..5.0) return rawKcal * 1_000.0
        return rawKcal
    }

    /**
     * Guards against third-party Health Connect writers confusing meters and kilometers (1,000x off).
     */
    fun normalizeDistanceMeters(rawMeters: Double, stepsForDay: Int): Double {
        if (!rawMeters.isFinite() || rawMeters <= 0.0) return 0.0
        if (rawMeters >= 200_000.0) return rawMeters / 1_000.0
        if (stepsForDay >= 1_000 && rawMeters in 0.1..50.0) return rawMeters * 1_000.0
        return rawMeters
    }

    /**
     * Guards against SpO2 written as a 0.0..1.0 fraction instead of 0..100%.
     */
    fun normalizeSpo2Percent(rawValue: Double): Int? {
        if (!rawValue.isFinite() || rawValue <= 0.0) return null
        val pct = if (rawValue in 0.70..1.0) rawValue * 100.0 else rawValue
        val rounded = pct.roundToInt()
        return rounded.takeIf { it in 70..100 }
    }

    /**
     * Guards against HRV RMSSD written in seconds (0.01..0.35) instead of milliseconds.
     */
    fun normalizeHrvMillis(rawValue: Double): Int? {
        if (!rawValue.isFinite() || rawValue <= 0.0) return null
        val ms = if (rawValue in 0.005..0.35) rawValue * 1_000.0 else rawValue
        val rounded = ms.roundToInt()
        return rounded.takeIf { it in 1..300 }
    }

    /**
     * Resolves whether daily calories should display Active or Total energy based on
     * user preference and actual recorded coverage.
     */
    fun resolveCalorieMode(
        preferred: CalorieMode,
        activeDays: Int,
        totalDays: Int,
        stepDays: Int
    ): CalorieMode = when (preferred) {
        CalorieMode.ACTIVE -> if (activeDays > 0 || totalDays == 0) CalorieMode.ACTIVE else CalorieMode.TOTAL
        CalorieMode.TOTAL -> if (totalDays > 0 || activeDays == 0) CalorieMode.TOTAL else CalorieMode.ACTIVE
        CalorieMode.AUTO -> if (shouldUseActiveCalories(activeDays, totalDays, stepDays)) {
            CalorieMode.ACTIVE
        } else {
            CalorieMode.TOTAL
        }
    }

    /**
     * Merges overlapping or adjacent time intervals `[startMs, endMs)` and returns
     * total non-overlapping duration in whole minutes.
     */
    fun mergedDurationMinutes(intervals: List<Pair<Long, Long>>): Int {
        val valid = intervals.filter { it.second > it.first }.sortedBy { it.first }
        if (valid.isEmpty()) return 0
        var totalMs = 0L
        var curStart = valid[0].first
        var curEnd = valid[0].second
        for (i in 1 until valid.size) {
            val (s, e) = valid[i]
            if (s <= curEnd) {
                if (e > curEnd) curEnd = e
            } else {
                totalMs += curEnd - curStart
                curStart = s
                curEnd = e
            }
        }
        totalMs += curEnd - curStart
        return (totalMs / 60_000L).toInt()
    }

    /**
     * Computes merged non-overlapping minutes for a specific [SleepStageType].
     */
    fun mergedStageMinutes(segments: List<SleepStageSegment>, stage: SleepStageType): Int? {
        val matching = segments.filter { it.stage == stage }.map { it.startEpochMs to it.endEpochMs }
        val mins = mergedDurationMinutes(matching)
        return mins.takeIf { it > 0 }
    }

    /**
     * Downsamples dense heart rate samples (e.g. 1 Hz streams) into crisp 1-minute averages
     * ordered chronologically, preventing chart truncation while keeping accurate daily stats
     * separately from Health Connect's aggregate min/avg/max.
     */
    fun downsampleHeartRateByMinute(samples: List<HeartRateSample>): List<HeartRateSample> {
        if (samples.isEmpty()) return emptyList()
        return samples
            .groupBy { it.timestampEpochMs / 60_000L }
            .entries
            .sortedBy { it.key }
            .map { (minuteBucket, group) ->
                val rep = group.first()
                val avgBpm = group.map { it.bpm }.average().roundToInt()
                val bucketEpoch = minuteBucket * 60_000L
                rep.copy(
                    id = "hc-hr-$bucketEpoch",
                    timestampEpochMs = bucketEpoch,
                    bpm = avgBpm
                )
            }
    }

    /**
     * Detects suspiciously off-scale raw energy values from a Health Connect source app
     * so the UI can warn the user clearly.
     */
    fun detectEnergyUnitAnomaly(rawActiveKcal: Double, rawTotalKcal: Double, steps: Int): String? = when {
        rawActiveKcal >= 20_000.0 || rawTotalKcal >= 20_000.0 ->
            "Reports energy in small cal (1,000x high). Auto-corrected to kcal."
        rawTotalKcal in 0.5..10.0 ->
            "Reports total kcal as small decimal (1,000x low). Auto-corrected."
        steps >= 500 && rawActiveKcal in 0.01..5.0 ->
            "Reports active kcal as small decimal (1,000x low). Auto-corrected."
        else -> null
    }

    /**
     * Merges multiple ActivityRecord entries for the same date (e.g. Health Connect + MANUAL quick log)
     * so manual entries add onto synced stats cleanly without losing either source.
     */
    fun mergeActivitiesByDate(records: List<ActivityRecord>): List<ActivityRecord> {
        if (records.isEmpty()) return emptyList()
        return records
            .groupBy { it.date }
            .entries
            .sortedByDescending { it.key }
            .map { (_, dayRecords) ->
                if (dayRecords.size == 1) return@map dayRecords.first()
                val primary = dayRecords.firstOrNull { it.source != com.qorehealth.core.domain.model.DataSource.MANUAL }
                    ?: dayRecords.first()
                val extras = dayRecords.filter { it.id != primary.id }
                val mergedHourly = (primary.hourlyBreakdown + extras.flatMap { it.hourlyBreakdown })
                    .groupBy { it.hour }
                    .entries
                    .sortedBy { it.key }
                    .map { (h, list) -> HourlySteps(h, list.sumOf { it.steps }) }
                primary.copy(
                    steps = primary.steps + extras.sumOf { it.steps },
                    distanceMeters = primary.distanceMeters + extras.sumOf { it.distanceMeters },
                    caloriesKcal = primary.caloriesKcal + extras.sumOf { it.caloriesKcal },
                    activeMinutes = primary.activeMinutes + extras.sumOf { it.activeMinutes },
                    hourlyBreakdown = mergedHourly
                )
            }
    }

    /**
     * Current consecutive step-goal streak ending at [today] (or [today - 1] if today is still in progress).
     */
    fun currentStepStreak(activities: List<ActivityRecord>, dailyGoal: Int, today: LocalDate): Int {
        if (dailyGoal <= 0) return 0
        val metDates = mergeActivitiesByDate(activities)
            .filter { it.steps >= dailyGoal }
            .map { it.date }
            .toSet()
        if (metDates.isEmpty()) return 0
        var cursor = if (today in metDates) today else today.minus(DatePeriod(days = 1))
        if (cursor !in metDates) return 0
        var streak = 0
        while (cursor in metDates) {
            streak++
            cursor = cursor.minus(DatePeriod(days = 1))
        }
        return streak
    }

    /**
     * Current consecutive sleep-goal streak ending at [today] (or [today - 1]).
     */
    fun currentSleepStreak(sessions: List<SleepSession>, goalMinutes: Int, today: LocalDate): Int {
        if (goalMinutes <= 0) return 0
        val metDates = sessions
            .filter { it.totalDurationMinutes >= goalMinutes }
            .map { it.date }
            .toSet()
        if (metDates.isEmpty()) return 0
        var cursor = if (today in metDates) today else today.minus(DatePeriod(days = 1))
        if (cursor !in metDates) return 0
        var streak = 0
        while (cursor in metDates) {
            streak++
            cursor = cursor.minus(DatePeriod(days = 1))
        }
        return streak
    }

    fun personalBestSteps(activities: List<ActivityRecord>): Int =
        mergeActivitiesByDate(activities).maxOfOrNull { it.steps } ?: 0

    // --- Live Workout math helpers ---

    private const val EARTH_RADIUS_METERS = 6_371_000.0

    /** Great-circle distance in meters between two WGS84 coordinates. */
    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val sinLat = sin(dLat / 2.0)
        val sinLon = sin(dLon / 2.0)
        val a = (sinLat * sinLat) + cos(rLat1) * cos(rLat2) * (sinLon * sinLon)
        val c = 2.0 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return EARTH_RADIUS_METERS * c
    }

    /**
     * Filters out noisy GPS readings, stationary drift (< 3m), and implausible teleport jumps.
     */
    fun isPlausibleRouteStep(
        prev: RoutePoint?,
        next: RoutePoint,
        maxAccuracyMeters: Float = 25f,
        maxSpeedMps: Double = 15.0,
        minMoveMeters: Double = 3.0
    ): Boolean {
        if (!next.latitude.isFinite() || !next.longitude.isFinite()) return false
        if (next.latitude !in -90.0..90.0 || next.longitude !in -180.0..180.0) return false
        if (!next.accuracyMeters.isFinite() || next.accuracyMeters <= 0f || next.accuracyMeters > maxAccuracyMeters) {
            return false
        }
        if (prev == null) return true
        val dtSec = (next.epochMs - prev.epochMs) / 1000.0
        if (dtSec <= 0.0) return false
        val dist = haversineMeters(prev.latitude, prev.longitude, next.latitude, next.longitude)
        if (dist < minMoveMeters) return false
        val speed = dist / dtSec
        return speed <= maxSpeedMps
    }

    /**
     * Active elapsed workout time excluding accumulated pause duration.
     * Negative [startedAtElapsedMs] values are valid when restored after a device reboot
     * (elapsedRealtime resets below wall-clock delta); pass [isStarted] explicitly when possible.
     */
    fun activeElapsedMs(
        startedAtElapsedMs: Long,
        pausedTotalMs: Long,
        pausedAtElapsedMs: Long?,
        nowElapsedMs: Long,
        isStarted: Boolean = startedAtElapsedMs != 0L
    ): Long {
        if (!isStarted) return 0L
        val effectiveEnd = pausedAtElapsedMs ?: nowElapsedMs
        return (effectiveEnd - startedAtElapsedMs - pausedTotalMs).coerceAtLeast(0L)
    }

    /** Pace in whole seconds per kilometer, or null when too little distance/time exists. */
    fun computePaceSecPerKm(distanceMeters: Double, durationMs: Long): Int? {
        if (!distanceMeters.isFinite() || distanceMeters < 50.0 || durationMs < 5_000L) return null
        val secondsPerKm = (durationMs / 1000.0) / (distanceMeters / 1000.0)
        val rounded = secondsPerKm.roundToInt()
        return rounded.takeIf { it in 60..3_600 }
    }

    /** Rolling current pace computed across the trailing [windowMs] of route points. */
    fun computeRecentPaceSecPerKm(points: List<RoutePoint>, windowMs: Long = 20_000L): Int? {
        if (points.size < 2) return null
        val end = points.last()
        val cutoff = end.epochMs - windowMs
        val recent = points.filter { it.epochMs >= cutoff }
        if (recent.size < 2) return null
        var dist = 0.0
        for (i in 1 until recent.size) {
            dist += haversineMeters(
                recent[i - 1].latitude,
                recent[i - 1].longitude,
                recent[i].latitude,
                recent[i].longitude
            )
        }
        val dt = recent.last().epochMs - recent.first().epochMs
        return computePaceSecPerKm(dist, dt)
    }

    fun formatPace(secPerKm: Int?): String {
        if (secPerKm == null || secPerKm <= 0) return "--:--"
        val m = secPerKm / 60
        val s = secPerKm % 60
        return "$m:${s.toString().padStart(2, '0')}"
    }

    fun formatTimer(elapsedMs: Long): String {
        val totalSec = (elapsedMs.coerceAtLeast(0L)) / 1000L
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return if (h > 0L) {
            "$h:${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
        } else {
            "${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
        }
    }

    fun workoutGoalProgress(goal: WorkoutGoal, elapsedMs: Long, distanceMeters: Double): Float? = when (goal) {
        WorkoutGoal.None -> null
        is WorkoutGoal.Time -> {
            val targetMs = (goal.minutes * 60_000L).coerceAtLeast(1L)
            (elapsedMs.toFloat() / targetMs.toFloat()).coerceIn(0f, 1f)
        }
        is WorkoutGoal.Distance -> {
            val targetM = goal.meters.coerceAtLeast(1.0)
            (distanceMeters / targetM).toFloat().coerceIn(0f, 1f)
        }
    }
}
