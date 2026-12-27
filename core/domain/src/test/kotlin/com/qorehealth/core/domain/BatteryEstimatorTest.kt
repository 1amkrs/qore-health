package com.qorehealth.core.domain

import com.qorehealth.core.domain.usecase.BatteryEstimate
import com.qorehealth.core.domain.usecase.BatteryEstimator
import com.qorehealth.core.domain.usecase.BatterySample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryEstimatorTest {

    private val hour = 3_600_000L

    @Test
    fun returnsUnknownOrChargingOrEstimatingWithDiagnostics() {
        assertEquals(BatteryEstimate.Unknown, BatteryEstimator.estimate(emptyList(), null, false))
        assertEquals(BatteryEstimate.Charging, BatteryEstimator.estimate(emptyList(), 50, true))

        val single = BatteryEstimator.estimate(
            listOf(BatterySample(0L, 97, false)),
            currentPercent = 97,
            isCharging = false
        )
        assertTrue(single is BatteryEstimate.Estimating)
        assertEquals(1, (single as BatteryEstimate.Estimating).sampleCount)

        val tooShort = BatteryEstimator.estimate(
            listOf(BatterySample(0L, 100, false), BatterySample(hour, 99, false)),
            currentPercent = 99,
            isCharging = false
        )
        assertTrue(tooShort is BatteryEstimate.Estimating)
        assertEquals(2, (tooShort as BatteryEstimate.Estimating).sampleCount)
        assertEquals(1, tooShort.observedDropPercent)
        assertEquals(1.0, tooShort.trackedHours, 0.01)
    }

    @Test
    fun allowsEarlyOnePercentDropOverFourOrMoreHours() {
        val t0 = 1_798_320_000_000L
        val t1 = t0 + 5 * hour
        val est = BatteryEstimator.estimate(
            samples = listOf(BatterySample(t0, 100, false), BatterySample(t1, 99, false)),
            currentPercent = 99,
            isCharging = false,
            nowEpochMs = t1
        )
        assertTrue(est is BatteryEstimate.Remaining)
        val rem = est as BatteryEstimate.Remaining
        assertEquals("~21d left", rem.label)
        assertEquals(1, rem.observedDropPercent)
        assertEquals(5.0, rem.trackedHours, 0.01)
        assertEquals(2, rem.sampleCount)
    }

    @Test
    fun estimatesDaysFromObservedMultiHourDrain() {
        // Real observed PBL Qore_4A07 drop: 100% -> 97% over 17.4h (~0.172 %/hr => ~23d left)
        val t0 = 1_798_320_000_000L
        val t1 = t0 + (17.4 * hour).toLong()
        val est = BatteryEstimator.estimate(
            samples = listOf(BatterySample(t0, 100, false), BatterySample(t1, 97, false)),
            currentPercent = 97,
            isCharging = false,
            nowEpochMs = t1
        )
        assertTrue(est is BatteryEstimate.Remaining)
        assertEquals("~23d left", (est as BatteryEstimate.Remaining).label)
    }

    @Test
    fun resetsWindowAfterChargingAndFormatsHoursAndSubHour() {
        val t0 = 1_798_320_000_000L
        val samples = listOf(
            BatterySample(t0, 90, false),
            BatterySample(t0 + 4 * hour, 50, false),
            BatterySample(t0 + 5 * hour, 100, true),
            BatterySample(t0 + 6 * hour, 100, false),
            BatterySample(t0 + 10 * hour, 80, false) // 5%/hr => 16h left
        )
        val est = BatteryEstimator.estimate(samples, currentPercent = 80, isCharging = false, nowEpochMs = t0 + 10 * hour)
        assertEquals("~16h left", (est as BatteryEstimate.Remaining).label)
        assertEquals("<1h left", BatteryEstimator.formatRemaining(0.4))
        assertEquals("~1d 6h left", BatteryEstimator.formatRemaining(30.0))
        assertEquals("~1d left", BatteryEstimator.formatRemaining(24.0))
    }

    @Test
    fun clampsUnrealisticRatesToEstimating() {
        val t0 = 1_798_320_000_000L
        val noisy = listOf(BatterySample(t0, 100, false), BatterySample(t0 + 2 * hour, 20, false)) // 40%/hr
        assertTrue(BatteryEstimator.estimate(noisy, 20, false, nowEpochMs = t0 + 2 * hour) is BatteryEstimate.Estimating)
    }
}
