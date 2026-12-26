package com.qorehealth.core.domain

import com.qorehealth.core.domain.model.ActivityRecord
import com.qorehealth.core.domain.model.DataSource
import com.qorehealth.core.domain.model.HeartRateSample
import com.qorehealth.core.domain.model.HourlySteps
import com.qorehealth.core.domain.model.SleepSession
import com.qorehealth.core.domain.model.SleepStageSegment
import com.qorehealth.core.domain.model.SleepStageType
import com.qorehealth.core.domain.model.UserGoals
import com.qorehealth.core.domain.model.VitalsSummary
import com.qorehealth.core.domain.usecase.GenerateHealthInsightsUseCase
import com.qorehealth.core.domain.usecase.HealthMath
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthMathTest {

    @Test
    fun hourlyAlignmentPlacesSparseHoursInExactTimeSlots() {
        val sparse = listOf(
            HourlySteps(hour = 8, steps = 400),
            HourlySteps(hour = 9, steps = 200),
            HourlySteps(hour = 14, steps = 1000)
        )
        val buckets = HealthMath.twoHourStepBuckets(sparse)
        assertEquals(12, buckets.size)
        // Slot 0 = 12AM-2AM must be 0
        assertEquals(0 to 0, buckets[0])
        // Slot 4 = 8AM-10AM must be 600
        assertEquals(8 to 600, buckets[4])
        // Slot 7 = 2PM-4PM must be 1000
        assertEquals(14 to 1000, buckets[7])
    }

    @Test
    fun calendarWindowFillsMissingDaysWithNullInsteadOfShiftingDates() {
        val today = LocalDate(2026, 12, 25)
        val threeDaysAgo = LocalDate(2026, 12, 22)
        val records = listOf(
            ActivityRecord("a1", 0L, "UTC", today, 5000, 3500.0, 200, 30, source = DataSource.HEALTH_CONNECT),
            ActivityRecord("a2", 0L, "UTC", threeDaysAgo, 8000, 5600.0, 300, 45, source = DataSource.HEALTH_CONNECT)
        )
        val window = HealthMath.activityCalendarWindow(records, endDate = today, days = 7)
        assertEquals(7, window.size)
        assertEquals(LocalDate(2026, 12, 19), window.first().first)
        assertEquals(today, window.last().first)
        assertEquals(5000, window.last().second?.steps)
        assertEquals(null, window[window.lastIndex - 1].second)
        assertEquals(8000, window[3].second?.steps)
    }

    @Test
    fun sleepStagePercentagesNeverExceed100Percent() {
        val session = SleepSession(
            id = "s1",
            date = LocalDate(2026, 12, 25),
            startEpochMs = 0L,
            endEpochMs = 1L,
            timeZoneId = "UTC",
            totalDurationMinutes = 400, // asleep only
            deepMinutes = 100,
            lightMinutes = 200,
            remMinutes = 100,
            awakeMinutes = 50,
            source = DataSource.HEALTH_CONNECT
        )
        val total = HealthMath.sleepStageTotalMinutes(session)
        assertEquals(450, total)
        val pctSum = HealthMath.sleepStagePercent(100, session) +
            HealthMath.sleepStagePercent(200, session) +
            HealthMath.sleepStagePercent(100, session) +
            HealthMath.sleepStagePercent(50, session)
        assertTrue("Expected total <= 101, got $pctSum", pctSum in 99..101)
    }

    @Test
    fun vitalsRangeStatsComputeMinAvgMaxAcrossDays() {
        val list = listOf(
            VitalsSummary("v1", 0L, "UTC", LocalDate(2026, 12, 24), avgHeartRateBpm = 70, minHeartRateBpm = 50, maxHeartRateBpm = 120, source = DataSource.HEALTH_CONNECT),
            VitalsSummary("v2", 0L, "UTC", LocalDate(2026, 12, 25), avgHeartRateBpm = 80, minHeartRateBpm = 55, maxHeartRateBpm = 140, source = DataSource.HEALTH_CONNECT)
        )
        val (min, avg, max) = HealthMath.vitalsRangeStats(list)
        assertEquals(50, min)
        assertEquals(75, avg)
        assertEquals(140, max)
    }

    @Test
    fun insightDoesNotPretendAnOlderDayIsYesterday() {
        val today = LocalDate(2026, 12, 25)
        val threeDaysAgo = LocalDate(2026, 12, 22)
        val todayRec = ActivityRecord("t", 0L, "UTC", today, 8000, 5000.0, 250, 30, source = DataSource.HEALTH_CONNECT)
        val oldRec = ActivityRecord("o", 0L, "UTC", threeDaysAgo, 2000, 1200.0, 80, 10, source = DataSource.HEALTH_CONNECT)
        val insights = GenerateHealthInsightsUseCase(
            todayActivity = todayRec,
            recentActivities = listOf(todayRec, oldRec),
            latestVitals = null,
            latestSleep = null,
            goals = UserGoals(dailySteps = 10_000),
            isDemoMode = false
        )
        assertFalse(insights.any { it.id == "steps-up" })
    }

    @Test
    fun sleepSelectorPrefersFullUnstagedNightOverShortStagedFragment() {
        val partialStaged = SleepSession(
            id = "p", date = LocalDate(2026, 12, 25), startEpochMs = 0L, endEpochMs = 1L,
            timeZoneId = "UTC", totalDurationMinutes = 120, deepMinutes = 40, lightMinutes = 60, remMinutes = 20,
            source = DataSource.HEALTH_CONNECT
        )
        val fullUnstaged = SleepSession(
            id = "f", date = LocalDate(2026, 12, 25), startEpochMs = 0L, endEpochMs = 1L,
            timeZoneId = "UTC", totalDurationMinutes = 450,
            source = DataSource.HEALTH_CONNECT
        )
        assertEquals("f", HealthMath.selectBestSleepSession(listOf(partialStaged, fullUnstaged))?.id)

        val fullStaged = fullUnstaged.copy(id = "fs", totalDurationMinutes = 420, deepMinutes = 100, lightMinutes = 220, remMinutes = 100)
        assertEquals("fs", HealthMath.selectBestSleepSession(listOf(fullStaged, fullUnstaged))?.id)
    }

    @Test
    fun mergedStageMinutesDeduplicatesOverlappingIntervals() {
        val segments = listOf(
            SleepStageSegment(SleepStageType.DEEP, startEpochMs = 0L, endEpochMs = 60 * 60_000L),
            SleepStageSegment(SleepStageType.DEEP, startEpochMs = 30 * 60_000L, endEpochMs = 90 * 60_000L),
            SleepStageSegment(SleepStageType.DEEP, startEpochMs = 120 * 60_000L, endEpochMs = 150 * 60_000L)
        )
        // [0,60] U [30,90] = 90 min, plus [120,150] = 30 min -> 120 min total (not 150)
        assertEquals(120, HealthMath.mergedStageMinutes(segments, SleepStageType.DEEP))
    }

    @Test
    fun downsampleHeartRateBucketsIntoOneMinuteAverages() {
        val samples = listOf(
            HeartRateSample("1", 60_000L, "UTC", 70, DataSource.HEALTH_CONNECT),
            HeartRateSample("2", 65_000L, "UTC", 80, DataSource.HEALTH_CONNECT),
            HeartRateSample("3", 120_000L, "UTC", 90, DataSource.HEALTH_CONNECT)
        )
        val out = HealthMath.downsampleHeartRateByMinute(samples)
        assertEquals(2, out.size)
        assertEquals(75, out[0].bpm)
        assertEquals(90, out[1].bpm)
    }

    @Test
    fun mergeActivitiesAndStreaksHandleManualAdditionsAndGraceDay() {
        val today = LocalDate(2026, 12, 25)
        val d1 = LocalDate(2026, 12, 24)
        val d2 = LocalDate(2026, 12, 23)
        val list = listOf(
            ActivityRecord("hc-today", 0L, "UTC", today, 3000, 2000.0, 120, 20, source = DataSource.HEALTH_CONNECT),
            ActivityRecord("manual-today", 0L, "UTC", today, 2000, 1400.0, 80, 15, source = DataSource.MANUAL),
            ActivityRecord("hc-d1", 0L, "UTC", d1, 10500, 7200.0, 400, 55, source = DataSource.HEALTH_CONNECT),
            ActivityRecord("hc-d2", 0L, "UTC", d2, 11200, 7800.0, 450, 60, source = DataSource.HEALTH_CONNECT)
        )
        val merged = HealthMath.mergeActivitiesByDate(list)
        assertEquals(3, merged.size)
        assertEquals(5000, merged.first().steps)
        assertEquals(3400.0, merged.first().distanceMeters, 0.01)
        // Today (5,000) hasn't hit 10k yet, so streak gracefully counts d1 + d2 = 2
        assertEquals(2, HealthMath.currentStepStreak(list, dailyGoal = 10_000, today = today))
        assertEquals(11200, HealthMath.personalBestSteps(list))
    }

    @Test
    fun activeElapsedMsHandlesNegativePostRebootOrigin() {
        // After reboot, elapsedRealtime (e.g., 10_000ms) is smaller than wall delta (600_000ms),
        // so restored startedAtElapsedMs = -590_000L must still compute 10 min active elapsed.
        val running = HealthMath.activeElapsedMs(
            startedAtElapsedMs = -590_000L,
            pausedTotalMs = 60_000L,
            pausedAtElapsedMs = null,
            nowElapsedMs = 10_000L,
            isStarted = true
        )
        assertEquals(540_000L, running)

        val unstarted = HealthMath.activeElapsedMs(
            startedAtElapsedMs = 0L,
            pausedTotalMs = 0L,
            pausedAtElapsedMs = null,
            nowElapsedMs = 50_000L,
            isStarted = false
        )
        assertEquals(0L, unstarted)
    }

    @Test
    fun estimateRestingHeartRateUsesSleepWindowOrLowestQuietSamples() {
        val sleep = SleepSession(
            id = "s1", date = LocalDate(2026, 12, 26),
            startEpochMs = 1000L, endEpochMs = 5000L, timeZoneId = "UTC",
            totalDurationMinutes = 420, source = DataSource.DEVICE_BLE
        )
        val samples = listOf(
            HeartRateSample("1", 1500L, "UTC", 56, DataSource.DEVICE_BLE),
            HeartRateSample("2", 2500L, "UTC", 58, DataSource.DEVICE_BLE),
            HeartRateSample("3", 3500L, "UTC", 60, DataSource.DEVICE_BLE),
            HeartRateSample("4", 9000L, "UTC", 110, DataSource.DEVICE_BLE)
        )
        assertEquals(58, HealthMath.estimateRestingHeartRate(samples, sleepSession = sleep))

        // Without sleep window, >= 6 samples uses lowest 20% (min 2 samples)
        val dayOnly = listOf(58, 60, 72, 78, 84, 92, 105, 118, 122, 130).mapIndexed { i, bpm ->
            HeartRateSample("d$i", (i + 1) * 60_000L, "UTC", bpm, DataSource.DEVICE_BLE)
        }
        assertEquals(59, HealthMath.estimateRestingHeartRate(dayOnly, sleepSession = null))

        // Too few samples without sleep window returns null
        assertEquals(null, HealthMath.estimateRestingHeartRate(dayOnly.take(4), sleepSession = null))
    }
}
