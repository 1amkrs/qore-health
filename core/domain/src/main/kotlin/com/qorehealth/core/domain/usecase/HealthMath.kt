package com.qorehealth.core.domain.usecase

import com.qorehealth.core.domain.model.ActivityRecord
import com.qorehealth.core.domain.model.HourlySteps
import com.qorehealth.core.domain.model.SleepSession
import com.qorehealth.core.domain.model.SleepStageType
import com.qorehealth.core.domain.model.VitalsSummary
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlin.math.roundToInt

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
}
