package com.qorehealth.core.domain.model

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

@Serializable
enum class WeightUnit(val label: String, val barDefault: Double, val step: Double) {
    KG("kg", barDefault = 20.0, step = 2.5),
    LB("lb", barDefault = 45.0, step = 5.0)
}

@Serializable
enum class TrainingScheduleMode(val label: String) {
    FIXED_WEEK("Fixed week"),
    ROTATION("Rotation")
}

@Serializable
enum class EquipmentPlace(
    val label: String,
    val allowed: Set<EquipmentType>
) {
    ALL("All kit", EquipmentType.entries.toSet()),
    COMMERCIAL_GYM(
        "Gym",
        setOf(
            EquipmentType.BARBELL,
            EquipmentType.DUMBBELL,
            EquipmentType.MACHINE,
            EquipmentType.CABLE,
            EquipmentType.BODYWEIGHT,
            EquipmentType.KETTLEBELL,
            EquipmentType.BAND
        )
    ),
    HOME_DUMBBELLS(
        "Home DB",
        setOf(EquipmentType.DUMBBELL, EquipmentType.BODYWEIGHT, EquipmentType.BAND, EquipmentType.KETTLEBELL)
    ),
    BODYWEIGHT(
        "Bodyweight",
        setOf(EquipmentType.BODYWEIGHT, EquipmentType.BAND)
    )
}

@Serializable
enum class MuscleGroup(
    val displayName: String,
    val isFront: Boolean,
    val isBack: Boolean
) {
    CHEST("Chest", isFront = true, isBack = false),
    BACK("Back", isFront = false, isBack = true),
    SHOULDERS("Shoulders", isFront = true, isBack = true),
    BICEPS("Biceps", isFront = true, isBack = false),
    TRICEPS("Triceps", isFront = false, isBack = true),
    FOREARMS("Forearms", isFront = true, isBack = true),
    CORE("Core", isFront = true, isBack = false),
    QUADS("Quads", isFront = true, isBack = false),
    HAMSTRINGS("Hamstrings", isFront = false, isBack = true),
    GLUTES("Glutes", isFront = false, isBack = true),
    CALVES("Calves", isFront = false, isBack = true)
}

@Serializable
enum class EquipmentType(val displayName: String) {
    BARBELL("Barbell"),
    DUMBBELL("Dumbbell"),
    MACHINE("Machine"),
    CABLE("Cable"),
    BODYWEIGHT("Bodyweight"),
    KETTLEBELL("Kettlebell"),
    BAND("Band")
}

@Serializable
enum class SetType(val shortLabel: String, val displayName: String) {
    WORKING("W", "Working"),
    WARMUP("WU", "Warm-up"),
    DROP("D", "Drop"),
    FAILURE("F", "Failure"),
    REST_PAUSE("RP", "Rest-Pause"),
    CLUSTER("CL", "Cluster")
}

@Serializable
data class ExerciseDef(
    val id: String,
    val name: String,
    val primaryMuscle: MuscleGroup,
    val secondaryMuscles: List<MuscleGroup> = emptyList(),
    val equipment: EquipmentType,
    val cue: String = "",
    val level: String = "",
    val category: String = "Strength",
    val instructions: List<String> = emptyList(),
    val isCustom: Boolean = false
)

@Serializable
data class WorkoutSetLog(
    val setNumber: Int,
    val type: SetType = SetType.WORKING,
    val reps: Int = 8,
    val weightKg: Double = 0.0,
    val completed: Boolean = false,
    val isPr: Boolean = false,
    val rpe: Float? = null
)

@Serializable
data class ExerciseLogEntry(
    val exerciseId: String,
    val exerciseName: String,
    val primaryMuscle: MuscleGroup,
    val sets: List<WorkoutSetLog> = emptyList(),
    val restSeconds: Int = 90,
    val supersetGroupId: Int? = null
)

@Serializable
data class GymSessionRecord(
    val workoutId: String,
    val title: String,
    val startedAtEpochMs: Long,
    val durationMinutes: Int,
    val entries: List<ExerciseLogEntry>,
    val totalVolumeKg: Double,
    val totalSets: Int,
    val prCount: Int,
    val notes: String = "",
    val routineId: String? = null
)

@Serializable
data class RoutineExerciseTarget(
    val exerciseId: String,
    val targetSets: Int = 3,
    val targetReps: Int = 10,
    val restSeconds: Int = 90
)

@Serializable
data class RoutineDef(
    val id: String,
    val name: String,
    val folder: String = "General",
    val exercises: List<RoutineExerciseTarget> = emptyList(),
    val isStarter: Boolean = false
)

@Serializable
data class WeeklyPlanDay(
    val dayOfWeek: DayOfWeek,
    val routineId: String? = null
)

@Serializable
data class LiveGymSessionState(
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val routineId: String? = null,
    val title: String = "Strength session",
    val startedAtEpochMs: Long = 0L,
    val startedAtElapsedMs: Long = 0L,
    val pausedTotalMs: Long = 0L,
    val pausedAtElapsedMs: Long? = null,
    val elapsedMs: Long = 0L,
    val entries: List<ExerciseLogEntry> = emptyList(),
    val activeExerciseIndex: Int = 0,
    val defaultRestSeconds: Int = 90,
    val restRemainingSeconds: Int = 0,
    val restTotalSeconds: Int = 90,
    val restEndsAtElapsedMs: Long? = null,
    val restEndsAtWallEpochMs: Long? = null,
    val restRunning: Boolean = false
)

@Serializable
data class ExerciseHistoryPoint(
    val epochMs: Long,
    val bestWeightKg: Double,
    val bestEstimated1RmKg: Double,
    val volumeKg: Double,
    val summary: String
)

@Serializable
data class ProgressionSuggestion(
    val headline: String,
    val detail: String,
    val suggestedWeightKg: Double? = null,
    val suggestedReps: Int? = null
)

@Serializable
data class ExerciseStats(
    val exerciseId: String,
    val sessionCount: Int,
    val bestWeightKg: Double?,
    val bestEstimated1RmKg: Double?,
    val totalVolumeKg: Double,
    val lastPerformedSummary: String?
)

@Serializable
data class GymProgressStats(
    val totalSessions: Int,
    val totalSets: Int,
    val totalVolumeKg: Double,
    val totalPrs: Int,
    val weeklySessions: Int,
    val weeklySets: Int,
    val weeklyVolumeKg: Double,
    val weeklyPrs: Int,
    val streakDays: Int,
    val activeDatesThisWeek: Set<DayOfWeek>,
    val dailyIntensityMap: Map<LocalDate, Int>
)
