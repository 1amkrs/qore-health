package com.qorehealth.core.domain.model

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

@Serializable
enum class EffortScale(val label: String) {
    RPE("RPE"),
    RIR("RIR")
}

@Serializable
data class CustomPlace(
    val id: String,
    val name: String,
    val allowedEquipment: Set<EquipmentType> = EquipmentType.entries.toSet(),
    val barWeightKg: Double = 20.0,
    /** Plate weight in kg -> total count owned across both sides (pairs = count / 2). */
    val plateCountsKg: Map<Double, Int> = defaultMetricPlates(),
    val dumbbellsKg: List<Double> = emptyList()
) {
    companion object {
        fun defaultMetricPlates(): Map<Double, Int> = mapOf(
            25.0 to 2,
            20.0 to 4,
            15.0 to 2,
            10.0 to 4,
            5.0 to 4,
            2.5 to 4,
            1.25 to 2
        )
    }
}

@Serializable
data class ExerciseNoteMedia(
    val exerciseId: String,
    val note: String = "",
    val mediaPath: String? = null,
    val mediaMimeType: String? = null
)

@Serializable
data class ProgramExercisePlan(
    val exerciseId: String,
    val sets: Int = 3,
    val reps: Int = 10,
    val restSeconds: Int = 90,
    val supersetNext: Boolean = false
)

@Serializable
data class ProgramDayPlan(
    val name: String,
    val exercises: List<ProgramExercisePlan>
)

@Serializable
data class ProgramTemplate(
    val id: String,
    val name: String,
    val focus: String,
    val daysPerWeek: Int,
    val level: String,
    val equipmentLabel: String,
    val days: List<ProgramDayPlan>
)

@Serializable
data class CircuitStep(
    val id: String,
    val label: String,
    val workSeconds: Int = 40,
    val restSeconds: Int = 20
)

@Serializable
data class CircuitDef(
    val id: String,
    val name: String,
    val rounds: Int = 3,
    val steps: List<CircuitStep> = emptyList(),
    val isStarter: Boolean = false
)

@Serializable
enum class RecoveryKind(val displayName: String, val unitHint: String) {
    SAUNA("Sauna", "Heat exposure"),
    COLD_PLUNGE("Cold plunge", "Cold immersion"),
    CONTRAST("Contrast", "Heat + cold rounds"),
    BREATHWORK("Breathwork", "Box / calm breathing")
}

@Serializable
data class RecoveryPhase(
    val label: String,
    val seconds: Int,
    val isHeat: Boolean = false,
    val isCold: Boolean = false
)

@Serializable
data class RecoveryProtocol(
    val id: String,
    val kind: RecoveryKind,
    val name: String,
    val summary: String,
    val phases: List<RecoveryPhase>
)

@Serializable
data class RecoverySessionRecord(
    val id: String,
    val kind: RecoveryKind,
    val title: String,
    val startedAtEpochMs: Long,
    val durationSeconds: Int,
    val notes: String = ""
)

@Serializable
enum class BodyMeasureKey(
    val displayName: String,
    val unit: String,
    val supportsSides: Boolean = false
) {
    WEIGHT("Weight", "kg"),
    BODY_FAT("Body fat", "%"),
    NECK("Neck", "cm"),
    SHOULDERS("Shoulders", "cm"),
    CHEST("Chest", "cm"),
    ARM("Arm", "cm", supportsSides = true),
    FOREARM("Forearm", "cm", supportsSides = true),
    WAIST("Waist", "cm"),
    ABDOMEN("Abdomen", "cm"),
    HIPS("Hips", "cm"),
    THIGH("Thigh", "cm", supportsSides = true),
    CALF("Calf", "cm", supportsSides = true),
    BLOOD_PRESSURE("Blood pressure", "mmHg")
}

@Serializable
data class BodyMeasureEntry(
    val id: String,
    val dateEpochMs: Long,
    val key: BodyMeasureKey,
    val value: Double,
    val leftValue: Double? = null,
    val rightValue: Double? = null,
    val diastolicMmHg: Double? = null,
    val pulseBpm: Int? = null,
    val note: String = ""
)

@Serializable
data class ProgressPhotoEntry(
    val id: String,
    val epochMs: Long,
    val filePath: String,
    val poseLabel: String = "Front",
    val weightKg: Double? = null,
    val note: String = ""
)

