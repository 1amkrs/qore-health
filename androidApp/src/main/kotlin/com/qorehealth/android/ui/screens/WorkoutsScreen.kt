package com.qorehealth.android.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qorehealth.android.ui.FormatUtils
import com.qorehealth.android.ui.components.EmptyStateCard
import com.qorehealth.android.ui.components.MuscleMapCanvas
import com.qorehealth.android.ui.components.QoreCard
import com.qorehealth.android.ui.components.QoreMotion
import com.qorehealth.android.ui.components.ScallopCookieShape
import com.qorehealth.android.ui.components.WorkoutDetailSheet
import com.qorehealth.android.ui.components.workoutCategoryIconByName
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.EquipmentType
import com.qorehealth.core.domain.model.ExerciseDef
import com.qorehealth.core.domain.model.GymSessionRecord
import com.qorehealth.core.domain.model.MuscleGroup
import com.qorehealth.core.domain.model.RoutineDef
import com.qorehealth.core.domain.model.RoutineExerciseTarget
import com.qorehealth.core.domain.model.WeeklyPlanDay
import com.qorehealth.core.domain.model.WorkoutCategory
import com.qorehealth.core.domain.model.WorkoutDetail
import com.qorehealth.core.domain.model.WorkoutGoal
import com.qorehealth.core.domain.model.WorkoutSession
import com.qorehealth.core.domain.usecase.GymMath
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
    onToggleFavourite: (String, Boolean) -> Unit,
    onAddCustomExercise: (name: String, primary: MuscleGroup, equipment: EquipmentType, cue: String) -> Unit,
    onSaveRoutine: (RoutineDef) -> Unit,
    onDeleteRoutine: (String) -> Unit,
    onSetWeeklyPlanDay: (DayOfWeek, String?) -> Unit
) {
    val colors = QoreTheme.colors
    var selectedTab by remember { mutableIntStateOf(0) } // 0 Train, 1 Routines, 2 Exercises, 3 History
    var selectedMuscles by remember { mutableStateOf(emptySet<MuscleGroup>()) }
    var showCardioSheet by remember { mutableStateOf(false) }
    var showNewRoutineSheet by remember { mutableStateOf(false) }
    var showCustomExerciseSheet by remember { mutableStateOf(false) }
    var planDayPicker by remember { mutableStateOf<DayOfWeek?>(null) }
    var inspectedExercise by remember { mutableStateOf<ExerciseDef?>(null) }
    var inspectedGymSession by remember { mutableStateOf<GymSessionRecord?>(null) }
    var inspectedCardioWorkout by remember { mutableStateOf<WorkoutSession?>(null) }

    val progress = remember(gymSessions, todayDate) {
        GymMath.computeGymProgressStats(gymSessions, todayDate)
    }
    val planMap = remember(weeklyPlan) { weeklyPlan.associateBy { it.dayOfWeek } }
    val todayRoutineId = planMap[todayDate.dayOfWeek]?.routineId
    val todayRoutine = remember(todayRoutineId, routines) {
        routines.firstOrNull { it.id == todayRoutineId }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + Streak badge
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Workouts", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
                if (progress.streakDays >= 2) {
                    Surface(shape = ExpressiveShapes.Pill, color = colors.cardTintedMint) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = colors.onCardMint, modifier = Modifier.size(15.dp))
                            Text("${progress.streakDays}d streak", style = MaterialTheme.typography.labelMedium, color = colors.onCardMint)
                        }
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
                            todayRoutine = todayRoutine,
                            progress = progress,
                            planMap = planMap,
                            selectedMuscles = selectedMuscles,
                            onToggleMuscle = { m ->
                                selectedMuscles = if (m in selectedMuscles) selectedMuscles - m else selectedMuscles + m
                            },
                            onStartRoutine = onStartRoutine,
                            onStartMuscleFocus = { onStartMuscleFocus(selectedMuscles) },
                            onStartEmptyStrength = onStartEmptyStrength,
                            onStartWarmup = {
                                onStartCardio(WorkoutCategory.YOGA, WorkoutGoal.Time(10), false, false, false)
                            },
                            onOpenCardio = { showCardioSheet = true }
                        )
                        1 -> RoutinesTabContent(
                            routines = routines,
                            planMap = planMap,
                            onTapDay = { planDayPicker = it },
                            onStartRoutine = onStartRoutine,
                            onDeleteRoutine = onDeleteRoutine,
                            onNewRoutine = { showNewRoutineSheet = true }
                        )
                        2 -> ExercisesTabContent(
                            exercises = exercises,
                            favouriteIds = favouriteIds,
                            onToggleFavourite = onToggleFavourite,
                            onInspect = { inspectedExercise = it },
                            onAddCustom = { showCustomExerciseSheet = true }
                        )
                        else -> HistoryTabContent(
                            todayDate = todayDate,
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

    if (showNewRoutineSheet) {
        NewRoutineModal(
            exercises = exercises,
            onSave = { routine ->
                onSaveRoutine(routine)
                showNewRoutineSheet = false
            },
            onDismiss = { showNewRoutineSheet = false }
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
        ModalBottomSheet(
            onDismissRequest = { planDayPicker = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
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
        val stats = remember(ex.id, gymSessions) { GymMath.computeExerciseStats(ex.id, gymSessions) }
        val isFav = ex.id in favouriteIds
        ModalBottomSheet(
            onDismissRequest = { inspectedExercise = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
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
                            "${ex.primaryMuscle.displayName} · ${ex.equipment.displayName}",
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
                if (ex.cue.isNotBlank()) {
                    QoreCard(containerColor = colors.surfaceContainer, shape = RoundedCornerShape(22.dp), contentPadding = 14.dp) {
                        Text("Form cue", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                        Spacer(Modifier.height(4.dp))
                        Text(ex.cue, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MiniStatTile(
                        label = "Best weight",
                        value = stats.bestWeightKg?.let { "${GymMath.formatWeight(it)} kg" } ?: "—",
                        bg = colors.cardTintedLavender,
                        fg = colors.onCardLavender,
                        modifier = Modifier.weight(1f)
                    )
                    MiniStatTile(
                        label = "Est. 1RM",
                        value = stats.bestEstimated1RmKg?.let { "${GymMath.formatWeight(it)} kg" } ?: "—",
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
                        value = if (stats.totalVolumeKg > 0) GymMath.formatVolumeShort(stats.totalVolumeKg) else "—",
                        bg = colors.cardTintedAmber,
                        fg = colors.onCardAmber,
                        modifier = Modifier.weight(1f)
                    )
                }
                stats.lastPerformedSummary?.let {
                    Text("Last logged: $it", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    inspectedGymSession?.let { rec ->
        ModalBottomSheet(
            onDismissRequest = { inspectedGymSession = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.surfaceLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(rec.title, style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                Text(
                    "${rec.durationMinutes} min · ${rec.totalSets} sets · ${GymMath.formatVolumeShort(rec.totalVolumeKg)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accentPrimary
                )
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
                                    "Set ${set.setNumber} (${set.type.shortLabel})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                                Text(
                                    "${GymMath.formatWeight(set.weightKg)} kg × ${set.reps}" + if (set.isPr) " · PR" else "",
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
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    inspectedCardioWorkout?.let { workout ->
        WorkoutDetailSheet(
            workout = workout,
            detail = workoutDetails[workout.id],
            onDismiss = { inspectedCardioWorkout = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrainTabContent(
    todayDate: LocalDate,
    todayRoutine: RoutineDef?,
    progress: com.qorehealth.core.domain.model.GymProgressStats,
    planMap: Map<DayOfWeek, WeeklyPlanDay>,
    selectedMuscles: Set<MuscleGroup>,
    onToggleMuscle: (MuscleGroup) -> Unit,
    onStartRoutine: (RoutineDef) -> Unit,
    onStartMuscleFocus: () -> Unit,
    onStartEmptyStrength: () -> Unit,
    onStartWarmup: () -> Unit,
    onOpenCardio: () -> Unit
) {
    val colors = QoreTheme.colors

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
                    text = if (todayRoutine != null) "TODAY'S PLAN" else "READY TO TRAIN",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.heroCardSubtle
                )
                Text(
                    text = todayRoutine?.name ?: "Strength session",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.heroCardText
                )
                Text(
                    text = if (todayRoutine != null) {
                        "${todayRoutine.exercises.size} exercises ready"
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
            onClick = { if (todayRoutine != null) onStartRoutine(todayRoutine) else onStartEmptyStrength() },
            shape = ExpressiveShapes.Pill,
            colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary, contentColor = colors.onAccentPrimary),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (todayRoutine != null) "Start ${todayRoutine.name}" else "Start empty session",
                style = MaterialTheme.typography.titleSmall
            )
        }
    }

    // Weekly training dots strip (M..S)
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = colors.card,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            GymMath.orderedWeekDays.forEach { day ->
                val done = day in progress.activeDatesThisWeek
                val planned = planMap[day]?.routineId != null
                val isToday = day == todayDate.dayOfWeek
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = day.name.take(1),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium
                        ),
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
                        if (done) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }

    // Interactive muscle map
    MuscleMapCanvas(
        selectedMuscles = selectedMuscles,
        onToggleMuscle = onToggleMuscle
    )

    if (selectedMuscles.isNotEmpty()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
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
            Text("Start focus session (${selectedMuscles.size} groups)", style = MaterialTheme.typography.titleSmall)
        }
    }

    // Quick start pair: Warm-up & Cardio / GPS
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

    // This week summary (strictly real logged numbers)
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = colors.card,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("This week", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                WeekStat(label = "Volume", value = GymMath.formatVolumeShort(progress.weeklyVolumeKg))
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
    planMap: Map<DayOfWeek, WeeklyPlanDay>,
    onTapDay: (DayOfWeek) -> Unit,
    onStartRoutine: (RoutineDef) -> Unit,
    onDeleteRoutine: (String) -> Unit,
    onNewRoutine: () -> Unit
) {
    val colors = QoreTheme.colors

    // Weekly Plan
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

    // Saved Routines
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Your routines", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Surface(
            onClick = onNewRoutine,
            shape = ExpressiveShapes.Pill,
            color = colors.cardTintedLavender
        ) {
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

    if (routines.isEmpty()) {
        EmptyStateCard(
            icon = Icons.Rounded.FitnessCenter,
            title = "No routines yet",
            message = "Tap New to build your first training template."
        )
    } else {
        routines.forEach { routine ->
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = { onDeleteRoutine(routine.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete routine", tint = colors.textSecondary)
                        }
                        Surface(
                            onClick = { onStartRoutine(routine) },
                            shape = ExpressiveShapes.Pill,
                            color = colors.accentPrimary
                        ) {
                            Text(
                                "Start",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onAccentPrimary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExercisesTabContent(
    exercises: List<ExerciseDef>,
    favouriteIds: Set<String>,
    onToggleFavourite: (String, Boolean) -> Unit,
    onInspect: (ExerciseDef) -> Unit,
    onAddCustom: () -> Unit
) {
    val colors = QoreTheme.colors
    var query by remember { mutableStateOf("") }
    var filterMuscle by remember { mutableStateOf<MuscleGroup?>(null) }
    var onlyFavs by remember { mutableStateOf(false) }

    val filtered = remember(exercises, query, filterMuscle, onlyFavs, favouriteIds) {
        val q = query.trim().lowercase()
        exercises.filter { ex ->
            (filterMuscle == null || ex.primaryMuscle == filterMuscle) &&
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
        Surface(
            onClick = onAddCustom,
            shape = CircleShape,
            color = colors.accentPrimary,
            modifier = Modifier.size(50.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Add, contentDescription = "Add custom exercise", tint = colors.onAccentPrimary)
            }
        }
    }

    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Surface(
                onClick = { onlyFavs = !onlyFavs },
                shape = ExpressiveShapes.Pill,
                color = if (onlyFavs) colors.cardTintedAmber else colors.surfaceContainer
            ) {
                Text(
                    "Favourites (${favouriteIds.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (onlyFavs) colors.onCardAmber else colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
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
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        filtered.forEach { ex ->
            val isFav = ex.id in favouriteIds
            Surface(
                onClick = { onInspect(ex) },
                shape = RoundedCornerShape(20.dp),
                color = colors.card,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ex.name, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                        Text(
                            "${ex.primaryMuscle.displayName} · ${ex.equipment.displayName}",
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
    }
}

@Composable
private fun HistoryTabContent(
    todayDate: LocalDate,
    progress: com.qorehealth.core.domain.model.GymProgressStats,
    gymSessions: List<GymSessionRecord>,
    allWorkouts: List<WorkoutSession>,
    onInspectGym: (GymSessionRecord) -> Unit,
    onInspectCardio: (WorkoutSession) -> Unit
) {
    val colors = QoreTheme.colors

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MiniStatTile("Total volume", GymMath.formatVolumeShort(progress.totalVolumeKg), colors.cardTintedLavender, colors.onCardLavender, Modifier.weight(1f))
        MiniStatTile("Sessions", progress.totalSessions.toString(), colors.cardTintedSky, colors.onCardSky, Modifier.weight(1f))
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MiniStatTile("Working sets", progress.totalSets.toString(), colors.cardTintedMint, colors.onCardMint, Modifier.weight(1f))
        MiniStatTile("PRs hit", progress.totalPrs.toString(), colors.cardTintedAmber, colors.onCardAmber, Modifier.weight(1f))
    }

    // 10-week Consistency Heatmap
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
            Surface(
                onClick = { onInspectGym(rec) },
                shape = RoundedCornerShape(22.dp),
                color = colors.card,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rec.title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                        Text(
                            "${FormatUtils.shortDate(date)} · ${rec.durationMinutes} min · ${rec.totalSets} sets",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    Text(
                        GymMath.formatVolumeShort(rec.totalVolumeKg),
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
            Surface(
                onClick = { onInspectCardio(w) },
                shape = RoundedCornerShape(22.dp),
                color = colors.card,
                modifier = Modifier.fillMaxWidth()
            ) {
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
private fun NewRoutineModal(
    exercises: List<ExerciseDef>,
    onSave: (RoutineDef) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = QoreTheme.colors
    var name by remember { mutableStateOf("") }
    var folder by remember { mutableStateOf("Custom") }
    val selectedIds = remember { mutableStateListOf<String>() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surfaceLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("New routine", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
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
            Text("Pick exercises (${selectedIds.size} selected)", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(260.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(exercises) { ex ->
                    val chosen = ex.id in selectedIds
                    Surface(
                        onClick = { if (chosen) selectedIds.remove(ex.id) else selectedIds.add(ex.id) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (chosen) colors.cardTintedLavender else colors.card,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(ex.name, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            if (chosen) Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.accentPrimary)
                        }
                    }
                }
            }
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isNotEmpty() && selectedIds.isNotEmpty()) {
                        onSave(
                            RoutineDef(
                                id = "routine-custom-${System.currentTimeMillis()}",
                                name = trimmed,
                                folder = folder.trim().ifBlank { "Custom" },
                                exercises = selectedIds.map { RoutineExerciseTarget(it, 3, 10, 90) },
                                isStarter = false
                            )
                        )
                    }
                },
                enabled = name.isNotBlank() && selectedIds.isNotEmpty(),
                shape = ExpressiveShapes.Pill,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text("Save routine")
            }
            Spacer(Modifier.height(10.dp))
        }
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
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
                    Surface(
                        onClick = { muscle = m },
                        shape = ExpressiveShapes.Pill,
                        color = if (muscle == m) colors.accentPrimary else colors.surfaceContainer
                    ) {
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
                    Surface(
                        onClick = { equipment = eq },
                        shape = ExpressiveShapes.Pill,
                        color = if (equipment == eq) colors.cardTintedLavender else colors.surfaceContainer
                    ) {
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
