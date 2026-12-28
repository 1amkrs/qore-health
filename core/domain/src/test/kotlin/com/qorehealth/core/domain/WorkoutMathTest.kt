package com.qorehealth.core.domain

import com.qorehealth.core.domain.model.HeartRateZone
import com.qorehealth.core.domain.model.RoutePoint
import com.qorehealth.core.domain.model.WorkoutGoal
import com.qorehealth.core.domain.usecase.HealthMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutMathTest {

    @Test
    fun activeElapsedExcludesPausedIntervals() {
        val started = 10_000L
        val running = HealthMath.activeElapsedMs(started, pausedTotalMs = 5_000L, pausedAtElapsedMs = null, nowElapsedMs = 45_000L)
        val paused = HealthMath.activeElapsedMs(started, pausedTotalMs = 5_000L, pausedAtElapsedMs = 40_000L, nowElapsedMs = 99_000L)

        assertEquals(30_000L, running)
        assertEquals(25_000L, paused)
    }

    @Test
    fun haversineAndPaceFormattingAreAccurate() {
        val dist = HealthMath.haversineMeters(12.9716, 77.5946, 12.9806, 77.5946)
        assertTrue("Expected ~1000m, got $dist", dist in 990.0..1010.0)

        val pace = HealthMath.computePaceSecPerKm(distanceMeters = 5_000.0, durationMs = 25 * 60_000L)
        assertEquals(300, pace)
        assertEquals("5:00", HealthMath.formatPace(pace))
        assertEquals("05:09", HealthMath.formatTimer(309_000L))
        assertEquals("1:05:09", HealthMath.formatTimer(3_909_000L))
        assertNull(HealthMath.computePaceSecPerKm(20.0, 20_000L))
    }

    @Test
    fun routeFilterRejectsNoiseDriftAndTeleports() {
        val p0 = RoutePoint(12.9716, 77.5946, epochMs = 1_000L, accuracyMeters = 8f)
        val inaccurate = RoutePoint(12.9718, 77.5946, epochMs = 4_000L, accuracyMeters = 45f)
        val microDrift = RoutePoint(12.97161, 77.5946, epochMs = 4_000L, accuracyMeters = 6f)
        val teleport = RoutePoint(12.9900, 77.5946, epochMs = 5_000L, accuracyMeters = 6f)
        val valid = RoutePoint(12.9717, 77.5946, epochMs = 5_000L, accuracyMeters = 6f)

        assertTrue(HealthMath.isPlausibleRouteStep(null, p0))
        assertFalse(HealthMath.isPlausibleRouteStep(p0, inaccurate))
        assertFalse(HealthMath.isPlausibleRouteStep(p0, microDrift))
        assertFalse(HealthMath.isPlausibleRouteStep(p0, teleport, maxSpeedMps = 12.0))
        assertTrue(HealthMath.isPlausibleRouteStep(p0, valid, maxSpeedMps = 12.0))
    }

    @Test
    fun goalProgressClampsProperly() {
        assertNull(HealthMath.workoutGoalProgress(WorkoutGoal.None, 10_000L, 500.0))
        assertEquals(0.5f, HealthMath.workoutGoalProgress(WorkoutGoal.Time(10), 5 * 60_000L, 0.0)!!, 0.001f)
        assertEquals(1.0f, HealthMath.workoutGoalProgress(WorkoutGoal.Distance(1_000.0), 0L, 1_500.0)!!, 0.001f)
    }

    @Test
    fun heartRateZoneBoundariesMatchMaxHrPercentages() {
        val maxHr = HealthMath.estimateMaxHeartRate(30)
        assertEquals(190, maxHr)
        assertEquals(HeartRateZone.WARM_UP, HealthMath.heartRateZoneFor(105, maxHr))
        assertEquals(HeartRateZone.EASY, HealthMath.heartRateZoneFor(120, maxHr))
        assertEquals(HeartRateZone.AEROBIC, HealthMath.heartRateZoneFor(142, maxHr))
        assertEquals(HeartRateZone.THRESHOLD, HealthMath.heartRateZoneFor(160, maxHr))
        assertEquals(HeartRateZone.PEAK, HealthMath.heartRateZoneFor(175, maxHr))
    }
}
