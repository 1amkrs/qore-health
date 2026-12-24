package com.qorehealth.core.data

import com.qorehealth.core.domain.model.ActivityRecord
import com.qorehealth.core.domain.model.DataSource
import com.qorehealth.core.domain.model.HeartRateSample
import com.qorehealth.core.domain.model.HourlySteps
import com.qorehealth.core.domain.model.SleepSession
import com.qorehealth.core.domain.model.SleepStageSegment
import com.qorehealth.core.domain.model.SleepStageType
import com.qorehealth.core.domain.model.VitalsSummary
import com.qorehealth.core.domain.model.WorkoutSession
import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/**
 * Explicit DEMO FIXTURE generator used ONLY when the user toggles
 * "Demo Preview Mode" ON. Every emitted record is strictly tagged with
 * [DataSource.DEMO_FIXTURE] so it can never be mistaken for live device data.
 */
object DemoFixtureProvider {

    data class FixtureSet(
        val activities: List<ActivityRecord>,
        val workouts: List<WorkoutSession>,
        val heartRates: List<HeartRateSample>,
        val vitals: List<VitalsSummary>,
        val sleepSessions: List<SleepSession>
    )

    fun generate(
        nowEpochMs: Long = Clock.System.now().toEpochMilliseconds(),
        tz: TimeZone = TimeZone.currentSystemDefault()
    ): FixtureSet {
        val today = kotlinx.datetime.Instant.fromEpochMilliseconds(nowEpochMs).toLocalDateTime(tz).date
        val tzId = tz.id

        val weeklySteps = listOf(7_842, 9_310, 6_420, 8_955, 10_420, 7_180, 8_290)
        val weeklyExtra = listOf(6_100, 7_450, 9_820, 5_340, 8_640, 11_050, 6_890)
        val allSteps = weeklySteps + weeklyExtra

        val activities = allSteps.mapIndexed { daysAgo, steps ->
            val date = today.minus(DatePeriod(days = daysAgo))
            val ts = LocalDateTime(date.year, date.monthNumber, date.dayOfMonth, 20, 0)
                .toInstant(tz)
                .toEpochMilliseconds()
            val hourly = buildHourlyDistribution(steps, seed = daysAgo)
            ActivityRecord(
                id = "demo-activity-$date",
                timestampEpochMs = ts,
                timeZoneId = tzId,
                date = date,
                steps = steps,
                distanceMeters = (steps * 0.74),
                caloriesKcal = (steps * 0.0405).toInt(),
                activeMinutes = (steps / 108).coerceAtLeast(18),
                hourlyBreakdown = hourly,
                source = DataSource.DEMO_FIXTURE
            )
        }

        val workouts = listOf(
            WorkoutSession(
                id = "demo-workout-1",
                title = "Walk",
                category = "Outdoor Walk",
                startEpochMs = LocalDateTime(today.year, today.monthNumber, today.dayOfMonth, 7, 15)
                    .toInstant(tz).toEpochMilliseconds(),
                durationMinutes = 45,
                distanceMeters = 3_200.0,
                caloriesKcal = 186,
                avgHeartRateBpm = 104,
                timeZoneId = tzId,
                source = DataSource.DEMO_FIXTURE
            ),
            WorkoutSession(
                id = "demo-workout-2",
                title = "Evening Mobility",
                category = "Recovery",
                startEpochMs = today.minus(DatePeriod(days = 1)).let { d ->
                    LocalDateTime(d.year, d.monthNumber, d.dayOfMonth, 19, 0)
                        .toInstant(tz).toEpochMilliseconds()
                },
                durationMinutes = 25,
                distanceMeters = null,
                caloriesKcal = 82,
                avgHeartRateBpm = 88,
                timeZoneId = tzId,
                source = DataSource.DEMO_FIXTURE
            ),
            WorkoutSession(
                id = "demo-workout-3",
                title = "Jog",
                category = "Run",
                startEpochMs = today.minus(DatePeriod(days = 2)).let { d ->
                    LocalDateTime(d.year, d.monthNumber, d.dayOfMonth, 6, 40)
                        .toInstant(tz).toEpochMilliseconds()
                },
                durationMinutes = 32,
                distanceMeters = 4_850.0,
                caloriesKcal = 342,
                avgHeartRateBpm = 148,
                timeZoneId = tzId,
                source = DataSource.DEMO_FIXTURE
            )
        )

        val vitals = (0..6).map { daysAgo ->
            val date = today.minus(DatePeriod(days = daysAgo))
            val ts = LocalDateTime(date.year, date.monthNumber, date.dayOfMonth, 21, 0)
                .toInstant(tz).toEpochMilliseconds()
            val resting = listOf(54, 55, 53, 56, 54, 57, 55)[daysAgo]
            val avg = listOf(72, 74, 70, 76, 73, 75, 71)[daysAgo]
            VitalsSummary(
                id = "demo-vitals-$date",
                timestampEpochMs = ts,
                timeZoneId = tzId,
                date = date,
                avgHeartRateBpm = avg,
                restingHeartRateBpm = resting,
                minHeartRateBpm = resting - 4,
                maxHeartRateBpm = listOf(118, 134, 148, 121, 129, 138, 116)[daysAgo],
                hrvMs = listOf(68, 64, 71, 61, 66, 59, 69)[daysAgo],
                spo2Percent = listOf(96, 97, 96, 96, 98, 96, 97)[daysAgo],
                stressScore = listOf(18, 24, 16, 29, 21, 27, 19)[daysAgo],
                source = DataSource.DEMO_FIXTURE
            )
        }

        val hrCurve = listOf(
            58, 55, 54, 56, 59, 64, 78, 96, 88, 76, 74, 79,
            84, 77, 72, 75, 81, 118, 94, 76, 68, 64, 60, 56
        )
        val heartRates = hrCurve.mapIndexed { hour, bpm ->
            val ts = LocalDateTime(today.year, today.monthNumber, today.dayOfMonth, hour, 0)
                .toInstant(tz).toEpochMilliseconds()
            HeartRateSample(
                id = "demo-hr-$today-$hour",
                timestampEpochMs = ts,
                timeZoneId = tzId,
                bpm = bpm,
                source = DataSource.DEMO_FIXTURE
            )
        }

        val sleepDurations = listOf(444, 412, 468, 395, 452, 430, 421)
        val sleepScores = listOf(87, 79, 91, 74, 86, 82, 80)
        val sleepSessions = sleepDurations.mapIndexed { daysAgo, totalMin ->
            val date = today.minus(DatePeriod(days = daysAgo))
            val prev = date.minus(DatePeriod(days = 1))
            val startMs = LocalDateTime(prev.year, prev.monthNumber, prev.dayOfMonth, 22, 48)
                .toInstant(tz).toEpochMilliseconds()
            val endMs = startMs + totalMin * 60_000L
            val deep = (totalMin * 0.23).toInt()
            val rem = (totalMin * 0.20).toInt()
            val awake = (totalMin * 0.03).toInt()
            val light = totalMin - deep - rem - awake

            SleepSession(
                id = "demo-sleep-$date",
                date = date,
                startEpochMs = startMs,
                endEpochMs = endMs,
                timeZoneId = tzId,
                totalDurationMinutes = totalMin,
                deepMinutes = deep,
                lightMinutes = light,
                remMinutes = rem,
                awakeMinutes = awake,
                sleepScore = sleepScores[daysAgo],
                stages = buildStageTimeline(startMs, totalMin),
                source = DataSource.DEMO_FIXTURE
            )
        }

        return FixtureSet(
            activities = activities,
            workouts = workouts,
            heartRates = heartRates,
            vitals = vitals,
            sleepSessions = sleepSessions
        )
    }

