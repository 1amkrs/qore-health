package com.qorehealth.core.domain.model

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

/**
 * Provenance tag attached to every measurement so real device data and
 * explicitly enabled demo preview fixtures can never be confused.
 */
@Serializable
enum class DataSource {
    DEVICE_BLE,
    HEALTH_CONNECT,
    MANUAL,
    DEMO_FIXTURE
}

@Serializable
enum class TimeRange {
    DAY,
    WEEK,
    MONTH
}

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

@Serializable
data class UserGoals(
    val dailySteps: Int = 10_000,
    val dailyCaloriesKcal: Int = 450,
    val dailyActiveMinutes: Int = 45,
    val dailySleepMinutes: Int = 480,
    val userName: String = "Friend"
)

@Serializable
data class ReminderPrefs(
    val morningSleepEnabled: Boolean = false,
    val morningHour: Int = 8,
    val morningMinute: Int = 30,
    val eveningStepsEnabled: Boolean = false,
    val eveningHour: Int = 20,
    val eveningMinute: Int = 0
)

@Serializable
data class HourlySteps(
    val hour: Int, // 0..23
    val steps: Int
)

@Serializable
data class ActivityRecord(
    val id: String,
    val timestampEpochMs: Long,
    val timeZoneId: String,
    val date: LocalDate,
    val steps: Int,
    val distanceMeters: Double,
    val caloriesKcal: Int,
    val activeMinutes: Int,
    val hourlyBreakdown: List<HourlySteps> = emptyList(),
    val source: DataSource
)

@Serializable
data class WorkoutSession(
    val id: String,
    val title: String,
    val category: String,
    val startEpochMs: Long,
    val durationMinutes: Int,
    val distanceMeters: Double? = null,
    val caloriesKcal: Int? = null,
    val avgHeartRateBpm: Int? = null,
    val timeZoneId: String,
    val source: DataSource
)

@Serializable
data class HeartRateSample(
    val id: String,
    val timestampEpochMs: Long,
    val timeZoneId: String,
    val bpm: Int,
    val source: DataSource
)

@Serializable
data class VitalsSummary(
    val id: String,
    val timestampEpochMs: Long,
    val timeZoneId: String,
    val date: LocalDate,
    val avgHeartRateBpm: Int? = null,
    val restingHeartRateBpm: Int? = null,
    val minHeartRateBpm: Int? = null,
    val maxHeartRateBpm: Int? = null,
    val hrvMs: Int? = null,
    val spo2Percent: Int? = null,
    val stressScore: Int? = null,
    val source: DataSource
)

@Serializable
enum class SleepStageType {
    DEEP,
    LIGHT,
    REM,
    AWAKE
}

@Serializable
data class SleepStageSegment(
    val stage: SleepStageType,
    val startEpochMs: Long,
    val endEpochMs: Long
)

@Serializable
data class SleepSession(
    val id: String,
    val date: LocalDate,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val timeZoneId: String,
    val totalDurationMinutes: Int,
    val deepMinutes: Int? = null,
    val lightMinutes: Int? = null,
    val remMinutes: Int? = null,
    val awakeMinutes: Int? = null,
    val sleepScore: Int? = null, // Only populated if provided by device or demo fixture
    val stages: List<SleepStageSegment> = emptyList(),
    val source: DataSource
) {
    /** True only when the source explicitly reported stage durations. */
    val hasStageBreakdown: Boolean
        get() = deepMinutes != null || lightMinutes != null || remMinutes != null || awakeMinutes != null
}

@Serializable
data class HealthInsight(
    val id: String,
    val title: String,
    val message: String,
    val tone: InsightTone,
    val source: DataSource
)

@Serializable
enum class InsightTone {
    INFO,
    POSITIVE,
    CAUTION
}

@Serializable
data class SyncCheckpoint(
    val deviceAddress: String,
    val lastSyncEpochMs: Long,
    val lastSyncTimeZoneId: String,
    val recordsSynced: Int,
    val statusMessage: String
)

@Serializable
data class PairedDeviceInfo(
    val name: String?,
    val address: String,
    val model: String? = null,
    val firmwareVersion: String? = null,
    val batteryPercent: Int? = null,
    val lastSyncEpochMs: Long? = null,
    val protocolVerified: Boolean = false
)

@Serializable
data class HealthExportBundle(
    val schemaVersion: Int = 1,
    val exportedAtEpochMs: Long,
    val appName: String = "Qore Health",
    val includesDemoFixtures: Boolean,
    val activities: List<ActivityRecord>,
    val workouts: List<WorkoutSession>,
    val heartRateSamples: List<HeartRateSample>,
    val vitalsSummaries: List<VitalsSummary>,
    val sleepSessions: List<SleepSession>,
    val syncCheckpoints: List<SyncCheckpoint>,
    val gymSessions: List<GymSessionRecord> = emptyList()
)
