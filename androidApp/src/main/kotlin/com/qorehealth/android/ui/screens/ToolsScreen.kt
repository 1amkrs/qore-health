package com.qorehealth.android.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.qorehealth.core.domain.model.FullBackupBundle
import com.qorehealth.android.ui.components.expressiveEnter
import com.qorehealth.android.ui.components.rememberIsLandscape
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.BodyMeasureEntry
import com.qorehealth.core.domain.model.CircuitDef
import com.qorehealth.core.domain.model.CustomPlace
import com.qorehealth.core.domain.model.EffortScale
import com.qorehealth.core.domain.model.ExerciseDef
import com.qorehealth.core.domain.model.GymPassEntry
import com.qorehealth.core.domain.model.GymSessionRecord
import com.qorehealth.core.domain.model.JournalEntry
import com.qorehealth.core.domain.model.MealSlot
import com.qorehealth.core.domain.model.NutritionFoodLog
import com.qorehealth.core.domain.model.ProgramTemplate
import com.qorehealth.core.domain.model.ProgressPhotoEntry
import com.qorehealth.core.domain.model.RecoverySessionRecord
import com.qorehealth.core.domain.model.RoutePoint
import com.qorehealth.core.domain.model.SupplementDef
import com.qorehealth.core.domain.model.WeeklyPlanDay
import com.qorehealth.core.domain.model.WeightUnit
import com.qorehealth.core.domain.model.WorkoutDetail
import com.qorehealth.core.domain.usecase.GymAwardsEngine
import com.qorehealth.core.domain.usecase.GymMath
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

fun buildToolSubtitles(
    todayDate: LocalDate,
    gymSessions: List<GymSessionRecord>,
    plannedRestDays: Set<DayOfWeek>,
    customPlaces: List<CustomPlace>,
    circuits: List<CircuitDef>,
    recoverySessions: List<RecoverySessionRecord>,
    bodyMeasures: List<BodyMeasureEntry>,
    progressPhotos: List<ProgressPhotoEntry>,
    journalEntries: List<JournalEntry>,
    gymPasses: List<GymPassEntry>
): Map<WorkoutToolDest, String> {
    val streak = GymAwardsEngine.computeRestDayAwareStreak(gymSessions, todayDate, plannedRestDays)
    val awards = GymAwardsEngine.computeAwards(gymSessions, streak, bodyMeasures.size, recoverySessions.size, journalEntries.size)
    val unlocked = awards.count { it.unlocked }
    return mapOf(
        WorkoutToolDest.AWARDS to "$unlocked/${awards.size} medals",
        WorkoutToolDest.PLACES to if (customPlaces.isEmpty()) "Bars & plates" else "${customPlaces.size} saved",
        WorkoutToolDest.CIRCUITS to if (circuits.isEmpty()) "HIIT & EMOM" else "${circuits.size} timers",
        WorkoutToolDest.RECOVERY to if (recoverySessions.isEmpty()) "Sauna & breath" else "${recoverySessions.size} logs",
        WorkoutToolDest.MEASURES to if (bodyMeasures.isEmpty()) "12 measures" else "${bodyMeasures.size} logs",
        WorkoutToolDest.PHOTOS to if (progressPhotos.isEmpty()) "Timeline" else "${progressPhotos.size} photos",
        WorkoutToolDest.JOURNAL to if (journalEntries.isEmpty()) "Notes & tags" else "${journalEntries.size} notes"
    )
}

