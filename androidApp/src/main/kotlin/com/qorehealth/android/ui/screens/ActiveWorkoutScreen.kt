package com.qorehealth.android.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GpsNotFixed
import androidx.compose.material.icons.rounded.GpsOff
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qorehealth.android.ui.FormatUtils
import com.qorehealth.android.ui.components.ExpressiveWavyLinearProgress
import com.qorehealth.android.ui.components.QoreMotion
import com.qorehealth.android.ui.components.workoutCategoryIcon
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.GpsStatus
import com.qorehealth.core.domain.model.LiveWorkoutPhase
import com.qorehealth.core.domain.model.LiveWorkoutState
import com.qorehealth.core.domain.model.WorkoutGoal
import com.qorehealth.core.domain.usecase.HealthMath
import com.qorehealth.core.protocol.LiveFitnessTelemetry
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun ActiveWorkoutScreen(
    state: LiveWorkoutState,
    liveTelemetry: LiveFitnessTelemetry = LiveFitnessTelemetry(),
    onMinimize: () -> Unit,
    onSkipCountdown: () -> Unit,
    onTogglePause: () -> Unit,
    onLap: () -> Unit,
    onToggleLock: () -> Unit,
    onFinish: () -> Unit
) {
    val colors = QoreTheme.colors
    val isRunning = state.phase == LiveWorkoutPhase.RUNNING
    val isPaused = state.phase == LiveWorkoutPhase.PAUSED

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .navigationBarsPadding()
    ) {
        if (state.phase == LiveWorkoutPhase.COUNTDOWN) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = state.category.displayName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(24.dp))
                AnimatedContent(
                    targetState = state.countdownSeconds.coerceAtLeast(1),
                    transitionSpec = {
                        (fadeIn(tween(180)) + scaleIn(QoreMotion.spatialDefault(), 0.72f)) togetherWith
                            (fadeOut(tween(120)) + scaleOut(tween(120), 1.15f))
                    },
                    label = "countdownTick"
                ) { sec ->
                    Box(
                        modifier = Modifier
                            .size(168.dp)
                            .clip(CircleShape)
                            .background(colors.heroCardBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = sec.toString(),
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 84.sp,
                                fontWeight = FontWeight.Black,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colors.heroCardText
                        )
                    }
                }
                Spacer(Modifier.height(36.dp))
                TextButton(onClick = onSkipCountdown) {
                    Text("Skip countdown", style = MaterialTheme.typography.labelLarge, color = colors.accentPrimary)
                }
            }
            return@Box
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = onMinimize,
                        enabled = !state.screenLocked
                    ) {
                        Icon(
                            Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Minimize workout",
                            tint = if (state.screenLocked) colors.textSecondary.copy(alpha = 0.35f) else colors.textPrimary
                        )
                    }
                    Icon(
                        imageVector = workoutCategoryIcon(state.category),
                        contentDescription = null,
                        tint = colors.accentPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = state.category.displayName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.textPrimary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.trackGps) {
                        val (gpsIcon, gpsTint) = when (state.gpsStatus) {
                            GpsStatus.LOCKED -> Icons.Rounded.GpsFixed to colors.positiveGreen
                            GpsStatus.SEARCHING -> Icons.Rounded.GpsNotFixed to colors.cautionAmber
                            else -> Icons.Rounded.GpsOff to colors.textSecondary
                        }
                        Surface(
                            shape = ExpressiveShapes.Pill,
                            color = colors.surfaceContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(gpsIcon, contentDescription = "GPS status", tint = gpsTint, modifier = Modifier.size(14.dp))
                                Text(
                                    text = when (state.gpsStatus) {
                                        GpsStatus.LOCKED -> "GPS"
                                        GpsStatus.SEARCHING -> "Acquiring"
                                        else -> "No GPS"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = onToggleLock,
                        shape = CircleShape,
                        color = if (state.screenLocked) colors.accentPrimary else colors.surfaceContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (state.screenLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = if (state.screenLocked) "Unlock controls" else "Lock controls",
                                tint = if (state.screenLocked) colors.onAccentPrimary else colors.textPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            // Hero Timer + Adaptive Live Metrics
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = ExpressiveShapes.Pill,
                    color = if (isRunning) colors.cardTintedMint else colors.cardTintedAmber
                ) {
                    Text(
                        text = if (isRunning) "LIVE" else "PAUSED",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = if (isRunning) colors.onCardMint else colors.onCardAmber,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                    )
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = HealthMath.formatTimer(state.elapsedMs),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 68.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = colors.textPrimary,
                    maxLines = 1
                )

                val progress = HealthMath.workoutGoalProgress(state.goal, state.elapsedMs, state.distanceMeters)
                if (progress != null) {
                    Spacer(Modifier.height(18.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        ExpressiveWavyLinearProgress(
                            progress = progress,
                            trackColor = colors.accentPrimary.copy(alpha = 0.18f),
                            progressColor = colors.accentPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        val goalText = when (val g = state.goal) {
                            is WorkoutGoal.Time -> "${(progress * 100).toInt()}% of ${g.minutes} min"
                            is WorkoutGoal.Distance -> "${(progress * 100).toInt()}% of ${FormatUtils.distanceKm(g.meters)}"
                            WorkoutGoal.None -> ""
                        }
                        Text(goalText, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                    }
                }

                Spacer(Modifier.height(28.dp))

                val metricTiles = buildList<Triple<String, String, Pair<Color, Color>>> {
                    if (state.trackGps) {
                        add(Triple("Distance", FormatUtils.distanceKm(state.distanceMeters), colors.cardTintedSky to colors.onCardSky))
                        add(Triple("Pace", "${HealthMath.formatPace(state.currentPaceSecPerKm ?: state.avgPaceSecPerKm)} /km", colors.cardTintedLavender to colors.onCardLavender))
                    }
                    if (state.trackSteps) {
                        add(Triple("Steps", FormatUtils.steps(state.steps), colors.cardTintedMint to colors.onCardMint))
                    }
                    val activeHr = state.liveHeartRateBpm ?: liveTelemetry.lastHrBpm
                    activeHr?.let {
                        add(Triple("Heart rate", "$it bpm", colors.cardTintedRose to colors.onCardRose))
                    }
                    liveTelemetry.lastHrvRmssdMs?.let {
                        add(Triple("HRV", "$it ms", colors.cardTintedLavender to colors.onCardLavender))
                    }
                    liveTelemetry.lastSpo2Percent?.let {
                        add(Triple("SpO₂", "$it%", colors.cardTintedSky to colors.onCardSky))
                    }
                    liveTelemetry.runningSpeedMps?.let {
                        add(Triple("Speed", "%.1f km/h".format(Locale.US, it * 3.6), colors.cardTintedSky to colors.onCardSky))
                    }
                    val activeCadence = liveTelemetry.runningCadenceSpm?.let { "$it spm" }
                        ?: liveTelemetry.cyclingCadenceRpm?.let { "$it rpm" }
                    activeCadence?.let {
                        add(Triple("Cadence", it, colors.cardTintedMint to colors.onCardMint))
                    }
                    if (state.splits.isNotEmpty() || (!state.trackGps && !state.trackSteps && activeHr == null)) {
                        add(Triple("Laps", state.splits.size.toString(), colors.cardTintedAmber to colors.onCardAmber))
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    metricTiles.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { (label, value, colorsPair) ->
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(26.dp),
                                    color = colorsPair.first
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
                                        horizontalAlignment = Alignment.Start
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colorsPair.second.copy(alpha = 0.72f)
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = value,
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontSize = 26.sp,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = colorsPair.second,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            if (rowItems.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                if (state.splits.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.splits.reversed()) { split ->
                            Surface(
                                shape = ExpressiveShapes.Pill,
                                color = colors.surfaceContainer
                            ) {
                                Text(
                                    text = buildString {
                                        append(if (split.isAutoKm) "Km ${split.index}" else "Lap ${split.index}")
                                        append(" · ")
                                        append(HealthMath.formatTimer(split.durationMs))
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.screenLocked) {
                    Text(
                        text = "Controls locked. Tap the lock icon to unlock.",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                }

                val controlsAlpha = if (state.screenLocked) 0.35f else 1f
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(controlsAlpha),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Lap button
                    Surface(
                        onClick = { if (!state.screenLocked) onLap() },
                        enabled = !state.screenLocked,
                        shape = CircleShape,
                        color = colors.surfaceContainer,
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.Flag,
                                contentDescription = "Record lap",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    // Dominant morphing Pause / Resume button
                    val toggleBg by animateColorAsState(
                        targetValue = if (isRunning) colors.accentPrimary else colors.positiveGreen,
                        animationSpec = QoreMotion.effectsDefault(180),
                        label = "workoutToggleBg"
                    )
                    val toggleCorner by animateDpAsState(
                        targetValue = if (isRunning) 24.dp else 36.dp,
                        animationSpec = QoreMotion.spatialDefault(),
                        label = "workoutToggleCorner"
                    )
                    Surface(
                        onClick = { if (!state.screenLocked) onTogglePause() },
                        enabled = !state.screenLocked,
                        shape = RoundedCornerShape(toggleCorner),
                        color = toggleBg,
                        modifier = Modifier
                            .weight(1f)
                            .height(68.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isRunning) "Pause" else "Resume",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }

                    // Finish button (direct tap when paused, hold-to-finish when running)
                    if (isPaused) {
                        Surface(
                            onClick = { if (!state.screenLocked) onFinish() },
                            enabled = !state.screenLocked,
                            shape = CircleShape,
                            color = colors.cardTintedRose,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.Stop,
                                    contentDescription = "Finish workout",
                                    tint = colors.heartAccent,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    } else {
                        HoldToFinishButton(
                            enabled = !state.screenLocked,
                            onComplete = onFinish
                        )
                    }
                }
                if (isRunning && !state.screenLocked) {
                    Text(
                        text = "Hold Stop to finish workout",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun HoldToFinishButton(
    enabled: Boolean,
    onComplete: () -> Unit
) {
    val colors = QoreTheme.colors
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(colors.cardTintedRose)
            .semantics {
                if (enabled) {
                    onClick(label = "Finish workout") {
                        onComplete()
                        true
                    }
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        val animJob = scope.launch {
                            progress.snapTo(0f)
                            progress.animateTo(1f, tween(900))
                            onComplete()
                        }
                        tryAwaitRelease()
                        if (animJob.isActive) {
                            animJob.cancel()
                            scope.launch { progress.animateTo(0f, tween(160)) }
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        if (progress.value > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(progress.value)
                    .background(colors.heartAccent.copy(alpha = 0.28f))
            )
        }
        Icon(
            Icons.Rounded.Stop,
            contentDescription = "Hold to finish workout",
            tint = colors.heartAccent,
            modifier = Modifier.size(26.dp)
        )
    }
}
