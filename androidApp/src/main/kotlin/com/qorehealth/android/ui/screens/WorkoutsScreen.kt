package com.qorehealth.android.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch
import com.qorehealth.android.data.BackupZipHelper
import com.qorehealth.android.ui.components.ExerciseArtCanvas
import com.qorehealth.android.ui.components.exerciseEquipmentIcon
import com.qorehealth.android.ui.components.QoreModalBottomSheet
import com.qorehealth.core.domain.model.BodyMeasureEntry
import com.qorehealth.core.domain.model.BodyMeasureKey
import com.qorehealth.core.domain.model.CircuitDef
import com.qorehealth.core.domain.model.CustomPlace
import com.qorehealth.core.domain.model.EffortScale
import com.qorehealth.core.domain.model.ExerciseHistoryPoint
import com.qorehealth.core.domain.model.ExerciseNoteMedia
import com.qorehealth.core.domain.model.FullBackupBundle
import com.qorehealth.core.domain.model.GymPassEntry
import com.qorehealth.core.domain.model.JournalEntry
import com.qorehealth.core.domain.model.MealSlot
import com.qorehealth.core.domain.model.NutritionFoodLog
import com.qorehealth.core.domain.model.ProgramTemplate
import com.qorehealth.core.domain.model.ProgressPhotoEntry
import com.qorehealth.core.domain.model.RecoverySessionRecord
import com.qorehealth.core.domain.model.RoutePoint
import com.qorehealth.core.domain.model.SupplementDef
import com.qorehealth.core.domain.usecase.GymAwardsEngine
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qorehealth.android.ui.FormatUtils
import com.qorehealth.android.ui.components.EmptyStateCard
import com.qorehealth.android.ui.components.MuscleMapCanvas
import com.qorehealth.android.ui.components.QoreCard
import com.qorehealth.android.ui.components.QoreMotion
import com.qorehealth.android.ui.components.ScallopCookieShape
import com.qorehealth.android.ui.components.StrengthCurveCanvas
import com.qorehealth.android.ui.components.WorkoutDetailSheet
import com.qorehealth.android.ui.components.workoutCategoryIconByName
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.EquipmentPlace
import com.qorehealth.core.domain.model.EquipmentType
import com.qorehealth.core.domain.model.ExerciseDef
import com.qorehealth.core.domain.model.GymSessionRecord
import com.qorehealth.core.domain.model.MuscleGroup
import com.qorehealth.core.domain.model.RoutineDef
import com.qorehealth.core.domain.model.RoutineExerciseTarget
import com.qorehealth.core.domain.model.TrainingScheduleMode
import com.qorehealth.core.domain.model.WeeklyPlanDay
import com.qorehealth.core.domain.model.WeightUnit
import com.qorehealth.core.domain.model.WorkoutCategory
import com.qorehealth.core.domain.model.WorkoutDetail
import com.qorehealth.core.domain.model.WorkoutGoal
import com.qorehealth.core.domain.model.WorkoutSession
import com.qorehealth.core.domain.usecase.BodyCompositionInput
import com.qorehealth.core.domain.usecase.BodyCompositionMath
import com.qorehealth.core.domain.usecase.BodyTrainingGoal
import com.qorehealth.core.domain.usecase.BodyWorkoutRecommendation
import com.qorehealth.core.domain.usecase.GymMath
import com.qorehealth.core.domain.usecase.GymProgramsCatalog
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WorkoutsScreen(
    todayDate: LocalDate,
    weightUnit: WeightUnit,
    equipmentPlace: EquipmentPlace,
    scheduleMode: TrainingScheduleMode,
    exercises: List<ExerciseDef>,
    favouriteIds: Set<String>,
    routines: List<RoutineDef>,
    weeklyPlan: List<WeeklyPlanDay>,
    gymSessions: List<GymSessionRecord>,
    allWorkouts: List<WorkoutSession>,
    workoutDetails: Map<String, WorkoutDetail>,
    hasStepSensor: Boolean,
    hasLocationPermission: Boolean,
    hasActivityPermission: Boolean,
    bottomContentPadding: Dp = 112.dp,
    onSetWeightUnit: (WeightUnit) -> Unit,
    onSetEquipmentPlace: (EquipmentPlace) -> Unit,
    onSetScheduleMode: (TrainingScheduleMode) -> Unit,
    onStartRoutine: (RoutineDef) -> Unit,
    onStartMuscleFocus: (Set<MuscleGroup>) -> Unit,
    onStartEmptyStrength: () -> Unit,
    onStartCardio: (
        category: WorkoutCategory,
        goal: WorkoutGoal,
        trackGps: Boolean,
        trackSteps: Boolean,
        useCountdown: Boolean
    ) -> Unit,
    onOpenActivity: () -> Unit,
    onOpenTools: () -> Unit = {},
    onToggleFavourite: (String, Boolean) -> Unit,
    onAddCustomExercise: (name: String, primary: MuscleGroup, equipment: EquipmentType, cue: String) -> Unit,
    onSaveRoutine: (RoutineDef) -> Unit,
    onDeleteRoutine: (String) -> Unit,
    onDeleteGymSession: (String) -> Unit = {},
    onSetWeeklyPlanDay: (DayOfWeek, String?) -> Unit,
    // Expanded GymMane-inspired feature set (all clean-room M3 Expressive)
    customPlaces: List<CustomPlace> = emptyList(),
    activePlaceId: String? = null,
    noteMediaMap: Map<String, ExerciseNoteMedia> = emptyMap(),
    circuits: List<CircuitDef> = emptyList(),
    recoverySessions: List<RecoverySessionRecord> = emptyList(),
    bodyMeasures: List<BodyMeasureEntry> = emptyList(),
    progressPhotos: List<ProgressPhotoEntry> = emptyList(),
    journalEntries: List<JournalEntry> = emptyList(),
    gymPasses: List<GymPassEntry> = emptyList(),
    foodLogs: List<NutritionFoodLog> = emptyList(),
    waterMl: Int = 0,
    supplements: List<SupplementDef> = emptyList(),
    effortScale: EffortScale = EffortScale.RPE,
    deloadPercent: Int = 0,
    voiceCoachEnabled: Boolean = false,
    restSoundUri: String? = null,
    nutritionEnabled: Boolean = false,
    fastingStartMs: Long? = null,
    calcHeightCm: Int = 175,
    calcAge: Int = 26,
    calcIsMale: Boolean = true,
    targetWeightKg: Double? = null,
    trainingGoalOverride: BodyTrainingGoal? = null,
    onSetTrainingGoalOverride: (BodyTrainingGoal?) -> Unit = {},
    onOpenBodyComposition: () -> Unit = {},
    onSaveCalcProfile: (heightCm: Int, age: Int, isMale: Boolean) -> Unit = { _, _, _ -> },
    onImportProgram: (ProgramTemplate) -> Unit = {},
    onSetActivePlaceId: (String?) -> Unit = {},
    onSavePlace: (CustomPlace) -> Unit = {},
    onDeletePlace: (String) -> Unit = {},
    onSaveNoteMedia: (ExerciseNoteMedia) -> Unit = {},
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
    onRestoreZip: (android.net.Uri) -> Unit = {},
    onImportSessions: (List<GymSessionRecord>) -> Unit = {},
    onImportGpxRoute: (String, List<RoutePoint>) -> Unit = { _, _ -> },
    onShowToast: (String) -> Unit = {}
) {
    val colors = QoreTheme.colors
    var selectedTab by remember { mutableIntStateOf(0) } // 0 Train, 1 Routines, 2 Exercises, 3 History
    var activeTool by remember { mutableStateOf<WorkoutToolDest?>(null) }
    val activePlace = remember(customPlaces, activePlaceId) { customPlaces.firstOrNull { it.id == activePlaceId } }
    val plannedRestDays = remember(weeklyPlan) {
        GymMath.orderedWeekDays.filter { day -> weeklyPlan.firstOrNull { it.dayOfWeek == day }?.routineId == null }.toSet()
    }
    var selectedMuscles by remember { mutableStateOf(emptySet<MuscleGroup>()) }
    var showHeatMap by remember { mutableStateOf(false) }
    var showCardioSheet by remember { mutableStateOf(false) }
    var editingRoutine by remember { mutableStateOf<RoutineDef?>(null) }
    var pendingDeleteRoutine by remember { mutableStateOf<RoutineDef?>(null) }
    var pendingDeleteSession by remember { mutableStateOf<GymSessionRecord?>(null) }
    var showNewRoutineSheet by remember { mutableStateOf(false) }
    var showCustomExerciseSheet by remember { mutableStateOf(false) }
    var planDayPicker by remember { mutableStateOf<DayOfWeek?>(null) }
    var inspectedExercise by remember { mutableStateOf<ExerciseDef?>(null) }
    var inspectedGymSession by remember { mutableStateOf<GymSessionRecord?>(null) }
    var inspectedCardioWorkout by remember { mutableStateOf<WorkoutSession?>(null) }

    val progress = remember(gymSessions, todayDate) {
        GymMath.computeGymProgressStats(gymSessions, todayDate)
    }
    val muscleLoad7d = remember(gymSessions, todayDate) {
        GymMath.computeMuscleSetLoadLast7Days(gymSessions, todayDate)
    }
    val planMap = remember(weeklyPlan) { weeklyPlan.associateBy { it.dayOfWeek } }
    val exerciseMap = remember(exercises) { exercises.associateBy { it.id } }
    val todayRoutine = remember(scheduleMode, planMap, todayDate, routines, gymSessions) {
        if (scheduleMode == TrainingScheduleMode.ROTATION) {
            GymMath.resolveNextRotationRoutine(routines, gymSessions)
        } else {
            val id = planMap[todayDate.dayOfWeek]?.routineId
            routines.firstOrNull { it.id == id }
        }
    }
    val bodyRecommendation = remember(
        bodyMeasures,
        calcHeightCm,
        calcAge,
        calcIsMale,
        targetWeightKg,
        trainingGoalOverride,
        routines,
        exercises,
        equipmentPlace,
        todayRoutine
    ) {
        val latestWeightEntry = bodyMeasures
            .filter { it.key == BodyMeasureKey.WEIGHT }
            .maxByOrNull { it.dateEpochMs }
        val report = latestWeightEntry?.let { entry ->
            val imp = BodyCompositionMath.parseImpedanceFromNote(entry.note)
            val latestBf = bodyMeasures
                .filter { it.key == BodyMeasureKey.BODY_FAT && !BodyCompositionMath.isDerivedBodyFatNote(it.note) }
                .maxByOrNull { it.dateEpochMs }?.value
            BodyCompositionMath.calculate(
                BodyCompositionInput(
                    weightKg = entry.value,
                    heightCm = calcHeightCm.toDouble(),
                    ageYears = calcAge,
                    isMale = calcIsMale,
                    impedanceOhm = imp,
                    knownBodyFatPercent = if (imp == null) latestBf else null,
                    targetWeightKg = targetWeightKg
                )
            )
        }
        when {
            report != null -> BodyCompositionMath.recommendWorkout(
                report = report,
                routines = routines,
                exercises = exercises,
                equipmentPlace = equipmentPlace,
                todayRoutine = todayRoutine,
                goalOverride = trainingGoalOverride
            )
            trainingGoalOverride != null -> BodyCompositionMath.recommendForGoalOnly(
                goal = trainingGoalOverride,
                routines = routines,
                exercises = exercises,
                equipmentPlace = equipmentPlace,
                todayRoutine = todayRoutine
            )
            else -> null
        }
    }
    val doableTodayRoutine = remember(todayRoutine, bodyRecommendation, routines, exerciseMap, equipmentPlace) {
        val scheduledDoable = todayRoutine?.takeIf {
            BodyCompositionMath.isRoutineDoable(it, exerciseMap, equipmentPlace)
        }
        when {
            scheduledDoable != null && (bodyRecommendation == null ||
                BodyCompositionMath.routineMatchesGoal(scheduledDoable, bodyRecommendation.goal, exerciseMap)) -> scheduledDoable
            bodyRecommendation?.recommendedRoutineId != null -> routines.firstOrNull { it.id == bodyRecommendation.recommendedRoutineId }
            else -> scheduledDoable
        }
    }
    val doablePrograms = remember(bodyRecommendation, equipmentPlace, exercises) {
        val goal = bodyRecommendation?.goal
        val list = if (goal != null) {
            BodyCompositionMath.recommendPrograms(goal, equipmentPlace, exercises)
        } else {
            GymProgramsCatalog.templates.filter { BodyCompositionMath.isProgramDoable(it, exerciseMap, equipmentPlace) }
        }
        list.take(3)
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
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + kg/lb toggle + streak chip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Workouts", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (progress.streakDays >= 2) {
                        Surface(shape = ExpressiveShapes.Pill, color = colors.cardTintedMint) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = colors.onCardMint, modifier = Modifier.size(14.dp))
                                Text("${progress.streakDays}d", style = MaterialTheme.typography.labelMedium, color = colors.onCardMint)
                            }
                        }
                    }
                    Surface(
                        onClick = {
                            onSetWeightUnit(if (weightUnit == WeightUnit.KG) WeightUnit.LB else WeightUnit.KG)
                        },
                        shape = ExpressiveShapes.Pill,
                        color = colors.surfaceContainer
                    ) {
                        Text(
                            text = weightUnit.label.uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.accentPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Expressive 4-way pill switcher
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Train", "Routines", "Exercises", "History").forEachIndexed { idx, label ->
                    val active = selectedTab == idx
                    Surface(
                        onClick = { selectedTab = idx },
                        shape = ExpressiveShapes.Pill,
                        color = if (active) colors.accentPrimary else colors.surfaceContainer,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (active) colors.onAccentPrimary else colors.textPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        item {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = { fadeIn(QoreMotion.effectsEnter()) togetherWith fadeOut(QoreMotion.effectsDefault(110)) },
                label = "workoutsSubTab"
            ) { tab ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (tab) {
                        0 -> TrainTabContent(
                            todayDate = todayDate,
                            weightUnit = weightUnit,
                            equipmentPlace = equipmentPlace,
                            goalOverride = trainingGoalOverride,
                            onSelectGoal = onSetTrainingGoalOverride,
                            scheduleMode = scheduleMode,
                            todayRoutine = doableTodayRoutine,
                            scheduledWasFilteredOut = todayRoutine != null && doableTodayRoutine?.id != todayRoutine.id,
                            progress = progress,
                            planMap = planMap,
                            muscleLoad7d = muscleLoad7d,
                            showHeatMap = showHeatMap,
                            selectedMuscles = selectedMuscles,
                            onSelectPlace = onSetEquipmentPlace,
                            onToggleHeatMap = { showHeatMap = it },
                            onToggleMuscle = { m ->
                                selectedMuscles = if (m in selectedMuscles) selectedMuscles - m else selectedMuscles + m
                            },
                            onStartRoutine = onStartRoutine,
                            onStartMuscleFocus = { onStartMuscleFocus(selectedMuscles) },
                            onStartSuggestedMuscles = onStartMuscleFocus,
                            onStartEmptyStrength = onStartEmptyStrength,
                            onStartWarmup = {
                                onStartCardio(WorkoutCategory.YOGA, WorkoutGoal.Time(10), false, false, false)
                            },
                            onStartRecommendedCardio = { category, minutes ->
                                onStartCardio(category, WorkoutGoal.Time(minutes), category.isOutdoor, category.isOutdoor, false)
                            },
                            onOpenCardio = { showCardioSheet = true },
                            bodyRecommendation = bodyRecommendation,
                            routines = routines,
                            doablePrograms = doablePrograms,
                            onImportProgram = onImportProgram,
                            onOpenBodyComposition = onOpenBodyComposition,
                            toolSubtitles = toolSubtitles,
                            onOpenTool = { activeTool = it },
                            onOpenAllTools = onOpenTools
                        )
                        1 -> RoutinesTabContent(
                            routines = routines,
                            exerciseMap = exerciseMap,
                            equipmentPlace = equipmentPlace,
                            activeGoal = trainingGoalOverride ?: bodyRecommendation?.goal,
                            planMap = planMap,
                            scheduleMode = scheduleMode,
                            onSetScheduleMode = onSetScheduleMode,
                            onTapDay = { planDayPicker = it },
                            onStartRoutine = onStartRoutine,
                            onEditRoutine = { editingRoutine = it },
                            onDeleteRoutine = { id ->
                                pendingDeleteRoutine = routines.firstOrNull { it.id == id }
                            },
                            onNewRoutine = { showNewRoutineSheet = true },
                            onOpenPrograms = { activeTool = WorkoutToolDest.PROGRAMS }
                        )
                        2 -> ExercisesTabContent(
                            exercises = exercises,
                            equipmentPlace = equipmentPlace,
                            favouriteIds = favouriteIds,
                            onSelectPlace = onSetEquipmentPlace,
                            onToggleFavourite = onToggleFavourite,
                            onInspect = { inspectedExercise = it },
                            onAddCustom = { showCustomExerciseSheet = true }
                        )
                        else -> HistoryTabContent(
                            todayDate = todayDate,
                            weightUnit = weightUnit,
                            progress = progress,
                            gymSessions = gymSessions,
                            allWorkouts = allWorkouts,
                            onInspectGym = { inspectedGymSession = it },
                            onInspectCardio = { inspectedCardioWorkout = it }
                        )
                    }
                }
            }
        }
    }

    if (showCardioSheet) {
        WorkoutSetupSheet(
            hasStepSensor = hasStepSensor,
            hasLocationPermission = hasLocationPermission,
            hasActivityPermission = hasActivityPermission,
            onStart = { cat, goal, gps, steps, countdown ->
                showCardioSheet = false
                onStartCardio(cat, goal, gps, steps, countdown)
            },
            onOpenManualLog = {
                showCardioSheet = false
                onOpenActivity()
            },
            onDismiss = { showCardioSheet = false }
        )
    }

    if (showNewRoutineSheet || editingRoutine != null) {
        RoutineEditorModal(
            existing = editingRoutine,
            exercises = exercises,
            onSave = { routine ->
                onSaveRoutine(routine)
                showNewRoutineSheet = false
                editingRoutine = null
            },
            onDismiss = {
                showNewRoutineSheet = false
                editingRoutine = null
            }
        )
    }

    if (showCustomExerciseSheet) {
        NewCustomExerciseModal(
            onSave = { name, muscle, equip, cue ->
                onAddCustomExercise(name, muscle, equip, cue)
                showCustomExerciseSheet = false
            },
            onDismiss = { showCustomExerciseSheet = false }
        )
    }

    planDayPicker?.let { day ->
        QoreModalBottomSheet(
            onDismissRequest = { planDayPicker = null },
            containerColor = colors.surfaceLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = day.name.lowercase().replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary
                )
                Surface(
                    onClick = {
                        onSetWeeklyPlanDay(day, null)
                        planDayPicker = null
                    },
                    shape = RoundedCornerShape(18.dp),
                    color = colors.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Rest day",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                    )
                }
                routines.forEach { routine ->
                    Surface(
                        onClick = {
                            onSetWeeklyPlanDay(day, routine.id)
                            planDayPicker = null
                        },
                        shape = RoundedCornerShape(18.dp),
                        color = if (planMap[day]?.routineId == routine.id) colors.cardTintedLavender else colors.card,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(routine.name, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            Text("${routine.exercises.size} exercises", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    inspectedExercise?.let { ex ->
        val stats = remember(ex.id, gymSessions, weightUnit) { GymMath.computeExerciseStats(ex.id, gymSessions, weightUnit) }
        val points = remember(ex.id, gymSessions, weightUnit) { GymMath.computeExerciseHistoryPoints(ex.id, gymSessions, weightUnit) }
        val nextHint = remember(ex.id, gymSessions, weightUnit) { GymMath.suggestNextProgression(ex.id, gymSessions, weightUnit) }
        val repPrs = remember(ex.id, gymSessions) { GymAwardsEngine.computeRepRangePrs(ex.id, gymSessions) }
        val existingNote = noteMediaMap[ex.id]
        var noteDraft by remember(ex.id, existingNote?.note) { mutableStateOf(existingNote?.note.orEmpty()) }
        val exContext = LocalContext.current
        val exScope = rememberCoroutineScope()
        val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                exScope.launch {
                    val saved = BackupZipHelper.copyMediaToAppStorage(exContext, uri, "exercises")
                    if (saved != null) {
                        onSaveNoteMedia(ExerciseNoteMedia(ex.id, noteDraft, saved, exContext.contentResolver.getType(uri)))
                    }
                }
            }
        }
        val isFav = ex.id in favouriteIds
        val latestBwKg = remember(bodyMeasures) {
            bodyMeasures.filter { it.key == BodyMeasureKey.WEIGHT && it.value > 0.0 }
                .maxByOrNull { it.dateEpochMs }?.value
        }
        QoreModalBottomSheet(
            onDismissRequest = { inspectedExercise = null },
            containerColor = colors.surfaceLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ex.name, style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                        Text(
                            listOfNotNull(
                                ex.primaryMuscle.displayName,
                                ex.equipment.displayName,
                                ex.level.takeIf { it.isNotBlank() }
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accentPrimary
                        )
                    }
                    IconButton(onClick = { onToggleFavourite(ex.id, !isFav) }) {
                        Icon(
                            imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = "Favourite",
                            tint = if (isFav) colors.calorieAccent else colors.textSecondary
                        )
                    }
                }

                ExerciseArtCanvas(
                    exerciseName = ex.name,
                    contentPadding = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                )

                if (repPrs.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        repPrs.forEach { pr ->
                            Surface(shape = ExpressiveShapes.Pill, color = colors.cardTintedAmber) {
                                Text(
                                    "${pr.label}: ${GymMath.formatWeightWithUnit(pr.weightKg, weightUnit)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onCardAmber,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                QoreCard(containerColor = colors.card, shape = RoundedCornerShape(20.dp), contentPadding = 12.dp) {
                    Text("Personal note & form media", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = noteDraft,
                        onValueChange = { noteDraft = it },
                        placeholder = { Text("Pin height, cue, or setup note") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = { mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                            shape = ExpressiveShapes.Pill,
                            color = colors.surfaceContainer
                        ) {
                            Text(
                                if (existingNote?.mediaPath != null) "Replace media" else "Attach media",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                        Surface(
                            onClick = { onSaveNoteMedia(ExerciseNoteMedia(ex.id, noteDraft, existingNote?.mediaPath, existingNote?.mediaMimeType)) },
                            shape = ExpressiveShapes.Pill,
                            color = colors.accentPrimary
                        ) {
                            Text("Save note", style = MaterialTheme.typography.labelMedium, color = colors.onAccentPrimary, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                        }
                    }
                    existingNote?.takeIf { !it.mediaPath.isNullOrBlank() }?.let { media ->
                        Spacer(Modifier.height(10.dp))
                        AttachedFormMediaPreview(noteMedia = media)
                    }
                }

                nextHint?.let { hint ->
                    Surface(shape = RoundedCornerShape(18.dp), color = colors.cardTintedMint, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("NEXT TARGET", style = MaterialTheme.typography.labelSmall, color = colors.onCardMint.copy(alpha = 0.72f))
                            Text(hint.headline, style = MaterialTheme.typography.titleMedium, color = colors.onCardMint)
                            Text(hint.detail, style = MaterialTheme.typography.bodySmall, color = colors.onCardMint.copy(alpha = 0.85f))
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MiniStatTile(
                        label = "Best weight",
                        value = stats.bestWeightKg?.let { GymMath.formatWeightWithUnit(it, weightUnit) } ?: "–",
                        bg = colors.cardTintedLavender,
                        fg = colors.onCardLavender,
                        modifier = Modifier.weight(1f)
                    )
                    MiniStatTile(
                        label = "Est. 1RM",
                        value = stats.bestEstimated1RmKg?.let { GymMath.formatWeightWithUnit(it, weightUnit) } ?: "–",
                        bg = colors.cardTintedMint,
                        fg = colors.onCardMint,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MiniStatTile(
                        label = "Sessions",
                        value = stats.sessionCount.toString(),
                        bg = colors.cardTintedSky,
                        fg = colors.onCardSky,
                        modifier = Modifier.weight(1f)
                    )
                    MiniStatTile(
                        label = "Total volume",
                        value = if (stats.totalVolumeKg > 0) GymMath.formatVolumeShort(stats.totalVolumeKg, weightUnit) else "–",
                        bg = colors.cardTintedAmber,
                        fg = colors.onCardAmber,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (points.size >= 2) {
                    StrengthCurveCanvas(points = points, unit = weightUnit)
                }

                if (latestBwKg != null && points.isNotEmpty()) {
                    StrengthToBwRatioCard(points = points, bodyweightKg = latestBwKg)
                }

                val stepsList = if (ex.instructions.isNotEmpty()) ex.instructions else listOfNotNull(ex.cue.takeIf { it.isNotBlank() })
                if (stepsList.isNotEmpty()) {
                    QoreCard(containerColor = colors.surfaceContainer, shape = RoundedCornerShape(22.dp), contentPadding = 14.dp) {
                        Text("How to perform", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                        Spacer(Modifier.height(6.dp))
                        stepsList.forEachIndexed { idx, step ->
                            Text(
                                text = if (stepsList.size > 1) "${idx + 1}. $step" else step,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(vertical = 3.dp)
                            )
                        }
                    }
                }

                if (points.isNotEmpty()) {
                    Text("History", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                    points.reversed().take(12).forEach { pt ->
                        val date = Instant.fromEpochMilliseconds(pt.epochMs)
                            .toLocalDateTime(TimeZone.currentSystemDefault()).date
                        Surface(shape = RoundedCornerShape(16.dp), color = colors.card, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(FormatUtils.shortDate(date), style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                                    Text(pt.summary, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                }
                                Text(
                                    GymMath.formatVolumeShort(pt.volumeKg, weightUnit),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = colors.accentPrimary
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    inspectedGymSession?.let { rec ->
        val shareContext = LocalContext.current
        QoreModalBottomSheet(
            onDismissRequest = { inspectedGymSession = null },
            containerColor = colors.surfaceLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rec.title, style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                        Text(
                            "${rec.durationMinutes} min · ${GymMath.formatSetCount(rec.totalSets)} · ${GymMath.formatVolumeShort(rec.totalVolumeKg, weightUnit)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accentPrimary
                        )
                    }
                    IconButton(onClick = { shareWorkoutCardPng(shareContext, rec, weightUnit) }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share workout sticker", tint = colors.accentPrimary)
                    }
                }
                rec.entries.forEach { entry ->
                    QoreCard(containerColor = colors.card, shape = RoundedCornerShape(20.dp), contentPadding = 14.dp) {
                        Text(entry.exerciseName, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                        Spacer(Modifier.height(6.dp))
                        entry.sets.filter { it.completed }.forEach { set ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Set ${set.setNumber} (${set.type.shortLabel})" + (set.rpe?.let { " · RPE $it" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                                Text(
                                    "${GymMath.formatWeightWithUnit(set.weightKg, weightUnit)} × ${set.reps}" + if (set.isPr) " · PR" else "",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = if (set.isPr) colors.accentPrimary else colors.textPrimary
                                )
                            }
                        }
                    }
                }
                if (rec.notes.isNotBlank()) {
                    Text(rec.notes, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                }
                TextButton(
                    onClick = { pendingDeleteSession = rec },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Delete session", color = colors.heartAccent)
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    pendingDeleteRoutine?.let { routine ->
        AlertDialog(
            onDismissRequest = { pendingDeleteRoutine = null },
            containerColor = colors.surfaceLow,
            title = { Text("Delete routine?", color = colors.textPrimary) },
            text = {
                Text(
                    "Removes \"${routine.name}\" and clears it from your weekly plan. Past workout history stays saved.",
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteRoutine(routine.id)
                        pendingDeleteRoutine = null
                    },
                    shape = ExpressiveShapes.Pill,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.heartAccent)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteRoutine = null }) { Text("Cancel", color = colors.textPrimary) }
            }
        )
    }

    pendingDeleteSession?.let { rec ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSession = null },
            containerColor = colors.surfaceLow,
            title = { Text("Delete session?", color = colors.textPrimary) },
            text = {
                Text(
                    "Permanently removes \"${rec.title}\" from your workout history.",
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteGymSession(rec.workoutId)
                        pendingDeleteSession = null
                        inspectedGymSession = null
                    },
                    shape = ExpressiveShapes.Pill,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.heartAccent)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSession = null }) { Text("Cancel", color = colors.textPrimary) }
            }
        )
    }

    inspectedCardioWorkout?.let { workout ->
        WorkoutDetailSheet(
            workout = workout,
            detail = workoutDetails[workout.id],
            onDismiss = { inspectedCardioWorkout = null }
        )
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
        onDismiss = { activeTool = null },
        equipmentPlace = equipmentPlace,
        activeGoal = trainingGoalOverride ?: bodyRecommendation?.goal
    )
}

@Composable
private fun BodyGoalWorkoutCard(
    recommendation: BodyWorkoutRecommendation?,
    equipmentPlace: EquipmentPlace,
    weightUnit: WeightUnit,
    matchedRoutine: RoutineDef?,
    doablePrograms: List<ProgramTemplate>,
    onImportProgram: (ProgramTemplate) -> Unit,
    onStartCardio: (WorkoutCategory, Int) -> Unit,
    onStartRoutine: (RoutineDef) -> Unit,
    onStartSuggestedMuscles: (Set<MuscleGroup>) -> Unit,
    onOpenBodyComposition: () -> Unit
) {
    val colors = QoreTheme.colors
    if (recommendation == null) {
        Surface(
            onClick = onOpenBodyComposition,
            shape = RoundedCornerShape(24.dp),
            color = colors.card,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Auto-match to your body",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Pick a goal above or add your weight.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                Surface(shape = ExpressiveShapes.Pill, color = colors.cardTintedLavender) {
                    Text(
                        text = "Body",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.accentPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
        return
    }

    val (badgeBg, badgeFg) = when (recommendation.goal) {
        BodyTrainingGoal.FAT_LOSS -> colors.cardTintedRose to colors.heartAccent
        BodyTrainingGoal.MUSCLE_GAIN -> colors.cardTintedLavender to colors.accentPrimary
        BodyTrainingGoal.RECOMP -> colors.cardTintedSky to colors.distanceAccent
        BodyTrainingGoal.MAINTAIN -> colors.cardTintedMint to colors.positiveGreen
    }
    val hasWeights = recommendation.currentWeightKg > 0.0 && recommendation.targetWeightKg > 0.0

    QoreCard(containerColor = colors.card, shape = RoundedCornerShape(26.dp), contentPadding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(shape = ExpressiveShapes.Pill, color = badgeBg) {
                        Text(
                            text = if (recommendation.isManualGoal) recommendation.goal.label else "${recommendation.goal.label} · Auto",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                    if (hasWeights) {
                        Text(
                            text = "${formatBodyWeight(recommendation.currentWeightKg, weightUnit)} → ${formatBodyWeight(recommendation.targetWeightKg, weightUnit)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colors.textSecondary
                        )
                    }
                }
                Surface(
                    onClick = onOpenBodyComposition,
                    shape = ExpressiveShapes.Pill,
                    color = colors.surfaceContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text("Body", style = MaterialTheme.typography.labelSmall, color = colors.accentPrimary)
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Open body composition", tint = colors.accentPrimary, modifier = Modifier.size(14.dp))
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = recommendation.headline,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                Text(
                    text = recommendation.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onStartCardio(recommendation.recommendedCardioCategory, recommendation.recommendedCardioMinutes) },
                    shape = ExpressiveShapes.Pill,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.DirectionsRun, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "${recommendation.recommendedCardioMinutes}m ${recommendation.recommendedCardioCategory.displayName.lowercase()}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }
                Surface(
                    onClick = {
                        if (matchedRoutine != null) onStartRoutine(matchedRoutine)
                        else onStartSuggestedMuscles(recommendation.suggestedMuscles)
                    },
                    shape = ExpressiveShapes.Pill,
                    color = colors.cardTintedLavender,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.FitnessCenter, contentDescription = null, tint = colors.onCardLavender, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = matchedRoutine?.name ?: "${equipmentPlace.label} lifts",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.onCardLavender,
                            maxLines = 1
                        )
                    }
                }
            }

            if (matchedRoutine == null && doablePrograms.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(doablePrograms, key = { it.id }) { tpl ->
                        Surface(
                            onClick = { onImportProgram(tpl) },
                            shape = ExpressiveShapes.Pill,
                            color = colors.surfaceContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.accentPrimary, modifier = Modifier.size(14.dp))
                                Text(
                                    text = tpl.name,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = colors.textPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatBodyWeight(kg: Double, unit: WeightUnit): String =
    if (unit == WeightUnit.LB) "${"%.1f".format(Locale.US, kg * 2.20462)} lb"
    else "${"%.1f".format(Locale.US, kg)} kg"

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrainTabContent(
    todayDate: LocalDate,
    weightUnit: WeightUnit,
    equipmentPlace: EquipmentPlace,
    goalOverride: BodyTrainingGoal?,
    onSelectGoal: (BodyTrainingGoal?) -> Unit,
    scheduleMode: TrainingScheduleMode,
    todayRoutine: RoutineDef?,
    scheduledWasFilteredOut: Boolean,
    progress: com.qorehealth.core.domain.model.GymProgressStats,
    planMap: Map<DayOfWeek, WeeklyPlanDay>,
    muscleLoad7d: Map<MuscleGroup, Int>,
    showHeatMap: Boolean,
    selectedMuscles: Set<MuscleGroup>,
    onSelectPlace: (EquipmentPlace) -> Unit,
    onToggleHeatMap: (Boolean) -> Unit,
    onToggleMuscle: (MuscleGroup) -> Unit,
    onStartRoutine: (RoutineDef) -> Unit,
    onStartMuscleFocus: () -> Unit,
    onStartSuggestedMuscles: (Set<MuscleGroup>) -> Unit,
    onStartEmptyStrength: () -> Unit,
    onStartWarmup: () -> Unit,
    onStartRecommendedCardio: (WorkoutCategory, Int) -> Unit,
    onOpenCardio: () -> Unit,
    bodyRecommendation: BodyWorkoutRecommendation?,
    routines: List<RoutineDef>,
    doablePrograms: List<ProgramTemplate>,
    onImportProgram: (ProgramTemplate) -> Unit,
    onOpenBodyComposition: () -> Unit,
    toolSubtitles: Map<WorkoutToolDest, String>,
    onOpenTool: (WorkoutToolDest) -> Unit,
    onOpenAllTools: () -> Unit
) {
    val colors = QoreTheme.colors

    // Equipment place selector ("Places" filter!)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(EquipmentPlace.entries) { place ->
            val selected = equipmentPlace == place
            Surface(
                onClick = { onSelectPlace(place) },
                shape = ExpressiveShapes.Pill,
                color = if (selected) colors.cardTintedLavender else colors.surfaceContainer
            ) {
                Text(
                    place.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (selected) colors.onCardLavender else colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }

    // Goal selector ("Auto" follows Body Composition & target weight)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            val selected = goalOverride == null
            Surface(
                onClick = { onSelectGoal(null) },
                shape = ExpressiveShapes.Pill,
                color = if (selected) colors.accentPrimary else colors.surfaceContainer
            ) {
                Text(
                    text = "Auto goal",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (selected) colors.onAccentPrimary else colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
        items(BodyTrainingGoal.entries) { goal ->
            val selected = goalOverride == goal
            Surface(
                onClick = { onSelectGoal(goal) },
                shape = ExpressiveShapes.Pill,
                color = if (selected) colors.accentPrimary else colors.surfaceContainer
            ) {
                Text(
                    text = goal.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (selected) colors.onAccentPrimary else colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }

    // Today's Routine hero card
    QoreCard(
        containerColor = colors.heroCardBg,
        shape = RoundedCornerShape(30.dp),
        contentPadding = 20.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = when {
                        todayRoutine != null && scheduledWasFilteredOut -> "${equipmentPlace.label.uppercase()} MATCH"
                        todayRoutine != null && bodyRecommendation?.recommendedRoutineId == todayRoutine.id && scheduleMode == TrainingScheduleMode.ROTATION ->
                            "NEXT IN ROTATION · MATCHES GOAL"
                        todayRoutine != null && bodyRecommendation?.recommendedRoutineId == todayRoutine.id ->
                            "TODAY'S PLAN · MATCHES GOAL"
                        todayRoutine != null && scheduleMode == TrainingScheduleMode.ROTATION -> "NEXT IN ROTATION"
                        todayRoutine != null -> "TODAY'S PLAN"
                        scheduledWasFilteredOut -> "${equipmentPlace.label.uppercase()} ONLY"
                        else -> "READY TO TRAIN"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.heroCardSubtle
                )
                Text(
                    text = todayRoutine?.name ?: if (scheduledWasFilteredOut) "${equipmentPlace.label} focus" else "Strength session",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.heroCardText
                )
                Text(
                    text = if (todayRoutine != null) {
                        "${todayRoutine.exercises.size} exercises · ${equipmentPlace.label}"
                    } else if (bodyRecommendation != null) {
                        "${bodyRecommendation.goal.label} · ${equipmentPlace.label} only"
                    } else {
                        "Pick muscles below or start fresh"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.heroCardSubtle
                )
            }
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(ScallopCookieShape(lobes = 9, depthFraction = 0.09f))
                    .background(colors.accentPrimary),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.FitnessCenter, contentDescription = null, tint = colors.onAccentPrimary, modifier = Modifier.size(26.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = {
                when {
                    todayRoutine != null -> onStartRoutine(todayRoutine)
                    bodyRecommendation != null -> onStartSuggestedMuscles(bodyRecommendation.suggestedMuscles)
                    else -> onStartEmptyStrength()
                }
            },
            shape = ExpressiveShapes.Pill,
            colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary, contentColor = colors.onAccentPrimary),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = when {
                    todayRoutine != null -> "Start ${todayRoutine.name}"
                    bodyRecommendation != null -> "Start ${equipmentPlace.label} focus"
                    else -> "Start empty session"
                },
                style = MaterialTheme.typography.titleSmall
            )
        }
    }

    // Body Composition & Target Weight linked workout suggestion card
    BodyGoalWorkoutCard(
        recommendation = bodyRecommendation,
        equipmentPlace = equipmentPlace,
        weightUnit = weightUnit,
        matchedRoutine = bodyRecommendation?.recommendedRoutineId?.let { id -> routines.firstOrNull { it.id == id } },
        doablePrograms = doablePrograms,
        onImportProgram = onImportProgram,
        onStartCardio = onStartRecommendedCardio,
        onStartRoutine = onStartRoutine,
        onStartSuggestedMuscles = onStartSuggestedMuscles,
        onOpenBodyComposition = onOpenBodyComposition
    )

    // Weekly training dots strip (M..S)
    Surface(shape = RoundedCornerShape(24.dp), color = colors.card, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            GymMath.orderedWeekDays.forEach { day ->
                val done = day in progress.activeDatesThisWeek
                val planned = planMap[day]?.routineId != null
                val isToday = day == todayDate.dayOfWeek
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = day.name.take(1),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium),
                        color = if (isToday) colors.accentPrimary else colors.textSecondary
                    )
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    done -> colors.positiveGreen
                                    planned -> colors.cardTintedLavender
                                    else -> colors.surfaceContainer
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (done) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }

    // Muscle Map mode toggle (Select vs Trained 7d recovery heat view)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(false to "Select focus", true to "Trained (7d)").forEach { (isHeat, label) ->
            val selected = showHeatMap == isHeat
            Surface(
                onClick = { onToggleHeatMap(isHeat) },
                shape = ExpressiveShapes.Pill,
                color = if (selected) colors.cardTintedLavender else colors.surfaceContainer,
                modifier = Modifier.weight(1f)
            ) {
                Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) colors.onCardLavender else colors.textSecondary)
                }
            }
        }
    }

    MuscleMapCanvas(
        selectedMuscles = selectedMuscles,
        onToggleMuscle = onToggleMuscle,
        heatLoad = if (showHeatMap) muscleLoad7d else null
    )

    if (!showHeatMap && selectedMuscles.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            selectedMuscles.forEach { muscle ->
                Surface(
                    onClick = { onToggleMuscle(muscle) },
                    shape = ExpressiveShapes.Pill,
                    color = colors.cardTintedLavender
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(muscle.displayName, style = MaterialTheme.typography.labelMedium, color = colors.onCardLavender)
                        Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = colors.onCardLavender, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
        Button(
            onClick = onStartMuscleFocus,
            shape = ExpressiveShapes.Pill,
            colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text("Start focus (${equipmentPlace.label} · ${selectedMuscles.size} groups)", style = MaterialTheme.typography.titleSmall)
        }
    }

    // Quick start pair
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            onClick = onStartWarmup,
            shape = ExpressiveShapes.AsymmetricStart,
            color = colors.cardTintedAmber,
            modifier = Modifier.weight(1f)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.SelfImprovement, contentDescription = null, tint = colors.onCardAmber, modifier = Modifier.size(24.dp))
                Text("Warm-up", style = MaterialTheme.typography.titleMedium, color = colors.onCardAmber)
                Text("10 min mobility", style = MaterialTheme.typography.bodySmall, color = colors.onCardAmber.copy(alpha = 0.72f))
            }
        }
        Surface(
            onClick = onOpenCardio,
            shape = ExpressiveShapes.AsymmetricEnd,
            color = colors.cardTintedSky,
            modifier = Modifier.weight(1f)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.AutoMirrored.Rounded.DirectionsRun, contentDescription = null, tint = colors.onCardSky, modifier = Modifier.size(24.dp))
                Text("Cardio & GPS", style = MaterialTheme.typography.titleMedium, color = colors.onCardSky)
                Text("Run, walk, cycle", style = MaterialTheme.typography.bodySmall, color = colors.onCardSky.copy(alpha = 0.72f))
            }
        }
    }

    // Quick-access Tools carousel so all major workout utilities are visible in one glance
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Tools", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Surface(
                onClick = onOpenAllTools,
                shape = ExpressiveShapes.Pill,
                color = colors.surfaceContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text("See all", style = MaterialTheme.typography.labelMedium, color = colors.accentPrimary)
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.accentPrimary, modifier = Modifier.size(16.dp))
                }
            }
        }
        val featuredTools = remember {
            listOf(
                WorkoutToolDest.PROGRAMS,
                WorkoutToolDest.CALCULATORS,
                WorkoutToolDest.CIRCUITS,
                WorkoutToolDest.RECOVERY,
                WorkoutToolDest.MEASURES,
                WorkoutToolDest.AWARDS
            )
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(featuredTools) { dest ->
                val (bg, fg, iconTint) = when (dest) {
                    WorkoutToolDest.PROGRAMS, WorkoutToolDest.AWARDS ->
                        Triple(colors.cardTintedLavender, colors.onCardLavender, colors.accentPrimary)
                    WorkoutToolDest.CIRCUITS, WorkoutToolDest.CALCULATORS ->
                        Triple(colors.cardTintedSky, colors.onCardSky, colors.distanceAccent)
                    WorkoutToolDest.RECOVERY ->
                        Triple(colors.cardTintedMint, colors.onCardMint, colors.positiveGreen)
                    else ->
                        Triple(colors.cardTintedAmber, colors.onCardAmber, colors.calorieAccent)
                }
                Surface(
                    onClick = { onOpenTool(dest) },
                    shape = RoundedCornerShape(24.dp),
                    color = bg,
                    modifier = Modifier.width(132.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(
                                    if (dest == WorkoutToolDest.AWARDS) ScallopCookieShape(lobes = 8, depthFraction = 0.08f)
                                    else RoundedCornerShape(13.dp)
                                )
                                .background(iconTint.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(dest.icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(dest.label, style = MaterialTheme.typography.titleSmall, color = fg, maxLines = 1)
                            Text(
                                text = toolSubtitles[dest] ?: dest.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = fg.copy(alpha = 0.72f),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            item {
                Surface(
                    onClick = onOpenAllTools,
                    shape = RoundedCornerShape(24.dp),
                    color = colors.surfaceContainer,
                    modifier = Modifier.width(116.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(colors.accentPrimary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.GridView, contentDescription = null, tint = colors.accentPrimary, modifier = Modifier.size(20.dp))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text("All tools", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary, maxLines = 1)
                            Text("Open hub", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary, maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    // This week summary
    Surface(shape = RoundedCornerShape(26.dp), color = colors.card, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("This week", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                WeekStat(label = "Volume", value = GymMath.formatVolumeShort(progress.weeklyVolumeKg, weightUnit))
                WeekStat(label = "Sets", value = progress.weeklySets.toString())
                WeekStat(label = "Sessions", value = progress.weeklySessions.toString())
                WeekStat(label = "PRs", value = progress.weeklyPrs.toString())
            }
        }
    }
}

@Composable
private fun RoutinesTabContent(
    routines: List<RoutineDef>,
    exerciseMap: Map<String, ExerciseDef>,
    equipmentPlace: EquipmentPlace,
    activeGoal: BodyTrainingGoal?,
    planMap: Map<DayOfWeek, WeeklyPlanDay>,
    scheduleMode: TrainingScheduleMode,
    onSetScheduleMode: (TrainingScheduleMode) -> Unit,
    onTapDay: (DayOfWeek) -> Unit,
    onStartRoutine: (RoutineDef) -> Unit,
    onEditRoutine: (RoutineDef) -> Unit,
    onDeleteRoutine: (String) -> Unit,
    onNewRoutine: () -> Unit,
    onOpenPrograms: () -> Unit
) {
    val colors = QoreTheme.colors
    var showOtherEquipment by remember(equipmentPlace, activeGoal) { mutableStateOf(false) }
    val matchingRoutines = remember(routines, exerciseMap, equipmentPlace, activeGoal) {
        routines.filter { r ->
            BodyCompositionMath.isRoutineDoable(r, exerciseMap, equipmentPlace) &&
                (activeGoal == null || BodyCompositionMath.routineMatchesGoal(r, activeGoal, exerciseMap))
        }
    }
    val hiddenCount = (routines.size - matchingRoutines.size).coerceAtLeast(0)
    val visibleRoutines = if (showOtherEquipment || (equipmentPlace == EquipmentPlace.ALL && activeGoal == null)) {
        routines
    } else {
        matchingRoutines
    }

    // Fixed week vs Rotation mode toggle
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TrainingScheduleMode.entries.forEach { mode ->
            val selected = scheduleMode == mode
            Surface(
                onClick = { onSetScheduleMode(mode) },
                shape = ExpressiveShapes.Pill,
                color = if (selected) colors.accentPrimary else colors.surfaceContainer,
                modifier = Modifier.weight(1f)
            ) {
                Box(modifier = Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                    Text(
                        mode.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) colors.onAccentPrimary else colors.textPrimary
                    )
                }
            }
        }
    }

    if (scheduleMode == TrainingScheduleMode.FIXED_WEEK) {
        QoreCard(containerColor = colors.card, shape = RoundedCornerShape(28.dp), contentPadding = 16.dp) {
            Text("Weekly plan", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Spacer(Modifier.height(8.dp))
            GymMath.orderedWeekDays.forEach { day ->
                val routineName = planMap[day]?.routineId?.let { id -> routines.firstOrNull { it.id == id }?.name } ?: "Rest day"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onTapDay(day) }
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        day.name.take(3).lowercase().replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary
                    )
                    Text(
                        routineName,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (routineName == "Rest day") colors.textSecondary else colors.accentPrimary
                    )
                }
            }
        }
    } else {
        QoreCard(containerColor = colors.surfaceContainer, shape = RoundedCornerShape(24.dp), contentPadding = 16.dp) {
            Text("Rotation cycle", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (routines.isEmpty()) "Add routines below to rotate automatically."
                else routines.joinToString(" → ") { it.name },
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Your routines", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(onClick = onOpenPrograms, shape = ExpressiveShapes.Pill, color = colors.surfaceContainer) {
                Text(
                    "Programs",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accentPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
            Surface(onClick = onNewRoutine, shape = ExpressiveShapes.Pill, color = colors.cardTintedLavender) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.onCardLavender, modifier = Modifier.size(16.dp))
                    Text("New", style = MaterialTheme.typography.labelMedium, color = colors.onCardLavender)
                }
            }
        }
    }

    if (visibleRoutines.isEmpty()) {
        EmptyStateCard(
            icon = Icons.Rounded.FitnessCenter,
            title = if (routines.isEmpty()) "No routines yet" else "No ${equipmentPlace.label} matches",
            message = if (routines.isEmpty()) {
                "Tap Programs to add a ready-made plan."
            } else {
                "Tap Programs for ${equipmentPlace.label} plans${activeGoal?.let { " · ${it.label}" } ?: ""}."
            }
        )
    } else {
        visibleRoutines.forEach { routine ->
            QoreCard(containerColor = colors.card, shape = RoundedCornerShape(26.dp), contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(routine.folder.uppercase(), style = MaterialTheme.typography.labelSmall, color = colors.accentPrimary)
                        Text(routine.name, style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                        Text("${routine.exercises.size} exercises", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(onClick = { onEditRoutine(routine) }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit routine", tint = colors.textSecondary)
                        }
                        IconButton(onClick = { onDeleteRoutine(routine.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete routine", tint = colors.textSecondary)
                        }
                        Surface(onClick = { onStartRoutine(routine) }, shape = ExpressiveShapes.Pill, color = colors.accentPrimary) {
                            Text(
                                "Start",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onAccentPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (hiddenCount > 0 && (equipmentPlace != EquipmentPlace.ALL || activeGoal != null)) {
        Surface(
            onClick = { showOtherEquipment = !showOtherEquipment },
            shape = ExpressiveShapes.Pill,
            color = colors.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = if (showOtherEquipment) "Hide non-matching routines" else "Show $hiddenCount other routines",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun ExercisesTabContent(
    exercises: List<ExerciseDef>,
    equipmentPlace: EquipmentPlace,
    favouriteIds: Set<String>,
    onSelectPlace: (EquipmentPlace) -> Unit,
    onToggleFavourite: (String, Boolean) -> Unit,
    onInspect: (ExerciseDef) -> Unit,
    onAddCustom: () -> Unit
) {
    val colors = QoreTheme.colors
    var query by remember { mutableStateOf("") }
    var filterMuscle by remember { mutableStateOf<MuscleGroup?>(null) }
    var filterLevel by remember { mutableStateOf<String?>(null) }
    var onlyFavs by remember { mutableStateOf(false) }
    var visibleLimit by remember(query, filterMuscle, filterLevel, equipmentPlace, onlyFavs) { mutableIntStateOf(80) }

    val filtered = remember(exercises, query, filterMuscle, filterLevel, equipmentPlace, onlyFavs, favouriteIds) {
        val q = query.trim().lowercase()
        exercises.filter { ex ->
            (ex.equipment in equipmentPlace.allowed) &&
                (filterMuscle == null || ex.primaryMuscle == filterMuscle) &&
                (filterLevel == null || ex.level.equals(filterLevel, ignoreCase = true)) &&
                (!onlyFavs || ex.id in favouriteIds) &&
                (q.isEmpty() || ex.name.lowercase().contains(q) || ex.equipment.displayName.lowercase().contains(q))
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search ${exercises.size} exercises") },
            singleLine = true,
            shape = ExpressiveShapes.Pill,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.card,
                unfocusedContainerColor = colors.card,
                focusedBorderColor = colors.accentPrimary,
                unfocusedBorderColor = colors.surfaceHigh
            ),
            modifier = Modifier.weight(1f)
        )
        Surface(onClick = onAddCustom, shape = CircleShape, color = colors.accentPrimary, modifier = Modifier.size(50.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Add, contentDescription = "Add custom exercise", tint = colors.onAccentPrimary)
            }
        }
    }

    // Place + Level + Fav filter rows
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Surface(
                onClick = { onlyFavs = !onlyFavs },
                shape = ExpressiveShapes.Pill,
                color = if (onlyFavs) colors.cardTintedAmber else colors.surfaceContainer
            ) {
                Text(
                    "Favs (${favouriteIds.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (onlyFavs) colors.onCardAmber else colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
        items(EquipmentPlace.entries) { place ->
            val selected = equipmentPlace == place
            Surface(
                onClick = { onSelectPlace(place) },
                shape = ExpressiveShapes.Pill,
                color = if (selected) colors.accentPrimary else colors.surfaceContainer
            ) {
                Text(
                    place.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) colors.onAccentPrimary else colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
        items(listOf("Beginner", "Intermediate", "Expert")) { lvl ->
            val selected = filterLevel == lvl
            Surface(
                onClick = { filterLevel = if (selected) null else lvl },
                shape = ExpressiveShapes.Pill,
                color = if (selected) colors.cardTintedMint else colors.surfaceContainer
            ) {
                Text(
                    lvl,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) colors.onCardMint else colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }

    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(MuscleGroup.entries) { muscle ->
            val selected = filterMuscle == muscle
            Surface(
                onClick = { filterMuscle = if (selected) null else muscle },
                shape = ExpressiveShapes.Pill,
                color = if (selected) colors.accentPrimary else colors.surfaceContainer
            ) {
                Text(
                    muscle.displayName,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) colors.onAccentPrimary else colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }

    Text(
        text = "Showing ${minOf(filtered.size, visibleLimit)} of ${filtered.size} exercises",
        style = MaterialTheme.typography.labelSmall,
        color = colors.textSecondary
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        filtered.take(visibleLimit).forEach { ex ->
            val isFav = ex.id in favouriteIds
            Surface(onClick = { onInspect(ex) }, shape = RoundedCornerShape(20.dp), color = colors.card, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ExerciseArtCanvas(
                        exerciseName = ex.name,
                        animate = false,
                        cornerRadius = 14.dp,
                        contentPadding = 5.dp,
                        showEmptyContainer = true,
                        fallbackIcon = exerciseEquipmentIcon(ex.equipment),
                        modifier = Modifier.size(48.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ex.name, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                        Text(
                            listOfNotNull(
                                ex.primaryMuscle.displayName,
                                ex.equipment.displayName,
                                ex.level.takeIf { it.isNotBlank() }
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    IconButton(onClick = { onToggleFavourite(ex.id, !isFav) }, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = "Favourite",
                            tint = if (isFav) colors.calorieAccent else colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
        if (filtered.size > visibleLimit) {
            val remaining = filtered.size - visibleLimit
            Surface(
                onClick = { visibleLimit += 80 },
                shape = ExpressiveShapes.Pill,
                color = colors.cardTintedLavender,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
            ) {
                Box(modifier = Modifier.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Show more ($remaining left)",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onCardLavender
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryTabContent(
    todayDate: LocalDate,
    weightUnit: WeightUnit,
    progress: com.qorehealth.core.domain.model.GymProgressStats,
    gymSessions: List<GymSessionRecord>,
    allWorkouts: List<WorkoutSession>,
    onInspectGym: (GymSessionRecord) -> Unit,
    onInspectCardio: (WorkoutSession) -> Unit
) {
    val colors = QoreTheme.colors

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MiniStatTile("Total volume", GymMath.formatVolumeShort(progress.totalVolumeKg, weightUnit), colors.cardTintedLavender, colors.onCardLavender, Modifier.weight(1f))
        MiniStatTile("Sessions", progress.totalSessions.toString(), colors.cardTintedSky, colors.onCardSky, Modifier.weight(1f))
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MiniStatTile("Working sets", progress.totalSets.toString(), colors.cardTintedMint, colors.onCardMint, Modifier.weight(1f))
        MiniStatTile("PRs hit", progress.totalPrs.toString(), colors.cardTintedAmber, colors.onCardAmber, Modifier.weight(1f))
    }

    QoreCard(containerColor = colors.card, shape = RoundedCornerShape(26.dp), contentPadding = 16.dp) {
        Text("Consistency (10 weeks)", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
        Spacer(Modifier.height(10.dp))
        val daysToMonday = todayDate.dayOfWeek.ordinal
        val start = todayDate.minus(DatePeriod(days = daysToMonday + 9 * 7))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (rowDay in 0 until 7) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (week in 0 until 10) {
                        val date = start.plus(DatePeriod(days = week * 7 + rowDay))
                        val level = progress.dailyIntensityMap[date] ?: 0
                        val bg = when {
                            date > todayDate -> Color.Transparent
                            level >= 3 -> colors.accentPrimary
                            level == 2 -> colors.accentPrimary.copy(alpha = 0.62f)
                            level == 1 -> colors.accentPrimary.copy(alpha = 0.30f)
                            else -> colors.surfaceContainer
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(bg)
                        )
                    }
                }
            }
        }
    }

    val gymIds = remember(gymSessions) { gymSessions.map { it.workoutId }.toSet() }
    val cardioOnly = remember(allWorkouts, gymIds) { allWorkouts.filter { it.id !in gymIds } }

    if (gymSessions.isEmpty() && cardioOnly.isEmpty()) {
        EmptyStateCard(
            icon = Icons.Rounded.EmojiEvents,
            title = "No workouts logged yet",
            message = "Start a routine, muscle focus session, or GPS run from the Train tab."
        )
    } else {
        Text("Recent sessions", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        gymSessions.forEach { rec ->
            val date = Instant.fromEpochMilliseconds(rec.startedAtEpochMs)
                .toLocalDateTime(TimeZone.currentSystemDefault()).date
            Surface(onClick = { onInspectGym(rec) }, shape = RoundedCornerShape(22.dp), color = colors.card, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rec.title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                        Text(
                            "${FormatUtils.shortDate(date)} · ${rec.durationMinutes} min · ${GymMath.formatSetCount(rec.totalSets)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    Text(
                        GymMath.formatVolumeShort(rec.totalVolumeKg, weightUnit),
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = colors.accentPrimary
                    )
                }
            }
        }
        cardioOnly.take(15).forEach { w ->
            val date = runCatching {
                Instant.fromEpochMilliseconds(w.startEpochMs).toLocalDateTime(TimeZone.of(w.timeZoneId)).date
            }.getOrNull()
            Surface(onClick = { onInspectCardio(w) }, shape = RoundedCornerShape(22.dp), color = colors.card, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(workoutCategoryIconByName(w.category), contentDescription = null, tint = colors.distanceAccent, modifier = Modifier.size(22.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(w.title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                        Text(
                            listOfNotNull(date?.let { FormatUtils.shortDate(it) }, "${w.durationMinutes} min").joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    w.distanceMeters?.let {
                        Text(FormatUtils.distanceKm(it), style = MaterialTheme.typography.labelLarge, color = colors.distanceAccent)
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekStat(label: String, value: String) {
    val colors = QoreTheme.colors
    Column(horizontalAlignment = Alignment.Start) {
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"), color = colors.textPrimary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
    }
}

@Composable
private fun MiniStatTile(label: String, value: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(22.dp), color = bg) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.72f))
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum", fontSize = 20.sp), color = fg)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoutineEditorModal(
    existing: RoutineDef?,
    exercises: List<ExerciseDef>,
    onSave: (RoutineDef) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = QoreTheme.colors
    val byId = remember(exercises) { exercises.associateBy { it.id } }
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var folder by remember(existing) { mutableStateOf(existing?.folder ?: "Custom") }
    val targets = remember(existing) {
        mutableStateListOf<RoutineExerciseTarget>().apply {
            if (existing != null) addAll(existing.exercises)
        }
    }
    var showPicker by remember { mutableStateOf(false) }

    QoreModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(if (existing != null) "Edit routine" else "New routine", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Routine name") },
                placeholder = { Text("Upper A") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = folder,
                onValueChange = { folder = it },
                label = { Text("Folder") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Exercises (${targets.size})", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                Surface(onClick = { showPicker = true }, shape = ExpressiveShapes.Pill, color = colors.cardTintedLavender) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.onCardLavender, modifier = Modifier.size(16.dp))
                        Text("Add", style = MaterialTheme.typography.labelMedium, color = colors.onCardLavender)
                    }
                }
            }

            targets.forEachIndexed { idx, target ->
                val exDef = byId[target.exerciseId]
                val exName = exDef?.name ?: target.exerciseId
                Surface(shape = RoundedCornerShape(18.dp), color = colors.card, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ExerciseArtCanvas(
                                exerciseName = exName,
                                animate = false,
                                cornerRadius = 10.dp,
                                contentPadding = 4.dp,
                                showEmptyContainer = true,
                                fallbackIcon = exDef?.let { exerciseEquipmentIcon(it.equipment) },
                                modifier = Modifier.size(36.dp)
                            )
                            Text("${idx + 1}. $exName", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary, modifier = Modifier.weight(1f))
                            Row {
                                IconButton(
                                    onClick = {
                                        if (idx > 0) {
                                            val item = targets.removeAt(idx)
                                            targets.add(idx - 1, item)
                                        }
                                    },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(30.dp)
                                ) { Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(16.dp)) }
                                IconButton(
                                    onClick = {
                                        if (idx < targets.lastIndex) {
                                            val item = targets.removeAt(idx)
                                            targets.add(idx + 1, item)
                                        }
                                    },
                                    enabled = idx < targets.lastIndex,
                                    modifier = Modifier.size(30.dp)
                                ) { Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(16.dp)) }
                                IconButton(onClick = { targets.removeAt(idx) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = colors.heartAccent, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TargetChip("${target.targetSets} ${if (target.targetSets == 1) "set" else "sets"}") {
                                val next = if (target.targetSets >= 6) 1 else target.targetSets + 1
                                targets[idx] = target.copy(targetSets = next)
                            }
                            TargetChip("${target.targetReps} reps") {
                                val next = if (target.targetReps >= 20) 5 else target.targetReps + 1
                                targets[idx] = target.copy(targetReps = next)
                            }
                            TargetChip("${target.restSeconds}s rest") {
                                val presets = listOf(45, 60, 90, 120, 180)
                                val next = presets[(presets.indexOf(target.restSeconds) + 1) % presets.size]
                                targets[idx] = target.copy(restSeconds = next)
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isNotEmpty() && targets.isNotEmpty()) {
                        onSave(
                            RoutineDef(
                                id = existing?.id ?: "routine-custom-${System.currentTimeMillis()}",
                                name = trimmed,
                                folder = folder.trim().ifBlank { "Custom" },
                                exercises = targets.toList(),
                                isStarter = existing?.isStarter ?: false
                            )
                        )
                    }
                },
                enabled = name.isNotBlank() && targets.isNotEmpty(),
                shape = ExpressiveShapes.Pill,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text(if (existing != null) "Save changes" else "Save routine")
            }
            Spacer(Modifier.height(10.dp))
        }
    }

    if (showPicker) {
        ExercisePickerModal(
            title = "Add to routine",
            exercises = exercises,
            onPick = { ex ->
                targets.add(RoutineExerciseTarget(ex.id, targetSets = 3, targetReps = 10, restSeconds = 90))
                showPicker = false
            },
            onDismiss = { showPicker = false }
        )
    }
}

@Composable
private fun TargetChip(label: String, onClick: () -> Unit) {
    val colors = QoreTheme.colors
    Surface(onClick = onClick, shape = ExpressiveShapes.Pill, color = colors.surfaceContainer) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textPrimary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun NewCustomExerciseModal(
    onSave: (String, MuscleGroup, EquipmentType, String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = QoreTheme.colors
    var name by remember { mutableStateOf("") }
    var cue by remember { mutableStateOf("") }
    var muscle by remember { mutableStateOf(MuscleGroup.CHEST) }
    var equipment by remember { mutableStateOf(EquipmentType.DUMBBELL) }

    QoreModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Custom exercise", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Text("Primary muscle", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MuscleGroup.entries.forEach { m ->
                    Surface(onClick = { muscle = m }, shape = ExpressiveShapes.Pill, color = if (muscle == m) colors.accentPrimary else colors.surfaceContainer) {
                        Text(
                            m.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (muscle == m) colors.onAccentPrimary else colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                        )
                    }
                }
            }
            Text("Equipment", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                EquipmentType.entries.forEach { eq ->
                    Surface(onClick = { equipment = eq }, shape = ExpressiveShapes.Pill, color = if (equipment == eq) colors.cardTintedLavender else colors.surfaceContainer) {
                        Text(
                            eq.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (equipment == eq) colors.onCardLavender else colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                        )
                    }
                }
            }
            OutlinedTextField(
                value = cue,
                onValueChange = { cue = it },
                label = { Text("Form cue (optional)") },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isNotEmpty()) onSave(trimmed, muscle, equipment, cue)
                },
                enabled = name.isNotBlank(),
                shape = ExpressiveShapes.Pill,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text("Add exercise")
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
internal fun AttachedFormMediaPreview(
    noteMedia: ExerciseNoteMedia,
    modifier: Modifier = Modifier
) {
    val path = noteMedia.mediaPath ?: return
    val colors = QoreTheme.colors
    val context = LocalContext.current
    val file = remember(path) { File(path) }
    val exists = remember(path) { file.exists() }
    if (!exists) return
    val isVideo = remember(path, noteMedia.mediaMimeType) {
        noteMedia.mediaMimeType?.startsWith("video/") == true ||
            path.endsWith(".mp4", ignoreCase = true) ||
            path.endsWith(".mov", ignoreCase = true) ||
            path.endsWith(".webm", ignoreCase = true)
    }
    if (isVideo) {
        Surface(
            onClick = {
                runCatching {
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, noteMedia.mediaMimeType ?: "video/*")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "Open form video").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            },
            shape = ExpressiveShapes.Pill,
            color = colors.cardTintedSky,
            modifier = modifier
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Videocam, contentDescription = null, tint = colors.onCardSky, modifier = Modifier.size(18.dp))
                Text("Open form video", style = MaterialTheme.typography.labelLarge, color = colors.onCardSky)
            }
        }
    } else {
        val bitmap = remember(path) { runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull() }
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "Attached form photo",
                contentScale = ContentScale.Crop,
                modifier = modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surfaceContainer)
            )
        }
    }
}

@Composable
private fun StrengthToBwRatioCard(
    points: List<ExerciseHistoryPoint>,
    bodyweightKg: Double
) {
    val colors = QoreTheme.colors
    val ratios = remember(points, bodyweightKg) { points.map { (it.bestEstimated1RmKg / bodyweightKg).toFloat() } }
    val latestRatio = ratios.lastOrNull() ?: return
    val minR = ratios.minOrNull() ?: 0f
    val maxR = ratios.maxOrNull() ?: 1f
    val range = (maxR - minR).coerceAtLeast(0.1f)
    QoreCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = colors.cardTintedSky,
        shape = RoundedCornerShape(22.dp),
        contentPadding = 14.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Strength to bodyweight", style = MaterialTheme.typography.titleSmall, color = colors.onCardSky)
                Text(
                    "Est. 1RM ÷ ${GymMath.formatWeight(bodyweightKg)} kg",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onCardSky.copy(alpha = 0.72f)
                )
            }
            Text(
                String.format(Locale.US, "%.2f× BW", latestRatio),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.Bold),
                color = colors.onCardSky
            )
        }
        if (ratios.size >= 2) {
            Spacer(Modifier.height(10.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
            ) {
                val pad = 8f
                val stepX = (size.width - pad * 2) / (ratios.size - 1).coerceAtLeast(1)
                val path = Path()
                ratios.forEachIndexed { i, r ->
                    val x = pad + i * stepX
                    val y = size.height - pad - ((r - minR) / range) * (size.height - pad * 2)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = colors.onCardSky,
                    style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                val lastX = pad + (ratios.size - 1) * stepX
                val lastY = size.height - pad - ((ratios.last() - minR) / range) * (size.height - pad * 2)
                drawCircle(color = colors.onCardSky, radius = 8f, center = Offset(lastX, lastY))
            }
        }
    }
}

private fun shareWorkoutCardPng(context: Context, rec: GymSessionRecord, unit: WeightUnit) {
    runCatching {
        val w = 1080
        val h = 1080
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = AndroidCanvas(bmp)
        c.drawColor(android.graphics.Color.parseColor("#141028"))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = android.graphics.Color.parseColor("#B49CFF")
        p.textSize = 48f
        c.drawText("QORE HEALTH · WORKOUT", 84f, 148f, p)
        p.color = android.graphics.Color.WHITE
        p.textSize = 86f
        p.isFakeBoldText = true
        c.drawText(rec.title.take(22), 84f, 276f, p)
        p.color = android.graphics.Color.parseColor("#B9AEE0")
        p.textSize = 44f
        p.isFakeBoldText = false
        c.drawText("${rec.durationMinutes} min  ·  ${GymMath.formatSetCount(rec.totalSets)}  ·  ${GymMath.formatVolumeShort(rec.totalVolumeKg, unit)}", 84f, 360f, p)

        var y = 485f
        p.color = android.graphics.Color.WHITE
        p.textSize = 42f
        rec.entries.take(6).forEach { entry ->
            val best = entry.sets.filter { it.completed }.maxByOrNull { GymMath.estimate1RmKg(it.weightKg, it.reps) }
            val line = if (best != null) {
                "${entry.exerciseName.take(26)}  ${GymMath.formatWeightWithUnit(best.weightKg, unit)} × ${best.reps}"
            } else {
                entry.exerciseName.take(32)
            }
            c.drawText(line, 84f, y, p)
            y += 72f
        }
        p.color = android.graphics.Color.parseColor("#B49CFF")
        p.textSize = 36f
        val date = Instant.fromEpochMilliseconds(rec.startedAtEpochMs).toLocalDateTime(TimeZone.currentSystemDefault()).date
        c.drawText("${FormatUtils.shortDate(date)} · Track. Understand. Improve.", 84f, 976f, p)

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val f = File(dir, "qore_workout_sticker.png")
        FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Workout Sticker").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