    private fun buildHourlyDistribution(total: Int, seed: Int): List<HourlySteps> {
        val weights = listOf(
            0, 0, 0, 0, 0, 2, 5, 11, 8, 6, 9, 5,
            8, 6, 7, 10, 6, 13, 9, 5, 3, 1, 0, 0
        )
        val shifted = weights.mapIndexed { idx, w ->
            if (w == 0) 0 else (w + ((idx + seed) % 3))
        }
        val sum = shifted.sum().coerceAtLeast(1)
        return shifted.mapIndexed { hour, w ->
            HourlySteps(hour = hour, steps = (total * w) / sum)
        }
    }

    private fun buildStageTimeline(startMs: Long, totalMinutes: Int): List<SleepStageSegment> {
        val pattern = listOf(
            SleepStageType.LIGHT to 0.12,
            SleepStageType.DEEP to 0.10,
            SleepStageType.LIGHT to 0.13,
            SleepStageType.REM to 0.08,
            SleepStageType.AWAKE to 0.015,
            SleepStageType.LIGHT to 0.12,
            SleepStageType.DEEP to 0.09,
            SleepStageType.LIGHT to 0.10,
            SleepStageType.REM to 0.07,
            SleepStageType.AWAKE to 0.015,
            SleepStageType.LIGHT to 0.07,
            SleepStageType.DEEP to 0.04,
            SleepStageType.REM to 0.05
        )
        val result = mutableListOf<SleepStageSegment>()
        var cursor = startMs
        pattern.forEachIndexed { idx, (stage, fraction) ->
            val segmentEnd = if (idx == pattern.lastIndex) {
                startMs + totalMinutes * 60_000L
            } else {
                cursor + (totalMinutes * fraction).toLong().coerceAtLeast(4L) * 60_000L
            }
            result += SleepStageSegment(stage = stage, startEpochMs = cursor, endEpochMs = segmentEnd)
            cursor = segmentEnd
        }
        return result
    }
}
