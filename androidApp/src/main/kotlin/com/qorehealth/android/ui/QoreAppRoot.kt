package com.qorehealth.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import kotlinx.coroutines.delay
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import com.qorehealth.android.ui.components.QoreMotion
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.qorehealth.android.ui.components.ActiveGymMiniPill
import com.qorehealth.android.ui.components.ActiveWorkoutMiniPill
import com.qorehealth.android.ui.components.ExpressiveFloatingToast
import com.qorehealth.android.ui.components.MedalCelebrationDialog
import com.qorehealth.android.ui.components.ScallopCookieShape
import com.qorehealth.android.ui.components.rememberIsLandscape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.qorehealth.android.ui.screens.ActiveWorkoutScreen
import com.qorehealth.android.ui.screens.BodyCompositionScreen
import com.qorehealth.android.ui.screens.ActivityScreen
import com.qorehealth.android.ui.screens.DeviceScreen
import com.qorehealth.android.ui.screens.GymSessionScreen
import com.qorehealth.android.ui.screens.HeartHealthScreen
import com.qorehealth.android.ui.screens.HomeScreen
import com.qorehealth.android.ui.screens.MoreScreen
import com.qorehealth.android.ui.screens.OnboardingScreen
import com.qorehealth.android.ui.screens.SleepScreen
import com.qorehealth.android.ui.screens.ToolsScreen
import com.qorehealth.android.ui.screens.WorkoutSummaryScreen
import com.qorehealth.android.ui.screens.WorkoutsScreen
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreHealthTheme
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.LiveWorkoutPhase

private enum class QoreDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("home", "Home", Icons.Rounded.Home),
    ACTIVITY("activity", "Activity", Icons.AutoMirrored.Rounded.DirectionsWalk),
    WORKOUTS("workouts", "Workouts", Icons.Rounded.FitnessCenter),
    TOOLS("tools", "Tools", Icons.Rounded.GridView),
    SLEEP("sleep", "Sleep", Icons.Rounded.Bedtime),
    DEVICE("device", "Device", Icons.Rounded.Watch),
    MORE("more", "Settings", Icons.Rounded.MoreHoriz)
}

private const val ROUTE_HEART_HEALTH = "heart_health"
private const val ROUTE_ACTIVE_WORKOUT = "active_workout"
private const val ROUTE_WORKOUT_SUMMARY = "workout_summary"
private const val ROUTE_GYM_SESSION = "gym_session"
private const val ROUTE_BODY_COMPOSITION = "body_composition"

