package com.qorehealth.core.domain.usecase

import kotlin.math.roundToLong

data class BatterySample(
    val timestampEpochMs: Long,
    val percent: Int,
    val isCharging: Boolean
)

sealed interface BatteryEstimate {
    data object Unknown : BatteryEstimate
    data object Charging : BatteryEstimate
    data class Estimating(
        val sampleCount: Int = 0,
        val trackedHours: Double = 0.0,
        val observedDropPercent: Int = 0
    ) : BatteryEstimate
    data class Remaining(
        val hoursLeft: Double,
        val drainPercentPerHour: Double,
        val label: String,
        val sampleCount: Int = 0,
        val trackedHours: Double = 0.0,
        val observedDropPercent: Int = 0
    ) : BatteryEstimate
}

/**
 * Estimates remaining wearable battery life strictly from real observed
 * discharging samples. Never fabricates a default drain rate or battery life.
 */
object BatteryEstimator {
    private const val HOUR_MS = 3_600_000.0
    private const val MIN_SPAN_STANDARD_MS = 2L * 3_600_000L
    private const val MIN_DROP_STANDARD_PERCENT = 2
    private const val MIN_SPAN_EARLY_MS = 4L * 3_600_000L
    private const val MIN_DROP_EARLY_PERCENT = 1
    private const val MIN_RATE_PCT_PER_HR = 0.05 // ~83 days from 100%
    private const val MAX_RATE_PCT_PER_HR = 25.0 // ~4 hours from 100%
    private const val CHARGE_RESET_RISE_PERCENT = 2
    private const val MAX_AGE_MS = 30L * 24L * 3_600_000L

    fun estimate(
        samples: List<BatterySample>,
        currentPercent: Int?,
        isCharging: Boolean,
        nowEpochMs: Long = samples.maxOfOrNull { it.timestampEpochMs } ?: 0L
    ): BatteryEstimate {
        if (currentPercent == null || currentPercent !in 0..100) return BatteryEstimate.Unknown
        if (isCharging) return BatteryEstimate.Charging
        if (currentPercent == 0) {
            return BatteryEstimate.Remaining(hoursLeft = 0.0, drainPercentPerHour = 0.0, label = "<1h left")
        }

        val sorted = samples
            .filter { it.percent in 0..100 && nowEpochMs - it.timestampEpochMs <= MAX_AGE_MS }
            .sortedBy { it.timestampEpochMs }
        if (sorted.isEmpty()) return BatteryEstimate.Estimating()
        if (sorted.size < 2) return BatteryEstimate.Estimating(sampleCount = sorted.size)

        // Walk backward to isolate the latest uninterrupted discharging segment.
        val segment = mutableListOf<BatterySample>()
        for (i in sorted.lastIndex downTo 0) {
            val s = sorted[i]
            if (s.isCharging) break
            if (segment.isNotEmpty()) {
                val newer = segment.last()
                if (newer.percent - s.percent >= CHARGE_RESET_RISE_PERCENT) break
            }
            segment.add(s)
        }
        segment.reverse()
        if (segment.size < 2) {
            return BatteryEstimate.Estimating(sampleCount = segment.size.coerceAtLeast(1))
        }

        val start = segment.first()
        val end = segment.last()
        val spanMs = (end.timestampEpochMs - start.timestampEpochMs).coerceAtLeast(0L)
        val trackedHours = spanMs / HOUR_MS
        val drop = (start.percent - end.percent).coerceAtLeast(0)

        val meetsStandard = spanMs >= MIN_SPAN_STANDARD_MS && drop >= MIN_DROP_STANDARD_PERCENT
        val meetsEarly = spanMs >= MIN_SPAN_EARLY_MS && drop >= MIN_DROP_EARLY_PERCENT
        if (!meetsStandard && !meetsEarly) {
            return BatteryEstimate.Estimating(
                sampleCount = segment.size,
                trackedHours = trackedHours,
                observedDropPercent = drop
            )
        }

        val ratePctPerHr = drop / trackedHours
        if (ratePctPerHr < MIN_RATE_PCT_PER_HR || ratePctPerHr > MAX_RATE_PCT_PER_HR) {
            return BatteryEstimate.Estimating(
                sampleCount = segment.size,
                trackedHours = trackedHours,
                observedDropPercent = drop
            )
        }

        val hoursLeft = currentPercent / ratePctPerHr
        return BatteryEstimate.Remaining(
            hoursLeft = hoursLeft,
            drainPercentPerHour = ratePctPerHr,
            label = formatRemaining(hoursLeft),
            sampleCount = segment.size,
            trackedHours = trackedHours,
            observedDropPercent = drop
        )
    }

    fun formatRemaining(hoursLeft: Double): String {
        if (hoursLeft < 1.0) return "<1h left"
        val totalHours = hoursLeft.roundToLong().coerceAtLeast(1L)
        return when {
            totalHours >= 48L -> "~${(totalHours / 24.0).roundToLong()}d left"
            totalHours >= 24L -> {
                val remHours = totalHours - 24L
                if (remHours == 0L) "~1d left" else "~1d ${remHours}h left"
            }
            else -> "~${totalHours}h left"
        }
    }
}
