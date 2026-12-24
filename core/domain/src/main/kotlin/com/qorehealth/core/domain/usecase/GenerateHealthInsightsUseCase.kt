package com.qorehealth.core.domain.usecase

import com.qorehealth.core.domain.model.ActivityRecord
import com.qorehealth.core.domain.model.DataSource
import com.qorehealth.core.domain.model.HealthInsight
import com.qorehealth.core.domain.model.InsightTone
import com.qorehealth.core.domain.model.SleepSession
import com.qorehealth.core.domain.model.UserGoals
import com.qorehealth.core.domain.model.VitalsSummary

/**
 * Pure domain insight generator based strictly on observed measurements.
 * Never produces medical diagnoses or invented claims.
 */
object GenerateHealthInsightsUseCase {
    operator fun invoke(
        todayActivity: ActivityRecord?,
        recentActivities: List<ActivityRecord>,
        latestVitals: VitalsSummary?,
        latestSleep: SleepSession?,
        goals: UserGoals,
        isDemoMode: Boolean
    ): List<HealthInsight> {
        val insights = mutableListOf<HealthInsight>()
        val source = if (isDemoMode) DataSource.DEMO_FIXTURE else DataSource.DEVICE_BLE

        if (todayActivity == null && latestVitals == null && latestSleep == null) {
            return listOf(
                HealthInsight(
                    id = "no-data",
                    title = "No health data yet",
                    message = "Pair a verified Pebble Qore band in Device, or enable Demo Preview in More to explore the dashboard.",
                    tone = InsightTone.INFO,
                    source = DataSource.DEVICE_BLE
                )
            )
        }

        todayActivity?.let { act ->
            val goalPct = if (goals.dailySteps > 0) (act.steps * 100) / goals.dailySteps else 0
            if (goalPct >= 100) {
                insights += HealthInsight(
                    id = "step-goal-met",
                    title = "Daily step goal reached",
                    message = "You hit ${act.steps} steps ($goalPct% of your ${goals.dailySteps} goal).",
                    tone = InsightTone.POSITIVE,
                    source = source
                )
            } else if (recentActivities.size >= 2) {
                val yesterday = recentActivities.getOrNull(1)
                if (yesterday != null && yesterday.steps > 0) {
                    val delta = ((act.steps - yesterday.steps) * 100) / yesterday.steps
                    if (delta >= 10) {
                        insights += HealthInsight(
                            id = "steps-up",
                            title = "More active than yesterday",
                            message = "Step count is up $delta% compared to the previous recorded day.",
                            tone = InsightTone.POSITIVE,
                            source = source
                        )
                    }
                }
            }
        }

        latestSleep?.let { sleep ->
            val hours = sleep.totalDurationMinutes / 60
            val mins = sleep.totalDurationMinutes % 60
            insights += if (sleep.totalDurationMinutes >= goals.dailySleepMinutes) {
                HealthInsight(
                    id = "sleep-solid",
                    title = "Restful sleep duration",
                    message = "Recorded ${hours}h ${mins}m of sleep, meeting your daily target.",
                    tone = InsightTone.POSITIVE,
                    source = source
                )
            } else {
                HealthInsight(
                    id = "sleep-short",
                    title = "Shorter sleep recorded",
                    message = "Logged ${hours}h ${mins}m, below your ${goals.dailySleepMinutes / 60}h target.",
                    tone = InsightTone.CAUTION,
                    source = source
                )
            }
        }

        latestVitals?.restingHeartRateBpm?.let { rhr ->
            insights += HealthInsight(
                id = "rhr-summary",
                title = "Resting heart rate logged",
                message = "Latest resting HR is $rhr bpm. For informational wellness tracking only, not a medical diagnosis.",
                tone = InsightTone.INFO,
                source = source
            )
        }

        return insights
    }
}
