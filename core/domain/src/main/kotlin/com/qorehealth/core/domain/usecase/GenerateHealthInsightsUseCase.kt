package com.qorehealth.core.domain.usecase

import com.qorehealth.core.domain.model.ActivityRecord
import com.qorehealth.core.domain.model.DataSource
import com.qorehealth.core.domain.model.HealthInsight
import com.qorehealth.core.domain.model.InsightTone
import com.qorehealth.core.domain.model.SleepSession
import com.qorehealth.core.domain.model.UserGoals
import com.qorehealth.core.domain.model.VitalsSummary
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.minus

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
                    title = "Ready when you are",
                    message = "Connect a device to start tracking your steps, heart rate, and sleep.",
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
                    title = "Goal reached",
                    message = "${act.steps} steps today. That's $goalPct% of your goal.",
                    tone = InsightTone.POSITIVE,
                    source = source
                )
            } else {
                val yesterdayDate = act.date.minus(DatePeriod(days = 1))
                val yesterday = recentActivities.firstOrNull { it.date == yesterdayDate }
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
            val durationLabel = if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
            val isNap = sleep.id.startsWith("ble-nap-")
            insights += when {
                isNap -> HealthInsight(
                    id = "sleep-nap",
                    title = "Daytime nap",
                    message = "$durationLabel nap logged today.",
                    tone = InsightTone.INFO,
                    source = source
                )
                sleep.totalDurationMinutes >= goals.dailySleepMinutes -> HealthInsight(
                    id = "sleep-solid",
                    title = "Solid night's rest",
                    message = "$durationLabel of sleep. Right on target.",
                    tone = InsightTone.POSITIVE,
                    source = source
                )
                else -> HealthInsight(
                    id = "sleep-short",
                    title = "Shorter night",
                    message = "$durationLabel of sleep. Under your ${goals.dailySleepMinutes / 60}h goal.",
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
