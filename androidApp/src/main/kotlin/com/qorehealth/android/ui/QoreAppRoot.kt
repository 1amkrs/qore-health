package com.qorehealth.android.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
    val snackbarHostState = remember { SnackbarHostState() }
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    var pendingRouteAfterOnboarding by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(state.statusToast) {
        val msg = state.statusToast ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearToast()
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
                        viewModel.completeOnboarding(goals = goals, enableSampleData = false)
                    },
                    onFinishSampleData = { goals ->
                        pendingRouteAfterOnboarding = QoreDestination.HOME.route
                        viewModel.completeOnboarding(goals = goals, enableSampleData = true)
                    },
                    onFinishEmpty = { goals ->
                        pendingRouteAfterOnboarding = QoreDestination.HOME.route
                        viewModel.completeOnboarding(goals = goals, enableSampleData = false)
                    }
                )
            } else {
                val colors = QoreTheme.colors
                Scaffold(
                    containerColor = colors.canvas,
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.padding(bottom = if (currentRoute != ROUTE_HEART_HEALTH) 88.dp else 12.dp)
                        )
                    }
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
                                    fadeIn(QoreMotion.effectsEnter()) + slideInHorizontally(QoreMotion.spatialDefault()) { it / 4 }
                                } else {
                                    fadeIn(QoreMotion.effectsEnter()) + scaleIn(QoreMotion.spatialDefault(), initialScale = 0.96f)
                                }
                            },
                            exitTransition = {
                                if (targetState.destination.route == ROUTE_HEART_HEALTH) {
                                    fadeOut(tween(180)) + slideOutHorizontally(QoreMotion.spatialDefault()) { -it / 6 }
                                } else {
                                    fadeOut(tween(150)) + scaleOut(tween(150), targetScale = 0.98f)
                                }
                            },
                            popEnterTransition = {
                                if (initialState.destination.route == ROUTE_HEART_HEALTH) {
                                    fadeIn(QoreMotion.effectsEnter()) + slideInHorizontally(QoreMotion.spatialDefault()) { -it / 6 }
                                } else {
                                    fadeIn(QoreMotion.effectsEnter()) + scaleIn(QoreMotion.spatialDefault(), initialScale = 0.96f)
                                }
                            },
                            popExitTransition = {
                                if (initialState.destination.route == ROUTE_HEART_HEALTH) {
                                    fadeOut(tween(180)) + slideOutHorizontally(QoreMotion.spatialDefault()) { it / 4 }
                                } else {
                                    fadeOut(tween(150)) + scaleOut(tween(150), targetScale = 0.98f)
                                }
                            }
                        ) {
                            composable(QoreDestination.HOME.route) {
                                HomeScreen(
                                    state = state,
                                    onNavigateActivity = { navigateTab(QoreDestination.ACTIVITY.route) },
                                    onNavigateHeart = { navController.navigate(ROUTE_HEART_HEALTH) },
                                    onNavigateSleep = { navigateTab(QoreDestination.SLEEP.route) },
                                    onNavigateDevice = { navigateTab(QoreDestination.DEVICE.route) },
                                    onNavigateMore = { navigateTab(QoreDestination.MORE.route) },
                                    onEnableDemoPreview = { viewModel.setDemoModeEnabled(true) }
                                )
                            }
                            composable(QoreDestination.ACTIVITY.route) {
                                ActivityScreen(
                                    state = state,
                                    onSelectRange = viewModel::setActivityRange,
                                    onSelectDate = viewModel::selectDate,
                                    onNavigateMore = { navigateTab(QoreDestination.MORE.route) },
                                    onEnableDemoPreview = { viewModel.setDemoModeEnabled(true) }
                                )
                            }
                            composable(ROUTE_HEART_HEALTH) {
                                HeartHealthScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onSelectRange = viewModel::setHeartRange,
                                    onNavigateMore = { navigateTab(QoreDestination.MORE.route) },
                                    onEnableDemoPreview = { viewModel.setDemoModeEnabled(true) }
                                )
                            }
                            composable(QoreDestination.SLEEP.route) {
                                SleepScreen(
                                    state = state,
                                    onSelectRange = viewModel::setSleepRange,
                                    onNavigateMore = { navigateTab(QoreDestination.MORE.route) },
                                    onEnableDemoPreview = { viewModel.setDemoModeEnabled(true) }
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
                                    onClearBleError = viewModel::clearBleError
                                )
                            }
                            composable(QoreDestination.MORE.route) {
                                MoreScreen(
                                    state = state,
                                    onNavigateHeart = { navController.navigate(ROUTE_HEART_HEALTH) },
                                    onToggleDemoMode = viewModel::setDemoModeEnabled,
                                    onToggleDynamicColor = viewModel::setDynamicColorEnabled,
                                    onSelectTheme = viewModel::setThemeMode,
                                    onToggleBackgroundSync = viewModel::setBackgroundSyncEnabled,
                                    onUpdateGoals = viewModel::updateGoals,
                                    onReplayOnboarding = viewModel::reopenOnboarding,
                                    onCheckForUpdates = viewModel::checkForUpdates,
                                    onDismissUpdateSheet = viewModel::resetUpdateState,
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
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(34.dp),
        color = colors.surfaceHigh,
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            QoreDestination.entries.forEach { dest ->
                val selected = currentRoute == dest.route
                val pillBg by animateColorAsState(
                    targetValue = if (selected) colors.accentPrimary else colors.surfaceHigh,
                    animationSpec = QoreMotion.effectsDefault(220),
                    label = "navPillBg"
                )
                val contentTint by animateColorAsState(
                    targetValue = if (selected) colors.onAccentPrimary else colors.textSecondary,
                    animationSpec = QoreMotion.effectsDefault(220),
                    label = "navTint"
                )
                val horizontalPad by animateDpAsState(
                    targetValue = if (selected) 16.dp else 10.dp,
                    animationSpec = QoreMotion.spatialDefault(),
                    label = "navPad"
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (selected) 1.12f else 0.96f,
                    animationSpec = QoreMotion.spatialDefault(),
                    label = "navIconScale"
                )

                Box(
                    modifier = Modifier
                        .clip(ExpressiveShapes.Pill)
                        .background(pillBg)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(dest.route) }
                        )
                        .padding(horizontal = horizontalPad, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = dest.icon,
                            contentDescription = dest.label,
                            tint = contentTint,
                            modifier = Modifier
                                .size(21.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                            ),
                            color = contentTint,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