@Composable
fun ToolsScreen(
    todayDate: LocalDate,
    weightUnit: WeightUnit,
    exercises: List<ExerciseDef>,
    weeklyPlan: List<WeeklyPlanDay>,
    gymSessions: List<GymSessionRecord>,
    workoutDetails: Map<String, WorkoutDetail>,
    customPlaces: List<CustomPlace>,
    activePlaceId: String?,
    circuits: List<CircuitDef>,
    recoverySessions: List<RecoverySessionRecord>,
    bodyMeasures: List<BodyMeasureEntry>,
    progressPhotos: List<ProgressPhotoEntry>,
    journalEntries: List<JournalEntry>,
    gymPasses: List<GymPassEntry>,
    foodLogs: List<NutritionFoodLog>,
    waterMl: Int,
    supplements: List<SupplementDef>,
    effortScale: EffortScale,
    deloadPercent: Int,
    voiceCoachEnabled: Boolean,
    restSoundUri: String?,
    nutritionEnabled: Boolean,
    fastingStartMs: Long?,
    calcHeightCm: Int,
    calcAge: Int,
    calcIsMale: Boolean,
    bottomContentPadding: Dp = 108.dp,
    onSaveCalcProfile: (heightCm: Int, age: Int, isMale: Boolean) -> Unit = { _, _, _ -> },
    onImportProgram: (ProgramTemplate) -> Unit = {},
    onSetActivePlaceId: (String?) -> Unit = {},
    onSavePlace: (CustomPlace) -> Unit = {},
    onDeletePlace: (String) -> Unit = {},
    onSaveCircuit: (CircuitDef) -> Unit = {},
    onDeleteCircuit: (String) -> Unit = {},
    onSaveRecovery: (RecoverySessionRecord) -> Unit = {},
    onSaveBodyMeasure: (BodyMeasureEntry) -> Unit = {},
    onDeleteBodyMeasure: (String) -> Unit = {},
    onSaveProgressPhoto: (ProgressPhotoEntry) -> Unit = {},
    onDeleteProgressPhoto: (String) -> Unit = {},
    onSaveJournal: (JournalEntry) -> Unit = {},
    onDeleteJournal: (String) -> Unit = {},
    onSaveGymPass: (GymPassEntry) -> Unit = {},
    onDeleteGymPass: (String) -> Unit = {},
    onSetEffortScale: (EffortScale) -> Unit = {},
    onSetDeloadPercent: (Int) -> Unit = {},
    onSetVoiceCoach: (Boolean) -> Unit = {},
    onSetRestSoundUri: (String?) -> Unit = {},
    onAddFood: (String, MealSlot, Int, Double, Double, Double) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteFood: (String) -> Unit = {},
    onAddWater: (Int) -> Unit = {},
    onSaveSupplement: (SupplementDef) -> Unit = {},
    onToggleSupplement: (SupplementDef) -> Unit = {},
    onDeleteSupplement: (String) -> Unit = {},
    onSetFastingStart: (Long?) -> Unit = {},
    onParseMealText: (String, MealSlot) -> Unit = { _, _ -> },
    onBuildBackup: suspend () -> FullBackupBundle = { FullBackupBundle(exportedAtEpochMs = 0L, healthBundleJson = "{}") },
    onRestoreZip: (Uri) -> Unit = {},
    onImportSessions: (List<GymSessionRecord>) -> Unit = {},
    onImportGpxRoute: (String, List<RoutePoint>) -> Unit = { _, _ -> },
    onOpenBodyComposition: () -> Unit = {},
    onShowToast: (String) -> Unit = {}
) {
    val colors = QoreTheme.colors
    var activeTool by remember { mutableStateOf<WorkoutToolDest?>(null) }
    val activePlace = remember(customPlaces, activePlaceId) { customPlaces.firstOrNull { it.id == activePlaceId } }
    val plannedRestDays = remember(weeklyPlan) {
        GymMath.orderedWeekDays.filter { day -> weeklyPlan.firstOrNull { it.dayOfWeek == day }?.routineId == null }.toSet()
    }
    val toolSubtitles = remember(
        gymSessions,
        todayDate,
        plannedRestDays,
        customPlaces,
        circuits,
        recoverySessions,
        bodyMeasures,
        progressPhotos,
        journalEntries,
        gymPasses
    ) {
        buildToolSubtitles(
            todayDate = todayDate,
            gymSessions = gymSessions,
            plannedRestDays = plannedRestDays,
            customPlaces = customPlaces,
            circuits = circuits,
            recoverySessions = recoverySessions,
            bodyMeasures = bodyMeasures,
            progressPhotos = progressPhotos,
            journalEntries = journalEntries,
            gymPasses = gymPasses
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(
                modifier = Modifier.padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Tools",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.textPrimary
                )
                Text(
                    text = "Programs, calculators, recovery, and gear.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        }

        item {
            Surface(
                onClick = onOpenBodyComposition,
                shape = RoundedCornerShape(24.dp),
                color = colors.cardTintedLavender,
                modifier = Modifier.fillMaxWidth().expressiveEnter(index = 0)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.accentPrimary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.MonitorWeight, contentDescription = null, tint = colors.accentPrimary, modifier = Modifier.size(22.dp))
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Body composition", style = MaterialTheme.typography.titleSmall, color = colors.onCardLavender)
                        Text("Smart scale, BMI, fat, muscle, water, BMR & goals", style = MaterialTheme.typography.bodySmall, color = colors.onCardLavender.copy(alpha = 0.72f), maxLines = 1)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.onCardLavender.copy(alpha = 0.7f))
                }
            }
        }

        item {
            val isLandscape = rememberIsLandscape()
            Column(modifier = Modifier.expressiveEnter(index = 1)) {
                ToolsHubGridSections(
                    nutritionEnabled = nutritionEnabled,
                    liveSubtitles = toolSubtitles,
                    columns = if (isLandscape) 3 else 2,
                    onSelect = { activeTool = it }
                )
            }
        }
    }

    ToolModalHost(
        activeTool = activeTool,
        todayDate = todayDate,
        weightUnit = weightUnit,
        exercises = exercises,
        activePlace = activePlace,
        plannedRestDays = plannedRestDays,
        gymSessions = gymSessions,
        workoutDetails = workoutDetails,
        customPlaces = customPlaces,
        activePlaceId = activePlaceId,
        circuits = circuits,
        recoverySessions = recoverySessions,
        bodyMeasures = bodyMeasures,
        progressPhotos = progressPhotos,
        journalEntries = journalEntries,
        gymPasses = gymPasses,
        foodLogs = foodLogs,
        waterMl = waterMl,
        supplements = supplements,
        effortScale = effortScale,
        deloadPercent = deloadPercent,
        voiceCoachEnabled = voiceCoachEnabled,
        restSoundUri = restSoundUri,
        fastingStartMs = fastingStartMs,
        calcHeightCm = calcHeightCm,
        calcAge = calcAge,
        calcIsMale = calcIsMale,
        onSaveCalcProfile = onSaveCalcProfile,
        onImportProgram = onImportProgram,
        onSetActivePlaceId = onSetActivePlaceId,
        onSavePlace = onSavePlace,
        onDeletePlace = onDeletePlace,
        onSaveCircuit = onSaveCircuit,
        onDeleteCircuit = onDeleteCircuit,
        onSaveRecovery = onSaveRecovery,
        onSaveBodyMeasure = onSaveBodyMeasure,
        onDeleteBodyMeasure = onDeleteBodyMeasure,
        onSaveProgressPhoto = onSaveProgressPhoto,
        onDeleteProgressPhoto = onDeleteProgressPhoto,
        onSaveJournal = onSaveJournal,
        onDeleteJournal = onDeleteJournal,
        onSaveGymPass = onSaveGymPass,
        onDeleteGymPass = onDeleteGymPass,
        onSetEffortScale = onSetEffortScale,
        onSetDeloadPercent = onSetDeloadPercent,
        onSetVoiceCoach = onSetVoiceCoach,
        onSetRestSoundUri = onSetRestSoundUri,
        onAddFood = onAddFood,
        onDeleteFood = onDeleteFood,
        onAddWater = onAddWater,
        onSaveSupplement = onSaveSupplement,
        onToggleSupplement = onToggleSupplement,
        onDeleteSupplement = onDeleteSupplement,
        onSetFastingStart = onSetFastingStart,
        onParseMealText = onParseMealText,
        onBuildBackup = onBuildBackup,
        onRestoreZip = onRestoreZip,
        onImportSessions = onImportSessions,
        onImportGpxRoute = onImportGpxRoute,
        onShowToast = onShowToast,
        onDismiss = { activeTool = null }
    )
}