@Composable
fun QoreAppRoot(
    viewModel: QoreViewModel,
    openWorkoutSignal: Int = 0,
    openGymSignal: Int = 0,
    openDeviceSignal: Int = 0
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val liveWorkout by viewModel.liveWorkout.collectAsStateWithLifecycle()
    val liveGym by viewModel.liveGym.collectAsStateWithLifecycle()
    val workoutDetails by viewModel.workoutDetails.collectAsStateWithLifecycle()
    val allExercises by viewModel.allExercises.collectAsStateWithLifecycle()
    val favouriteIds by viewModel.favouriteExerciseIds.collectAsStateWithLifecycle()
    val routines by viewModel.routines.collectAsStateWithLifecycle()
    val weeklyPlan by viewModel.weeklyPlan.collectAsStateWithLifecycle()
    val gymSessions by viewModel.gymSessions.collectAsStateWithLifecycle()
    val weightUnit by viewModel.weightUnit.collectAsStateWithLifecycle()
    val equipmentPlace by viewModel.equipmentPlace.collectAsStateWithLifecycle()
    val scheduleMode by viewModel.trainingScheduleMode.collectAsStateWithLifecycle()
    val customPlaces by viewModel.customPlaces.collectAsStateWithLifecycle()
    val activePlaceId by viewModel.activePlaceId.collectAsStateWithLifecycle()
    val noteMediaMap by viewModel.exerciseNoteMedia.collectAsStateWithLifecycle()
    val circuits by viewModel.circuits.collectAsStateWithLifecycle()
    val recoverySessions by viewModel.recoverySessions.collectAsStateWithLifecycle()
    val bodyMeasures by viewModel.bodyMeasures.collectAsStateWithLifecycle()
    val progressPhotos by viewModel.progressPhotos.collectAsStateWithLifecycle()
    val journalEntries by viewModel.journalEntries.collectAsStateWithLifecycle()
    val gymPasses by viewModel.gymPasses.collectAsStateWithLifecycle()
    val foodLogs by viewModel.todayFoodLogs.collectAsStateWithLifecycle()
    val waterMl by viewModel.todayWaterMl.collectAsStateWithLifecycle()
    val supplements by viewModel.supplements.collectAsStateWithLifecycle()
    val effortScale by viewModel.effortScale.collectAsStateWithLifecycle()
    val deloadPercent by viewModel.deloadPercent.collectAsStateWithLifecycle()
    val voiceCoachEnabled by viewModel.voiceCoachEnabled.collectAsStateWithLifecycle()
    val restSoundUri by viewModel.restSoundUri.collectAsStateWithLifecycle()
    val nutritionEnabled by viewModel.nutritionEnabled.collectAsStateWithLifecycle()
    val fastingStartMs by viewModel.fastingStartMs.collectAsStateWithLifecycle()
    val liveSensorStatus by viewModel.liveSensorStatus.collectAsStateWithLifecycle()
    val smartScaleState by viewModel.smartScaleState.collectAsStateWithLifecycle()
    val workoutLiveHr by viewModel.workoutLiveHr.collectAsStateWithLifecycle()
    val calcHeightCm by viewModel.calcHeightCm.collectAsStateWithLifecycle()
    val calcAge by viewModel.calcAge.collectAsStateWithLifecycle()
    val calcIsMale by viewModel.calcIsMale.collectAsStateWithLifecycle()
    val targetWeightKg by viewModel.targetWeightKg.collectAsStateWithLifecycle()
    val trainingGoalOverride by viewModel.trainingGoalOverride.collectAsStateWithLifecycle()
    val autoWeighInEnabled by viewModel.autoWeighInEnabled.collectAsStateWithLifecycle()
    val pendingCelebrationMedals by viewModel.pendingCelebrationMedals.collectAsStateWithLifecycle()
    val lowBatteryPrompt by viewModel.lowBatteryPrompt.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    var pendingRouteAfterOnboarding by remember { mutableStateOf<String?>(null) }
    var navMenuExpanded by remember { mutableStateOf(false) }

    val isFullScreenOverlay = currentRoute == ROUTE_HEART_HEALTH ||
        currentRoute == ROUTE_ACTIVE_WORKOUT ||
        currentRoute == ROUTE_WORKOUT_SUMMARY ||
        currentRoute == ROUTE_GYM_SESSION ||
        currentRoute == ROUTE_BODY_COMPOSITION

    LaunchedEffect(currentRoute) {
        navMenuExpanded = false
        if (state.toast?.tone == com.qorehealth.android.ui.components.ToastTone.INFO) {
            viewModel.clearToast()
        }
    }

    LaunchedEffect(state.onboardingCompleted, currentRoute) {
        val route = currentRoute ?: return@LaunchedEffect
        if (state.onboardingCompleted) {
            delay(450L)
            viewModel.maybeShowTutorialHint(route)
        }
    }

    LaunchedEffect(state.onboardingCompleted, liveWorkout.phase) {
        if (state.onboardingCompleted && liveWorkout.phase == LiveWorkoutPhase.SUMMARY && currentRoute != ROUTE_WORKOUT_SUMMARY) {
            navController.navigate(ROUTE_WORKOUT_SUMMARY) {
                popUpTo(ROUTE_ACTIVE_WORKOUT) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(state.onboardingCompleted, openWorkoutSignal) {
        if (state.onboardingCompleted && openWorkoutSignal > 0) {
            when {
                liveWorkout.isActive -> navController.navigate(ROUTE_ACTIVE_WORKOUT) { launchSingleTop = true }
                liveWorkout.phase == LiveWorkoutPhase.SUMMARY -> navController.navigate(ROUTE_WORKOUT_SUMMARY) { launchSingleTop = true }
            }
        }
    }

    LaunchedEffect(state.onboardingCompleted, openGymSignal) {
        if (state.onboardingCompleted && openGymSignal > 0 && liveGym.isActive) {
            navController.navigate(ROUTE_GYM_SESSION) { launchSingleTop = true }
        }
    }

    LaunchedEffect(state.onboardingCompleted, openDeviceSignal) {
        if (state.onboardingCompleted && openDeviceSignal > 0) {
            navController.navigate(QoreDestination.DEVICE.route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onAppResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.toast?.id) {
        val toast = state.toast
        if (toast != null) {
            delay(toast.durationMs)
            viewModel.clearToast()
        }
    }

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(state.onboardingCompleted, pendingRouteAfterOnboarding) {
        val target = pendingRouteAfterOnboarding
        if (state.onboardingCompleted && target != null) {
            navigateTab(target)
            pendingRouteAfterOnboarding = null
        }
    }

    QoreHealthTheme(
        themeMode = state.themeMode,
        useDynamicColor = state.dynamicColorEnabled
    ) {
        AnimatedContent(
            targetState = state.onboardingCompleted,
            transitionSpec = { fadeIn(tween(320)) togetherWith fadeOut(tween(240)) },
            label = "onboardingGate"
        ) { done ->
            if (!done) {
                OnboardingScreen(
                    initialGoals = state.goals,
                    onFinishPairBand = { goals ->
                        pendingRouteAfterOnboarding = QoreDestination.DEVICE.route
                        viewModel.completeOnboarding(goals = goals)
                    },
                    onFinishEmpty = { goals ->
                        pendingRouteAfterOnboarding = QoreDestination.HOME.route
                        viewModel.completeOnboarding(goals = goals)
                    }
                )
            } else {
                val colors = QoreTheme.colors
                val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                val hasMiniPill = (liveWorkout.isActive || liveGym.isActive) && !isFullScreenOverlay
                val tabBottomPadding = navBottomInset + if (hasMiniPill) 136.dp else 108.dp
                Scaffold(
                    containerColor = colors.canvas
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = innerPadding.calculateTopPadding())
                            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = QoreDestination.HOME.route,
                            enterTransition = {
                                if (targetState.destination.route == ROUTE_HEART_HEALTH) {
                                    fadeIn(QoreMotion.effectsEnter()) + slideInHorizontally(QoreMotion.spatialDefault()) { it / 10 }
                                } else {
                                    fadeIn(QoreMotion.effectsDefault(160))
                                }
                            },
                            exitTransition = {
                                if (targetState.destination.route == ROUTE_HEART_HEALTH) {
                                    fadeOut(tween(140)) + slideOutHorizontally(QoreMotion.spatialDefault()) { -it / 14 }
                                } else {
                                    fadeOut(tween(120))
                                }
                            },
                            popEnterTransition = {
                                if (initialState.destination.route == ROUTE_HEART_HEALTH) {
                                    fadeIn(QoreMotion.effectsEnter()) + slideInHorizontally(QoreMotion.spatialDefault()) { -it / 14 }
                                } else {
                                    fadeIn(QoreMotion.effectsDefault(160))
                                }
                            },
                            popExitTransition = {
                                if (initialState.destination.route == ROUTE_HEART_HEALTH) {
                                    fadeOut(tween(140)) + slideOutHorizontally(QoreMotion.spatialDefault()) { it / 10 }
                                } else {
                                    fadeOut(tween(120))
                                }
                            }
                        ) {
                            composable(QoreDestination.HOME.route) {
                                HomeScreen(
                                    state = state,
                                    bottomContentPadding = tabBottomPadding,
                                    onNavigateActivity = { navigateTab(QoreDestination.ACTIVITY.route) },
                                    onNavigateHeart = { navController.navigate(ROUTE_HEART_HEALTH) },
                                    onNavigateSleep = { navigateTab(QoreDestination.SLEEP.route) },
                                    onNavigateDevice = { navigateTab(QoreDestination.DEVICE.route) }
                                )
                            }
                            composable(QoreDestination.ACTIVITY.route) {
                                val isLandscape = rememberIsLandscape()
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                                    Box(if (isLandscape) Modifier.widthIn(max = 860.dp).fillMaxSize() else Modifier.fillMaxSize()) {
                                        ActivityScreen(
                                            state = state,
                                            workoutDetails = workoutDetails,
                                            bottomContentPadding = tabBottomPadding,
                                            onSelectRange = viewModel::setActivityRange,
                                            onSelectDate = viewModel::selectDate,
                                            onLogWorkout = viewModel::logManualWorkout,
                                            onLogSteps = viewModel::logManualSteps
                                        )
                                    }
                                }
                            }
                            composable(QoreDestination.WORKOUTS.route) {
                                WorkoutsScreen(
                                    todayDate = state.todayDate,
                                    weightUnit = weightUnit,
                                    equipmentPlace = equipmentPlace,
                                    scheduleMode = scheduleMode,
                                    exercises = allExercises,
                                    favouriteIds = favouriteIds,
                                    routines = routines,
                                    weeklyPlan = weeklyPlan,
                                    gymSessions = gymSessions,
                                    allWorkouts = state.workouts,
                                    workoutDetails = workoutDetails,
                                    hasStepSensor = viewModel.hasStepSensor(),
                                    hasLocationPermission = viewModel.hasLocationPermission(),
                                    hasActivityPermission = viewModel.hasActivityRecognitionPermission(),
                                    bottomContentPadding = tabBottomPadding,
                                    onSetWeightUnit = viewModel::setWeightUnit,
                                    onSetEquipmentPlace = viewModel::setEquipmentPlace,
                                    onSetScheduleMode = viewModel::setScheduleMode,
                                    onStartRoutine = { routine ->
                                        viewModel.startRoutineSession(routine)
                                        navController.navigate(ROUTE_GYM_SESSION) { launchSingleTop = true }
                                    },
                                    onStartMuscleFocus = { muscles ->
                                        viewModel.startMuscleFocusSession(muscles)
                                        navController.navigate(ROUTE_GYM_SESSION) { launchSingleTop = true }
                                    },
                                    onStartEmptyStrength = {
                                        viewModel.startEmptyStrengthSession()
                                        navController.navigate(ROUTE_GYM_SESSION) { launchSingleTop = true }
                                    },
                                    onStartCardio = { category, goal, trackGps, trackSteps, useCountdown ->
                                        viewModel.startLiveWorkout(category, goal, trackGps, trackSteps, useCountdown)
                                        navController.navigate(ROUTE_ACTIVE_WORKOUT) { launchSingleTop = true }
                                    },
                                    onOpenActivity = { navigateTab(QoreDestination.ACTIVITY.route) },
                                    onOpenTools = { navigateTab(QoreDestination.TOOLS.route) },
                                    onToggleFavourite = viewModel::toggleExerciseFavourite,
                                    onAddCustomExercise = viewModel::addCustomExercise,
                                    onSaveRoutine = viewModel::saveRoutine,
                                    onDeleteRoutine = viewModel::deleteRoutine,
                                    onDeleteGymSession = viewModel::deleteGymSession,
                                    onSetWeeklyPlanDay = viewModel::setWeeklyPlanDay,
                                    customPlaces = customPlaces,
                                    activePlaceId = activePlaceId,
                                    noteMediaMap = noteMediaMap,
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
                                    nutritionEnabled = nutritionEnabled,
                                    fastingStartMs = fastingStartMs,
                                    calcHeightCm = calcHeightCm,
                                    calcAge = calcAge,
                                    calcIsMale = calcIsMale,
                                    targetWeightKg = targetWeightKg,
                                    trainingGoalOverride = trainingGoalOverride,
                                    onSetTrainingGoalOverride = viewModel::setTrainingGoalOverride,
                                    onOpenBodyComposition = {
                                        navController.navigate(ROUTE_BODY_COMPOSITION) { launchSingleTop = true }
                                    },
                                    onSaveCalcProfile = viewModel::setCalcProfile,
                                    onImportProgram = viewModel::importProgramTemplate,
                                    onSetActivePlaceId = viewModel::setActivePlaceId,
                                    onSavePlace = viewModel::saveCustomPlace,
                                    onDeletePlace = viewModel::deleteCustomPlace,
                                    onSaveNoteMedia = viewModel::saveExerciseNoteMedia,
                                    onSaveCircuit = viewModel::saveCircuit,
                                    onDeleteCircuit = viewModel::deleteCircuit,
                                    onSaveRecovery = viewModel::saveRecoverySession,
                                    onSaveBodyMeasure = viewModel::saveBodyMeasure,
                                    onDeleteBodyMeasure = viewModel::deleteBodyMeasure,
                                    onSaveProgressPhoto = viewModel::saveProgressPhoto,
                                    onDeleteProgressPhoto = viewModel::deleteProgressPhoto,
                                    onSaveJournal = viewModel::saveJournalEntry,
                                    onDeleteJournal = viewModel::deleteJournalEntry,
                                    onSaveGymPass = viewModel::saveGymPass,
                                    onDeleteGymPass = viewModel::deleteGymPass,
                                    onSetEffortScale = viewModel::setEffortScale,
                                    onSetDeloadPercent = viewModel::setDeloadPercent,
                                    onSetVoiceCoach = viewModel::setVoiceCoachEnabled,
                                    onSetRestSoundUri = viewModel::setRestSoundUri,
                                    onAddFood = viewModel::addFoodLog,
                                    onDeleteFood = viewModel::deleteFoodLog,
                                    onAddWater = viewModel::addWaterMl,
                                    onSaveSupplement = viewModel::saveSupplement,
                                    onToggleSupplement = viewModel::toggleSupplementTaken,
                                    onDeleteSupplement = viewModel::deleteSupplement,
                                    onSetFastingStart = viewModel::setFastingStartMs,
                                    onParseMealText = viewModel::parseAndAddMealText,
                                    onBuildBackup = viewModel::buildFullBackupBundle,
                                    onRestoreZip = viewModel::restoreFullBackup,
                                    onImportSessions = viewModel::importParsedSessions,
                                    onImportGpxRoute = viewModel::importGpxRoute,
                                    onShowToast = viewModel::notifyMessage
                                )
                            }
                            composable(QoreDestination.TOOLS.route) {
                                ToolsScreen(
                                    todayDate = state.todayDate,
                                    weightUnit = weightUnit,
                                    exercises = allExercises,
                                    weeklyPlan = weeklyPlan,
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
                                    nutritionEnabled = nutritionEnabled,
                                    fastingStartMs = fastingStartMs,
                                    calcHeightCm = calcHeightCm,
                                    calcAge = calcAge,
                                    calcIsMale = calcIsMale,
                                    bottomContentPadding = tabBottomPadding,
                                    onSaveCalcProfile = viewModel::setCalcProfile,
                                    onImportProgram = viewModel::importProgramTemplate,
                                    onSetActivePlaceId = viewModel::setActivePlaceId,
                                    onSavePlace = viewModel::saveCustomPlace,
                                    onDeletePlace = viewModel::deleteCustomPlace,
                                    onSaveCircuit = viewModel::saveCircuit,
                                    onDeleteCircuit = viewModel::deleteCircuit,
                                    onSaveRecovery = viewModel::saveRecoverySession,
                                    onSaveBodyMeasure = viewModel::saveBodyMeasure,
                                    onDeleteBodyMeasure = viewModel::deleteBodyMeasure,
                                    onSaveProgressPhoto = viewModel::saveProgressPhoto,
                                    onDeleteProgressPhoto = viewModel::deleteProgressPhoto,
                                    onSaveJournal = viewModel::saveJournalEntry,
                                    onDeleteJournal = viewModel::deleteJournalEntry,
                                    onSaveGymPass = viewModel::saveGymPass,
                                    onDeleteGymPass = viewModel::deleteGymPass,
                                    onSetEffortScale = viewModel::setEffortScale,
                                    onSetDeloadPercent = viewModel::setDeloadPercent,
                                    onSetVoiceCoach = viewModel::setVoiceCoachEnabled,
                                    onSetRestSoundUri = viewModel::setRestSoundUri,
                                    onAddFood = viewModel::addFoodLog,
                                    onDeleteFood = viewModel::deleteFoodLog,
                                    onAddWater = viewModel::addWaterMl,
                                    onSaveSupplement = viewModel::saveSupplement,
                                    onToggleSupplement = viewModel::toggleSupplementTaken,
                                    onDeleteSupplement = viewModel::deleteSupplement,
                                    onSetFastingStart = viewModel::setFastingStartMs,
                                    onParseMealText = viewModel::parseAndAddMealText,
                                    onBuildBackup = viewModel::buildFullBackupBundle,
                                    onRestoreZip = viewModel::restoreFullBackup,
                                    onImportSessions = viewModel::importParsedSessions,
                                    onImportGpxRoute = viewModel::importGpxRoute,
                                    onOpenBodyComposition = {
                                        navController.navigate(ROUTE_BODY_COMPOSITION) { launchSingleTop = true }
                                    },
                                    onShowToast = viewModel::notifyMessage
                                )
                            }
                            composable(ROUTE_GYM_SESSION) {
                                GymSessionScreen(
                                    state = liveGym,
                                    weightUnit = weightUnit,
                                    liveHr = workoutLiveHr,
                                    userAgeYears = calcAge,
                                    effortScale = effortScale,
                                    noteMediaMap = noteMediaMap,
                                    allExercises = allExercises,
                                    history = gymSessions,
                                    onMinimize = { navController.popBackStack() },
                                    onTogglePause = viewModel::toggleGymPause,
                                    onRetryHr = viewModel::requestWorkoutHeartRateNow,
                                    onConnectDevice = {
                                        navController.navigate(QoreDestination.DEVICE.route) {
                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    onSelectExercise = viewModel::selectGymExercise,
                                    onAddExercise = viewModel::addGymExercise,
                                    onSwapExercise = viewModel::swapGymExercise,
                                    onRemoveExercise = viewModel::removeGymExercise,
                                    onToggleSuperset = viewModel::toggleGymSuperset,
                                    onAddSet = viewModel::addGymSet,
                                    onRemoveSet = viewModel::removeGymSet,
                                    onUpdateSet = viewModel::updateGymSet,
                                    onToggleSetComplete = viewModel::toggleGymSetComplete,
                                    onAdjustRest = viewModel::adjustGymRest,
                                    onSetRestPreset = viewModel::setGymRestPreset,
                                    onSkipRest = viewModel::skipGymRest,
                                    onFinish = { notes ->
                                        viewModel.finishGymSession(notes)
                                        navController.popBackStack()
                                    },
                                    onDiscard = {
                                        viewModel.discardGymSession()
                                        navController.popBackStack()
                                    }
                                )
                            }
                            composable(ROUTE_ACTIVE_WORKOUT) {
                                ActiveWorkoutScreen(
                                    state = liveWorkout,
                                    liveHr = workoutLiveHr,
                                    userAgeYears = calcAge,
                                    liveTelemetry = state.liveTelemetry,
                                    onMinimize = { navController.popBackStack() },
                                    onSkipCountdown = viewModel::skipWorkoutCountdown,
                                    onTogglePause = viewModel::toggleWorkoutPause,
                                    onLap = viewModel::recordWorkoutLap,
                                    onToggleLock = viewModel::toggleWorkoutLock,
                                    onRetryHr = viewModel::requestWorkoutHeartRateNow,
                                    onConnectDevice = {
                                        navController.navigate(QoreDestination.DEVICE.route) {
                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    onFinish = viewModel::finishWorkoutToSummary
                                )
                            }
                            composable(ROUTE_WORKOUT_SUMMARY) {
                                WorkoutSummaryScreen(
                                    state = liveWorkout,
                                    onSave = { title, kcal ->
                                        viewModel.saveWorkoutSummary(title, kcal)
                                        navController.popBackStack()
                                    },
                                    onDiscard = {
                                        viewModel.discardLiveWorkout()
                                        navController.popBackStack()
                                    }
                                )
                            }
                            composable(ROUTE_BODY_COMPOSITION) {
                                BodyCompositionScreen(
                                    measures = bodyMeasures,
                                    smartScaleState = smartScaleState,
                                    ageYears = calcAge,
                                    heightCm = calcHeightCm,
                                    isMale = calcIsMale,
                                    targetWeightKg = targetWeightKg,
                                    trainingGoalOverride = trainingGoalOverride,
                                    autoWeighInEnabled = autoWeighInEnabled,
                                    onToggleAutoWeighIn = viewModel::setAutoWeighInEnabled,
                                    routines = routines,
                                    exercises = allExercises,
                                    equipmentPlace = equipmentPlace,
                                    onBack = { navController.popBackStack() },
                                    onStartWeighIn = viewModel::startScaleWeighIn,
                                    onStopWeighIn = viewModel::stopScaleWeighIn,
                                    onSaveWeighIn = viewModel::saveScaleWeighIn,
                                    onUpdateProfile = viewModel::setCalcProfile,
                                    onSetTargetWeight = viewModel::setTargetWeightKg,
                                    onOpenWorkouts = {
                                        navController.navigate(QoreDestination.WORKOUTS.route) {
                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                )
                            }
                            composable(ROUTE_HEART_HEALTH) {
                                HeartHealthScreen(
                                    state = state,
                                    liveSensor = liveSensorStatus,
                                    onBack = { navController.popBackStack() },
                                    onSelectRange = viewModel::setHeartRange,
                                    onSelectDate = viewModel::selectDate,
                                    onCheckHeartRate = viewModel::startManualHeartRateCheck,
                                    onCheckSpo2 = viewModel::startManualSpo2Check,
                                    onStopLiveCheck = viewModel::stopManualVitalCheck
                                )
                            }
                            composable(QoreDestination.SLEEP.route) {
                                SleepScreen(
                                    state = state,
                                    bottomContentPadding = tabBottomPadding,
                                    onSelectRange = viewModel::setSleepRange,
                                    onSelectDate = viewModel::selectDate
                                )
                            }
                            composable(QoreDestination.DEVICE.route) {
                                DeviceScreen(
                                    state = state,
                                    smartScaleState = smartScaleState,
                                    bottomContentPadding = tabBottomPadding,
                                    onStartScan = viewModel::startBleScan,
                                    onStopScan = viewModel::stopBleScan,
                                    onStartScaleWeighIn = viewModel::startScaleWeighIn,
                                    onStopScaleWeighIn = viewModel::stopScaleWeighIn,
                                    onOpenBodyComposition = {
                                        navController.navigate(ROUTE_BODY_COMPOSITION) { launchSingleTop = true }
                                    },
                                    onConnectDevice = viewModel::connectDevice,
                                    onReconnectDevice = viewModel::reconnectPairedDevice,
                                    onDisconnectDevice = viewModel::disconnectDevice,
                                    onUnpairDevice = viewModel::unpairDevice,
                                    onReadStandardInfo = viewModel::readStandardDeviceInfo,
                                    onClearBleError = viewModel::clearBleError,
                                    onShowError = viewModel::notifyError
                                )
                            }
                            composable(QoreDestination.MORE.route) {
                                MoreScreen(
                                    state = state,
                                    weightUnit = weightUnit,
                                    equipmentPlace = equipmentPlace,
                                    nutritionEnabled = nutritionEnabled,
                                    bottomContentPadding = tabBottomPadding,
                                    onNavigateHeart = { navController.navigate(ROUTE_HEART_HEALTH) },
                                    onToggleDynamicColor = viewModel::setDynamicColorEnabled,
                                    onSelectTheme = viewModel::setThemeMode,
                                    onSetWeightUnit = viewModel::setWeightUnit,
                                    onSetEquipmentPlace = viewModel::setEquipmentPlace,
                                    onToggleNutrition = viewModel::setNutritionEnabled,
                                    onToggleBackgroundSync = viewModel::setBackgroundSyncEnabled,
                                    onUpdateGoals = viewModel::updateGoals,
                                    onUpdateReminders = viewModel::updateReminderPrefs,
                                    onReplayOnboarding = viewModel::reopenOnboarding,
                                    onCheckForUpdates = viewModel::checkForUpdates,
                                    onDownloadUpdate = viewModel::downloadUpdate,
                                    onCancelUpdateDownload = viewModel::cancelUpdateDownload,
                                    onDismissUpdateSheet = viewModel::resetUpdateState,
                                    onShowToast = viewModel::notifyMessage,
                                    onShowError = viewModel::notifyError,
                                    onExportJson = viewModel::exportHealthJson,
                                    onExportCsv = viewModel::exportHealthCsv,
                                    onDeleteAllData = viewModel::deleteAllData
                                )
                            }
                        }

                        // Mini-pill sits BELOW the nav menu scrim so opening the menu cleanly dims it.
                        AnimatedVisibility(
                            visible = hasMiniPill,
                            enter = slideInVertically(QoreMotion.spatialDefault()) { it / 2 } + fadeIn(QoreMotion.effectsEnter()),
                            exit = slideOutVertically(tween(140)) { it / 2 } + fadeOut(tween(120)),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(bottom = 16.dp)
                        ) {
                            if (liveWorkout.isActive) {
                                ActiveWorkoutMiniPill(
                                    state = liveWorkout,
                                    liveHeartRateBpm = workoutLiveHr.currentBpm,
                                    onOpen = {
                                        navController.navigate(ROUTE_ACTIVE_WORKOUT) { launchSingleTop = true }
                                    },
                                    onTogglePause = viewModel::toggleWorkoutPause
                                )
                            } else if (liveGym.isActive) {
                                ActiveGymMiniPill(
                                    state = liveGym,
                                    liveHeartRateBpm = workoutLiveHr.currentBpm,
                                    onOpen = {
                                        navController.navigate(ROUTE_GYM_SESSION) { launchSingleTop = true }
                                    },
                                    onTogglePause = viewModel::toggleGymPause
                                )
                            }
                        }

                        BackHandler(enabled = navMenuExpanded && !isFullScreenOverlay) {
                            navMenuExpanded = false
                        }

                        AnimatedVisibility(
                            visible = navMenuExpanded && !isFullScreenOverlay,
                            enter = fadeIn(tween(160)),
                            exit = fadeOut(tween(130))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(colors.canvas.copy(alpha = 0.52f))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = { navMenuExpanded = false }
                                    )
                            )
                        }

                        if (!isFullScreenOverlay) {
                            FloatingExpressiveNavPill(
                                currentRoute = currentRoute,
                                expanded = navMenuExpanded,
                                onToggleExpanded = { navMenuExpanded = it },
                                onSelect = { route ->
                                    navMenuExpanded = false
                                    navigateTab(route)
                                },
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .navigationBarsPadding()
                                    .padding(end = 18.dp, bottom = 16.dp)
                            )
                        }

                        AnimatedVisibility(
                            visible = state.toast != null && !navMenuExpanded,
                            enter = slideInVertically(QoreMotion.spatialDefault()) { it / 3 } + fadeIn(QoreMotion.effectsEnter()),
                            exit = slideOutVertically(tween(150)) { it / 4 } + fadeOut(tween(130)),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(
                                    start = 18.dp,
                                    end = 18.dp,
                                    bottom = if (!isFullScreenOverlay) 88.dp else 20.dp
                                )
                        ) {
                            state.toast?.let { toast ->
                                ExpressiveFloatingToast(
                                    toast = toast,
                                    onDismiss = viewModel::clearToast
                                )
                            }
                        }

                        pendingCelebrationMedals.firstOrNull()?.let { medal ->
                            MedalCelebrationDialog(
                                badge = medal,
                                isNewUnlock = true,
                                onDismiss = { viewModel.dismissCelebrationMedal(medal.id) }
                            )
                        }

                        if (pendingCelebrationMedals.isEmpty()) {
                            lowBatteryPrompt?.let { prompt ->
                                LowBatteryPromptDialog(
                                    prompt = prompt,
                                    onOpenDevice = {
                                        viewModel.dismissLowBatteryPrompt()
                                        navigateTab(QoreDestination.DEVICE.route)
                                    },
                                    onDismiss = viewModel::dismissLowBatteryPrompt
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingExpressiveNavPill(
    currentRoute: String?,
    expanded: Boolean,
    onToggleExpanded: (Boolean) -> Unit,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = QoreTheme.colors
    val isDarkBar = colors.canvas.red * 0.299f + colors.canvas.green * 0.587f + colors.canvas.blue * 0.114f < 0.5f
    val activeDest = QoreDestination.entries.firstOrNull { it.route == currentRoute } ?: QoreDestination.HOME
    val triggerBg by animateColorAsState(
        targetValue = if (expanded) {
            if (isDarkBar) colors.surfaceHighest else colors.card
        } else {
            colors.accentPrimary
        },
        animationSpec = QoreMotion.effectsDefault(180),
        label = "navTriggerBg"
    )
    val triggerTint by animateColorAsState(
        targetValue = if (expanded) colors.textPrimary else colors.onAccentPrimary,
        animationSpec = QoreMotion.effectsDefault(180),
        label = "navTriggerTint"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(QoreMotion.effectsEnter()) +
                slideInVertically(QoreMotion.spatialDefault()) { it / 4 } +
                scaleIn(QoreMotion.spatialDefault(), initialScale = 0.90f, transformOrigin = TransformOrigin(1f, 1f)),
            exit = fadeOut(tween(130)) +
                slideOutVertically(tween(130)) { it / 5 } +
                scaleOut(tween(130), targetScale = 0.92f, transformOrigin = TransformOrigin(1f, 1f))
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = if (isDarkBar) colors.surfaceHighest else colors.card,
                border = androidx.compose.foundation.BorderStroke(
                    width = 1.dp,
                    color = colors.textPrimary.copy(alpha = if (isDarkBar) 0.08f else 0.06f)
                ),
                shadowElevation = 12.dp
            ) {
                val isLandscapeMenu = rememberIsLandscape()
                Column(
                    modifier = Modifier
                        .width(if (isLandscapeMenu) 324.dp else 192.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val cols = if (isLandscapeMenu) 2 else 1
                    QoreDestination.entries.chunked(cols).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            rowItems.forEach { dest ->
                                val selected = currentRoute == dest.route
                                val rowBg by animateColorAsState(
                                    targetValue = if (selected) colors.accentPrimary else Color.Transparent,
                                    animationSpec = QoreMotion.effectsDefault(180),
                                    label = "navRowBg"
                                )
                                val rowTint by animateColorAsState(
                                    targetValue = if (selected) colors.onAccentPrimary else colors.textPrimary,
                                    animationSpec = QoreMotion.effectsDefault(180),
                                    label = "navRowTint"
                                )

                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(ExpressiveShapes.Pill)
                                        .background(rowBg)
                                        .clickable { onSelect(dest.route) }
                                        .padding(
                                            horizontal = if (isLandscapeMenu) 12.dp else 16.dp,
                                            vertical = if (isLandscapeMenu) 9.dp else 11.dp
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = dest.icon,
                                        contentDescription = null,
                                        tint = rowTint,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = rowTint,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            repeat(cols - rowItems.size) {
                                Box(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        Surface(
            onClick = { onToggleExpanded(!expanded) },
            modifier = Modifier.size(58.dp),
            shape = ExpressiveShapes.Pill,
            color = triggerBg,
            border = if (expanded) {
                androidx.compose.foundation.BorderStroke(
                    width = 1.dp,
                    color = colors.textPrimary.copy(alpha = if (isDarkBar) 0.10f else 0.08f)
                )
            } else {
                null
            },
            shadowElevation = 10.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                AnimatedContent(
                    targetState = if (expanded) Icons.Rounded.Close else activeDest.icon,
                    transitionSpec = {
                        (fadeIn(tween(140)) + scaleIn(tween(140), 0.85f)) togetherWith
                            (fadeOut(tween(110)) + scaleOut(tween(110), 0.85f))
                    },
                    label = "navTriggerIcon"
                ) { icon ->
                    Icon(
                        imageVector = icon,
                        contentDescription = if (expanded) "Close navigation" else "Open navigation, ${activeDest.label}",
                        tint = triggerTint,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LowBatteryPromptDialog(
    prompt: QoreViewModel.LowBatteryPrompt,
    onOpenDevice: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = QoreTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceLow,
        shape = RoundedCornerShape(28.dp),
        icon = {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(ScallopCookieShape(lobes = 9, depthFraction = 0.09f))
                    .background(colors.heartAccent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.BatteryAlert,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${prompt.percent}%",
                    style = MaterialTheme.typography.displaySmall,
                    color = colors.heartAccent
                )
                Text(
                    text = if (prompt.isCritical) "Critical battery" else "Low battery",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary
                )
            }
        },
        text = {
            Text(
                text = "${prompt.deviceName} is running low. Charge it soon to keep tracking your steps, vitals, and sleep.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onOpenDevice,
                shape = ExpressiveShapes.Pill,
                colors = ButtonDefaults.buttonColors(containerColor = colors.heartAccent, contentColor = Color.White)
            ) {
                Text("Open Device")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Got it", color = colors.textPrimary)
            }
        }
    )
}