@Serializable
data class JournalEntry(
    val id: String,
    val epochMs: Long,
    val title: String,
    val body: String,
    val tags: List<String> = emptyList(),
    val photoPath: String? = null,
    val linkedSessionId: String? = null
)

@Serializable
enum class PassFormat(val displayName: String) {
    QR("QR code"),
    CODE128("Code 128"),
    CODE39("Code 39"),
    PHOTO("Photo card")
}

@Serializable
data class GymPassEntry(
    val id: String,
    val name: String,
    val code: String,
    val format: PassFormat = PassFormat.QR,
    val memberNumber: String = "",
    val photoPath: String? = null,
    val colorIndex: Int = 0
)

@Serializable
enum class AwardCategory {
    SESSIONS,
    VOLUME,
    CONSISTENCY,
    RECORDS,
    EXPLORE
}

@Serializable
data class AwardBadge(
    val id: String,
    val title: String,
    val description: String,
    val category: AwardCategory,
    val current: Int,
    val target: Int,
    val unlocked: Boolean
)

@Serializable
data class LevelProgress(
    val level: Int,
    val totalXp: Int,
    val xpIntoLevel: Int,
    val xpForNextLevel: Int
)

@Serializable
data class RepRangePr(
    val repTarget: Int,
    val label: String,
    val weightKg: Double,
    val reps: Int,
    val achievedEpochMs: Long
)

@Serializable
data class MonthlyRecapStats(
    val monthLabel: String,
    val sessions: Int,
    val totalSets: Int,
    val totalVolumeKg: Double,
    val prCount: Int,
    val topMuscle: MuscleGroup?,
    val longestStreakDays: Int,
    val activeDays: Int
)

@Serializable
data class SessionComparison(
    val currentTitle: String,
    val previousTitle: String,
    val volumeDeltaKg: Double,
    val setsDelta: Int,
    val durationDeltaMin: Int,
    val currentDate: LocalDate,
    val previousDate: LocalDate
)

@Serializable
enum class MealSlot(val displayName: String) {
    BREAKFAST("Breakfast"),
    LUNCH("Lunch"),
    DINNER("Dinner"),
    SNACK("Snack")
}

@Serializable
data class NutritionFoodLog(
    val id: String,
    val dateIso: String,
    val slot: MealSlot,
    val name: String,
    val caloriesKcal: Int,
    val proteinGrams: Double,
    val carbsGrams: Double,
    val fatGrams: Double,
    val servings: Double = 1.0
)

@Serializable
data class SupplementDef(
    val id: String,
    val name: String,
    val doseLabel: String,
    val stockCount: Int,
    val takenToday: Boolean = false
)

@Serializable
data class NutritionSummary(
    val dateIso: String,
    val caloriesKcal: Int,
    val proteinGrams: Double,
    val carbsGrams: Double,
    val fatGrams: Double,
    val waterMl: Int
)

@Serializable
data class ParsedMealItem(
    val name: String,
    val caloriesKcal: Int,
    val proteinGrams: Double,
    val carbsGrams: Double,
    val fatGrams: Double
)

@Serializable
data class ImportedWorkoutPreview(
    val sourceFormat: String,
    val sessionCount: Int,
    val exerciseCount: Int,
    val totalSets: Int,
    val sessions: List<GymSessionRecord>,
    val warnings: List<String> = emptyList()
)

@Serializable
data class FullBackupBundle(
    val schemaVersion: Int = 1,
    val exportedAtEpochMs: Long,
    val healthBundleJson: String,
    val gymSessions: List<GymSessionRecord> = emptyList(),
    val routines: List<RoutineDef> = emptyList(),
    val weeklyPlan: List<WeeklyPlanDay> = emptyList(),
    val customExercises: List<ExerciseDef> = emptyList(),
    val places: List<CustomPlace> = emptyList(),
    val circuits: List<CircuitDef> = emptyList(),
    val recoveryLogs: List<RecoverySessionRecord> = emptyList(),
    val bodyMeasures: List<BodyMeasureEntry> = emptyList(),
    val journalEntries: List<JournalEntry> = emptyList(),
    val gymPasses: List<GymPassEntry> = emptyList(),
    val noteMedia: List<ExerciseNoteMedia> = emptyList()
)