@Composable
fun ToolModalHost(
    activeTool: WorkoutToolDest?,
    todayDate: LocalDate,
    weightUnit: WeightUnit,
    exercises: List<ExerciseDef>,
    activePlace: CustomPlace?,
    plannedRestDays: Set<DayOfWeek>,
    gymSessions: List<GymSessionRecord>,
    workoutDetails: Map<String, WorkoutDetail>,
    customPlaces: List<CustomPlace>,
    activePlaceId: String?,
    circuits: List<CircuitDef>,
    recoverySessions: List<RecoverySessionRecord>,
    bodyMeasures: List<BodyMeasureEntry>,
    progressPhotos: List<ProgressPhotoEntry>,
    journalEntries: List<JournalEntry>,
    gymPasses: List<GymPassEntry>,
    foodLogs: List<NutritionFoodLog>,
    waterMl: Int,
    supplements: List<SupplementDef>,
    effortScale: EffortScale,
    deloadPercent: Int,
    voiceCoachEnabled: Boolean,
    restSoundUri: String?,
    fastingStartMs: Long?,
    calcHeightCm: Int,
    calcAge: Int,
    calcIsMale: Boolean,
    onSaveCalcProfile: (heightCm: Int, age: Int, isMale: Boolean) -> Unit,
    onImportProgram: (ProgramTemplate) -> Unit,
    onSetActivePlaceId: (String?) -> Unit,
    onSavePlace: (CustomPlace) -> Unit,
    onDeletePlace: (String) -> Unit,
    onSaveCircuit: (CircuitDef) -> Unit,
    onDeleteCircuit: (String) -> Unit,
    onSaveRecovery: (RecoverySessionRecord) -> Unit,
    onSaveBodyMeasure: (BodyMeasureEntry) -> Unit,
    onDeleteBodyMeasure: (String) -> Unit,
    onSaveProgressPhoto: (ProgressPhotoEntry) -> Unit,
    onDeleteProgressPhoto: (String) -> Unit,
    onSaveJournal: (JournalEntry) -> Unit,
    onDeleteJournal: (String) -> Unit,
    onSaveGymPass: (GymPassEntry) -> Unit,
    onDeleteGymPass: (String) -> Unit,
    onSetEffortScale: (EffortScale) -> Unit,
    onSetDeloadPercent: (Int) -> Unit,
    onSetVoiceCoach: (Boolean) -> Unit,
    onSetRestSoundUri: (String?) -> Unit,
    onAddFood: (String, MealSlot, Int, Double, Double, Double) -> Unit,
    onDeleteFood: (String) -> Unit,
    onAddWater: (Int) -> Unit,
    onSaveSupplement: (SupplementDef) -> Unit,
    onToggleSupplement: (SupplementDef) -> Unit,
    onDeleteSupplement: (String) -> Unit,
    onSetFastingStart: (Long?) -> Unit,
    onParseMealText: (String, MealSlot) -> Unit,
    onBuildBackup: suspend () -> FullBackupBundle,
    onRestoreZip: (Uri) -> Unit,
    onImportSessions: (List<GymSessionRecord>) -> Unit,
    onImportGpxRoute: (String, List<RoutePoint>) -> Unit,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit,
    equipmentPlace: com.qorehealth.core.domain.model.EquipmentPlace = com.qorehealth.core.domain.model.EquipmentPlace.ALL,
    activeGoal: com.qorehealth.core.domain.usecase.BodyTrainingGoal? = null
) {
    when (activeTool) {
        WorkoutToolDest.PROGRAMS -> ProgramTemplatesModal(
            exercises = exercises,
            initialPlaceFilter = equipmentPlace,
            activeGoal = activeGoal,
            onImport = { tpl ->
                onImportProgram(tpl)
                onDismiss()
            },
            onDismiss = onDismiss
        )
        WorkoutToolDest.CALCULATORS -> CalculatorsModal(
            unit = weightUnit,
            activePlace = activePlace,
            bodyMeasures = bodyMeasures,
            gymSessions = gymSessions,
            savedHeightCm = calcHeightCm,
            savedAge = calcAge,
            savedIsMale = calcIsMale,
            onSaveProfile = onSaveCalcProfile,
            onDismiss = onDismiss
        )
        WorkoutToolDest.PLACES -> CustomPlacesModal(
            places = customPlaces,
            activePlaceId = activePlaceId,
            onSetActive = onSetActivePlaceId,
            onSave = onSavePlace,
            onDelete = onDeletePlace,
            onDismiss = onDismiss
        )
        WorkoutToolDest.CIRCUITS -> CircuitsModal(
            circuits = circuits,
            onSave = onSaveCircuit,
            onDelete = onDeleteCircuit,
            onDismiss = onDismiss
        )
        WorkoutToolDest.RECOVERY -> RecoveryModal(
            history = recoverySessions,
            onComplete = onSaveRecovery,
            onDismiss = onDismiss
        )
        WorkoutToolDest.MEASURES -> BodyMeasuresModal(
            entries = bodyMeasures,
            onSave = onSaveBodyMeasure,
            onDelete = onDeleteBodyMeasure,
            onDismiss = onDismiss
        )
        WorkoutToolDest.PHOTOS -> ProgressPhotosModal(
            photos = progressPhotos,
            onSave = onSaveProgressPhoto,
            onDelete = onDeleteProgressPhoto,
            onDismiss = onDismiss
        )
        WorkoutToolDest.JOURNAL -> JournalModal(
            entries = journalEntries,
            onSave = onSaveJournal,
            onDelete = onDeleteJournal,
            onDismiss = onDismiss
        )
        WorkoutToolDest.AWARDS -> AwardsRecapModal(
            todayDate = todayDate,
            unit = weightUnit,
            gymSessions = gymSessions,
            exercises = exercises,
            streakDays = GymAwardsEngine.computeRestDayAwareStreak(gymSessions, todayDate, plannedRestDays),
            bodyCount = bodyMeasures.size,
            recoveryCount = recoverySessions.size,
            journalCount = journalEntries.size,
            onDismiss = onDismiss
        )
        WorkoutToolDest.BACKUP -> BackupImportModal(
            workoutDetails = workoutDetails,
            onBuildBackup = onBuildBackup,
            onRestoreZip = onRestoreZip,
            onImportSessions = onImportSessions,
            onImportGpxRoute = onImportGpxRoute,
            onShowToast = onShowToast,
            onDismiss = onDismiss
        )
        WorkoutToolDest.SETTINGS -> ProWorkoutPrefsModal(
            effortScale = effortScale,
            deloadPercent = deloadPercent,
            voiceCoachEnabled = voiceCoachEnabled,
            restSoundUri = restSoundUri,
            onSetEffortScale = onSetEffortScale,
            onSetDeloadPercent = onSetDeloadPercent,
            onSetVoiceCoach = onSetVoiceCoach,
            onSetRestSoundUri = onSetRestSoundUri,
            onDismiss = onDismiss
        )
        WorkoutToolDest.NUTRITION -> NutritionModal(
            logs = foodLogs,
            waterMl = waterMl,
            supplements = supplements,
            fastingStartMs = fastingStartMs,
            onAddFood = onAddFood,
            onDeleteFood = onDeleteFood,
            onAddWater = onAddWater,
            onSaveSupplement = onSaveSupplement,
            onToggleSupplement = onToggleSupplement,
            onDeleteSupplement = onDeleteSupplement,
            onSetFastingStart = onSetFastingStart,
            onParseMealText = onParseMealText,
            onDismiss = onDismiss
        )
        null -> Unit
    }
}
