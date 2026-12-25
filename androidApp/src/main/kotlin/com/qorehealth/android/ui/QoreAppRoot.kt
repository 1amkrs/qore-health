package com.qorehealth.android.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import kotlinx.coroutines.delay
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.graphicsLayer
import com.qorehealth.android.ui.components.QoreMotion
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.qorehealth.android.ui.components.ExpressiveFloatingToast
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.qorehealth.android.ui.screens.ActivityScreen
import com.qorehealth.android.ui.screens.DeviceScreen
import com.qorehealth.android.ui.screens.HeartHealthScreen
import com.qorehealth.android.ui.screens.HomeScreen
import com.qorehealth.android.ui.screens.MoreScreen
import com.qorehealth.android.ui.screens.OnboardingScreen
import com.qorehealth.android.ui.screens.SleepScreen
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreHealthTheme
import com.qorehealth.android.ui.theme.QoreTheme

private enum class QoreDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("home", "Home", Icons.Rounded.Home),
    ACTIVITY("activity", "Activity", Icons.AutoMirrored.Rounded.DirectionsWalk),
    SLEEP("sleep", "Sleep", Icons.Rounded.Bedtime),
    DEVICE("device", "Device", Icons.Rounded.Watch),
    MORE("more", "Settings", Icons.Rounded.MoreHoriz)
}

private const val ROUTE_HEART_HEALTH = "heart_health"

@Composable
fun QoreAppRoot(viewModel: QoreViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    var pendingRouteAfterOnboarding by remember { mutableStateOf<String?>(null) }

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
        if (state.toast != null) {
            delay(2_800L)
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
                Scaffold(
                    containerColor = colors.canvas
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = innerPadding.calculateTopPadding())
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
                                    onNavigateActivity = { navigateTab(QoreDestination.ACTIVITY.route) },
                                    onNavigateHeart = { navController.navigate(ROUTE_HEART_HEALTH) },
                                    onNavigateSleep = { navigateTab(QoreDestination.SLEEP.route) },
                                    onNavigateDevice = { navigateTab(QoreDestination.DEVICE.route) }
                                )
                            }
                            composable(QoreDestination.ACTIVITY.route) {
                                ActivityScreen(
                                    state = state,
                                    onSelectRange = viewModel::setActivityRange,
                                    onSelectDate = viewModel::selectDate
                                )
                            }
                            composable(ROUTE_HEART_HEALTH) {
                                HeartHealthScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onSelectRange = viewModel::setHeartRange
                                )
                            }
                            composable(QoreDestination.SLEEP.route) {
                                SleepScreen(
                                    state = state,
                                    onSelectRange = viewModel::setSleepRange
                                )
                            }
                            composable(QoreDestination.DEVICE.route) {
                                DeviceScreen(
                                    state = state,
                                    onStartScan = viewModel::startBleScan,
                                    onStopScan = viewModel::stopBleScan,
                                    onConnectDevice = viewModel::connectDevice,
                                    onDisconnectDevice = viewModel::disconnectDevice,
                                    onUnpairDevice = viewModel::unpairDevice,
                                    onReadStandardInfo = viewModel::readStandardDeviceInfo,
                                    onExportGattJson = viewModel::exportGattDumpJson,
                                    onClearBleError = viewModel::clearBleError,
                                    onShowError = viewModel::notifyError
                                )
                            }
                            composable(QoreDestination.MORE.route) {
                                MoreScreen(
                                    state = state,
                                    onNavigateHeart = { navController.navigate(ROUTE_HEART_HEALTH) },
                                    onToggleDynamicColor = viewModel::setDynamicColorEnabled,
                                    onSelectTheme = viewModel::setThemeMode,
                                    onToggleBackgroundSync = viewModel::setBackgroundSyncEnabled,
                                    onUpdateGoals = viewModel::updateGoals,
                                    onReplayOnboarding = viewModel::reopenOnboarding,
                                    onSyncHealthConnect = { viewModel.syncHealthConnect(showEmptyToast = true) },
                                    onHealthConnectPermissionsResult = viewModel::onHealthConnectPermissionsResult,
                                    onUpdateHealthConnectPrefs = viewModel::updateHealthConnectPrefs,
                                    onOpenHealthConnectSettings = viewModel::openHealthConnectSettings,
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

                        if (currentRoute != ROUTE_HEART_HEALTH) {
                            FloatingExpressiveNavBar(
                                currentRoute = currentRoute,
                                onSelect = ::navigateTab,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }

                        AnimatedVisibility(
                            visible = state.toast != null,
                            enter = slideInVertically(QoreMotion.spatialDefault()) { it / 3 } + fadeIn(QoreMotion.effectsEnter()),
                            exit = slideOutVertically(tween(150)) { it / 4 } + fadeOut(tween(130)),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(
                                    start = 18.dp,
                                    end = 18.dp,
                                    bottom = if (currentRoute != ROUTE_HEART_HEALTH) 96.dp else 20.dp
                                )
                        ) {
                            state.toast?.let { toast ->
                                ExpressiveFloatingToast(
                                    toast = toast,
                                    onDismiss = viewModel::clearToast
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
private fun FloatingExpressiveNavBar(
    currentRoute: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = QoreTheme.colors
    val isDarkBar = colors.canvas.red * 0.299f + colors.canvas.green * 0.587f + colors.canvas.blue * 0.114f < 0.5f
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
        color = if (isDarkBar) colors.surfaceHighest else colors.card,
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = colors.textPrimary.copy(alpha = if (isDarkBar) 0.08f else 0.06f)
        ),
        shadowElevation = 10.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QoreDestination.entries.forEach { dest ->
                val selected = currentRoute == dest.route
                val pillBg by animateColorAsState(
                    targetValue = if (selected) colors.accentPrimary else colors.card.copy(alpha = 0f),
                    animationSpec = QoreMotion.effectsDefault(220),
                    label = "navPillBg"
                )
                val iconTint by animateColorAsState(
                    targetValue = if (selected) colors.onAccentPrimary else colors.textSecondary,
                    animationSpec = QoreMotion.effectsDefault(220),
                    label = "navIconTint"
                )
                val labelTint by animateColorAsState(
                    targetValue = if (selected) colors.textPrimary else colors.textSecondary,
                    animationSpec = QoreMotion.effectsDefault(220),
                    label = "navLabelTint"
                )
                val indicatorWidth by animateDpAsState(
                    targetValue = if (selected) 56.dp else 36.dp,
                    animationSpec = QoreMotion.spatialDefault(),
                    label = "navIndicatorW"
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (selected) 1.03f else 0.98f,
                    animationSpec = QoreMotion.spatialDefault(),
                    label = "navIconScale"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(dest.route) }
                        )
                        .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = indicatorWidth, height = 32.dp)
                            .clip(ExpressiveShapes.Pill)
                            .background(pillBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = dest.icon,
                            contentDescription = dest.label,
                            tint = iconTint,
                            modifier = Modifier
                                .size(21.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                    }
                    Text(
                        text = dest.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = labelTint,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
            }
        }
    }
}
