package com.qorehealth.core.domain.usecase

import com.qorehealth.core.domain.model.ActivityRecord
import com.qorehealth.core.domain.model.DataSource
import com.qorehealth.core.domain.model.HealthInsight
import com.qorehealth.core.domain.model.InsightTone
import com.qorehealth.core.domain.model.SleepSession
import com.qorehealth.core.domain.model.UserGoals
import com.qorehealth.core.domain.model.VitalsSummary

/**
 * Generates friendly, plain-English wellness highlights from recorded stats.
 * Never produces medical diagnoses.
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
                    title = "All set when you are",
                    message = "Pair your Pebble Qore in Device, or try sample data to look around first.",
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
                    title = "Goal crushed!",
                    message = "You hit ${act.steps} steps today — $goalPct% of your goal.",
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
                            message = "You're up $delta% in steps compared to yesterday.",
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
                    title = "Solid night's rest",
                    message = "You slept ${hours}h ${mins}m — right on target.",
                    tone = InsightTone.POSITIVE,
                    source = source
                )
            } else {
                HealthInsight(
                    id = "sleep-short",
                    title = "A shorter night",
                    message = "You got ${hours}h ${mins}m, a bit under your ${goals.dailySleepMinutes / 60}h goal.",
                    tone = InsightTone.CAUTION,
                    source = source
                )
            }
        }

        latestVitals?.restingHeartRateBpm?.let { rhr ->
            insights += HealthInsight(
                id = "rhr-summary",
                title = "Resting heart rate",
                message = "Latest resting heart rate is $rhr bpm.",
                tone = InsightTone.INFO,
                source = source
            )
        }

        return insights
    }
}
