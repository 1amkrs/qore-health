package com.qorehealth.core.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class WorkoutCategory(
    val displayName: String,
    val completedTitle: String,
    val isOutdoor: Boolean,
    val supportsDistance: Boolean,
    val maxSpeedMps: Double
) {
    WALK("Walk", "Walk complete", isOutdoor = true, supportsDistance = true, maxSpeedMps = 6.0),
    RUN("Run", "Run complete", isOutdoor = true, supportsDistance = true, maxSpeedMps = 12.0),
    CYCLE("Cycle", "Ride complete", isOutdoor = true, supportsDistance = true, maxSpeedMps = 25.0),
    HIKE("Hike", "Hike complete", isOutdoor = true, supportsDistance = true, maxSpeedMps = 6.0),
    STRENGTH("Strength", "Strength complete", isOutdoor = false, supportsDistance = false, maxSpeedMps = 0.0),
    YOGA("Yoga", "Yoga complete", isOutdoor = false, supportsDistance = false, maxSpeedMps = 0.0),
    HIIT("HIIT", "HIIT complete", isOutdoor = false, supportsDistance = false, maxSpeedMps = 0.0),
    SWIM("Swim", "Swim complete", isOutdoor = false, supportsDistance = true, maxSpeedMps = 4.0),
    OTHER("Workout", "Workout complete", isOutdoor = false, supportsDistance = false, maxSpeedMps = 15.0)
}

@Serializable
sealed interface WorkoutGoal {
    @Serializable
    data object None : WorkoutGoal

    @Serializable
    data class Time(val minutes: Int) : WorkoutGoal

    @Serializable
    data class Distance(val meters: Double) : WorkoutGoal
}

@Serializable
enum class GpsStatus {
    OFF,
    SEARCHING,
    LOCKED,
    UNAVAILABLE,
    DENIED
}

@Serializable
enum class LiveWorkoutPhase {
    IDLE,
    COUNTDOWN,
    RUNNING,
    PAUSED,
    SUMMARY
}

@Serializable
data class RoutePoint(
    val latitude: Double,
    val longitude: Double,
    val epochMs: Long,
    val accuracyMeters: Float
)

@Serializable
data class WorkoutSplit(
    val index: Int,
    val durationMs: Long,
    val distanceMeters: Double? = null,
    val avgPaceSecPerKm: Int? = null,
    val isAutoKm: Boolean = false
)

@Serializable
data class WorkoutDetail(
    val workoutId: String,
    val steps: Int? = null,
    val avgPaceSecPerKm: Int? = null,
    val splits: List<WorkoutSplit> = emptyList(),
    val routePoints: List<RoutePoint> = emptyList()
)

@Serializable
enum class HeartRateZone(val number: Int, val label: String) {
    WARM_UP(1, "Warm-up"),
    EASY(2, "Easy"),
    AEROBIC(3, "Aerobic"),
    THRESHOLD(4, "Threshold"),
    PEAK(5, "Peak")
}

@Serializable
data class WorkoutLiveHeartRate(
    val currentBpm: Int? = null,
    val lastUpdatedEpochMs: Long? = null,
    val avgBpm: Int? = null,
    val minBpm: Int? = null,
    val maxBpm: Int? = null,
    val recentSamplesBpm: List<Int> = emptyList(),
    val isConnected: Boolean = false,
    val isMeasuring: Boolean = false,
    val isContinuousStream: Boolean = false,
    val statusNote: String? = null,
    val deviceName: String? = null
) {
    val hasReadings: Boolean get() = currentBpm != null
}

@Serializable
data class LiveWorkoutState(
    val phase: LiveWorkoutPhase = LiveWorkoutPhase.IDLE,
    val countdownSeconds: Int = 0,
    val category: WorkoutCategory = WorkoutCategory.RUN,
    val goal: WorkoutGoal = WorkoutGoal.None,
    val trackGps: Boolean = false,
    val trackSteps: Boolean = false,
    val gpsStatus: GpsStatus = GpsStatus.OFF,
    val startedAtEpochMs: Long = 0L,
    val startedAtElapsedMs: Long = 0L,
    val pausedTotalMs: Long = 0L,
    val pausedAtElapsedMs: Long? = null,
    val elapsedMs: Long = 0L,
    val distanceMeters: Double = 0.0,
    val currentPaceSecPerKm: Int? = null,
    val avgPaceSecPerKm: Int? = null,
    val steps: Int = 0,
    val liveHeartRateBpm: Int? = null,
    val avgHeartRateBpm: Int? = null,
    val maxHeartRateBpm: Int? = null,
    val heartRateSamplesBpm: List<Int> = emptyList(),
    val splits: List<WorkoutSplit> = emptyList(),
    val routePoints: List<RoutePoint> = emptyList(),
    val lastLapElapsedMs: Long = 0L,
    val lastLapDistanceMeters: Double = 0.0,
    val autoKmCount: Int = 0,
    val screenLocked: Boolean = false
) {
    val isActive: Boolean
        get() = phase == LiveWorkoutPhase.COUNTDOWN ||
            phase == LiveWorkoutPhase.RUNNING ||
            phase == LiveWorkoutPhase.PAUSED
}
