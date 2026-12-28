package com.qorehealth.android.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Pool
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qorehealth.android.ui.FormatUtils
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.LiveWorkoutPhase
import com.qorehealth.core.domain.model.LiveWorkoutState
import com.qorehealth.core.domain.model.RoutePoint
import com.qorehealth.core.domain.model.WorkoutCategory
import com.qorehealth.core.domain.model.WorkoutDetail
import com.qorehealth.core.domain.model.WorkoutLiveHeartRate
import com.qorehealth.core.domain.model.WorkoutSession
import com.qorehealth.core.domain.usecase.HealthMath
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

fun workoutCategoryIcon(category: WorkoutCategory): ImageVector = when (category) {
    WorkoutCategory.WALK -> Icons.AutoMirrored.Rounded.DirectionsWalk
    WorkoutCategory.RUN -> Icons.AutoMirrored.Rounded.DirectionsRun
    WorkoutCategory.CYCLE -> Icons.AutoMirrored.Rounded.DirectionsBike
    WorkoutCategory.HIKE -> Icons.Rounded.Terrain
    WorkoutCategory.STRENGTH -> Icons.Rounded.FitnessCenter
    WorkoutCategory.YOGA -> Icons.Rounded.SelfImprovement
    WorkoutCategory.HIIT -> Icons.Rounded.Bolt
    WorkoutCategory.SWIM -> Icons.Rounded.Pool
    WorkoutCategory.OTHER -> Icons.Rounded.Timer
}

fun workoutCategoryIconByName(name: String): ImageVector {
    val lower = name.lowercase()
    return when {
        "run" in lower -> Icons.AutoMirrored.Rounded.DirectionsRun
        "cycl" in lower || "bike" in lower || "ride" in lower -> Icons.AutoMirrored.Rounded.DirectionsBike
        "hike" in lower || "trail" in lower -> Icons.Rounded.Terrain
        "strength" in lower || "gym" in lower || "weight" in lower -> Icons.Rounded.FitnessCenter
        "yoga" in lower || "stretch" in lower -> Icons.Rounded.SelfImprovement
        "hiit" in lower || "interval" in lower -> Icons.Rounded.Bolt
        "swim" in lower || "pool" in lower -> Icons.Rounded.Pool
        else -> Icons.AutoMirrored.Rounded.DirectionsWalk
    }
}

/**
 * Pure Compose route polyline preview requiring zero map SDKs or network access.
 */
@Composable
fun RoutePolylineCanvas(
    points: List<RoutePoint>,
    modifier: Modifier = Modifier,
    lineColor: Color = QoreTheme.colors.accentPrimary,
    startColor: Color = QoreTheme.colors.positiveGreen,
    endColor: Color = QoreTheme.colors.heartAccent,
    containerColor: Color = QoreTheme.colors.surfaceContainer
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(26.dp),
        color = containerColor
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .padding(24.dp)
        ) {
            if (points.size < 2) return@Canvas
            val minLat = points.minOf { it.latitude }
            val maxLat = points.maxOf { it.latitude }
            val minLon = points.minOf { it.longitude }
            val maxLon = points.maxOf { it.longitude }

            val latSpan = (maxLat - minLat).coerceAtLeast(1e-5)
            val lonSpan = (maxLon - minLon).coerceAtLeast(1e-5)

            // Preserve aspect ratio within canvas bounds
            val scaleX = size.width / lonSpan.toFloat()
            val scaleY = size.height / latSpan.toFloat()
            val scale = minOf(scaleX, scaleY)
            val drawW = lonSpan.toFloat() * scale
            val drawH = latSpan.toFloat() * scale
            val offsetX = (size.width - drawW) / 2f
            val offsetY = (size.height - drawH) / 2f

            fun mapPoint(p: RoutePoint): Offset {
                val x = offsetX + (p.longitude - minLon).toFloat() * scale
                val y = offsetY + (maxLat - p.latitude).toFloat() * scale
                return Offset(x, y)
            }

            val path = Path()
            val first = mapPoint(points.first())
            path.moveTo(first.x, first.y)
            for (i in 1 until points.size) {
                val pt = mapPoint(points[i])
                path.lineTo(pt.x, pt.y)
            }
            val last = mapPoint(points.last())

            drawPath(
                path = path,
                color = lineColor.copy(alpha = 0.20f),
                style = Stroke(width = 16f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawCircle(color = startColor, radius = 10f, center = first)
            drawCircle(color = Color.White, radius = 4f, center = first)
            drawCircle(color = endColor, radius = 11f, center = last)
            drawCircle(color = Color.White, radius = 4.5f, center = last)
        }
    }
}

/**
 * Compact active workout pill displayed cleanly between corner controls when the user
 * minimizes an ongoing workout to browse other tabs.
 */
@Composable
fun ActiveWorkoutMiniPill(
    state: LiveWorkoutState,
    onOpen: () -> Unit,
    onTogglePause: () -> Unit,
    liveHeartRateBpm: Int? = null,
    modifier: Modifier = Modifier
) {
    val colors = QoreTheme.colors
    val isRunning = state.phase == LiveWorkoutPhase.RUNNING
    val dotColor = if (isRunning) colors.positiveGreen else colors.cautionAmber
    val hrBpm = liveHeartRateBpm ?: state.liveHeartRateBpm

    Surface(
        onClick = onOpen,
        modifier = modifier.height(58.dp),
        shape = ExpressiveShapes.Pill,
        color = colors.heroCardBg,
        shadowElevation = 10.dp
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Column(verticalArrangement = Arrangement.Center) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = HealthMath.formatTimer(state.elapsedMs),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold
                        ),
                        color = colors.heroCardText,
                        maxLines = 1
                    )
                    if (hrBpm != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = colors.heartAccent,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = hrBpm.toString(),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Bold
                                ),
                                color = colors.heartAccent,
                                maxLines = 1
                            )
                        }
                    }
                }
                Text(
                    text = if (state.trackGps && state.distanceMeters >= 10.0) {
                        FormatUtils.distanceKm(state.distanceMeters)
                    } else {
                        state.category.displayName
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.heroCardSubtle,
                    maxLines = 1
                )
            }
            if (state.phase == LiveWorkoutPhase.RUNNING || state.phase == LiveWorkoutPhase.PAUSED) {
                Surface(
                    onClick = onTogglePause,
                    shape = CircleShape,
                    color = colors.accentPrimary,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isRunning) "Pause workout" else "Resume workout",
                            tint = colors.onAccentPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact active strength-session pill shown cleanly between bottom corner controls
 * while the user browses other tabs during a live gym session.
 */
@Composable
fun ActiveGymMiniPill(
    state: com.qorehealth.core.domain.model.LiveGymSessionState,
    onOpen: () -> Unit,
    onTogglePause: () -> Unit,
    liveHeartRateBpm: Int? = null,
    modifier: Modifier = Modifier
) {
    val colors = QoreTheme.colors
    val dotColor = if (state.restRunning) colors.accentPrimary else if (!state.isPaused) colors.positiveGreen else colors.cautionAmber

    Surface(
        onClick = onOpen,
        modifier = modifier.height(58.dp),
        shape = ExpressiveShapes.Pill,
        color = colors.heroCardBg,
        shadowElevation = 10.dp
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Column(verticalArrangement = Arrangement.Center) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (state.restRunning) {
                            "Rest ${HealthMath.formatTimer(state.restRemainingSeconds * 1000L)}"
                        } else {
                            HealthMath.formatTimer(state.elapsedMs)
                        },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold
                        ),
                        color = colors.heroCardText,
                        maxLines = 1
                    )
                    if (liveHeartRateBpm != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = colors.heartAccent,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = liveHeartRateBpm.toString(),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Bold
                                ),
                                color = colors.heartAccent,
                                maxLines = 1
                            )
                        }
                    }
                }
                Text(
                    text = state.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.heroCardSubtle,
                    maxLines = 1
                )
            }
            Surface(
                onClick = onTogglePause,
                shape = CircleShape,
                color = colors.accentPrimary,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (!state.isPaused) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (!state.isPaused) "Pause session" else "Resume session",
                        tint = colors.onAccentPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Always-present Material 3 Expressive live heart rate card for active cardio and
 * strength workouts. Displays real sensor BPM, training zone, avg/max, and a smooth
 * live curve when readings arrive; shows honest status and actions otherwise.
 */
@Composable
fun LiveWorkoutHeartRateCard(
    liveHr: WorkoutLiveHeartRate,
    isRunning: Boolean,
    userAgeYears: Int,
    onRetryHr: () -> Unit,
    onConnectDevice: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = QoreTheme.colors
    val maxHr = HealthMath.estimateMaxHeartRate(userAgeYears)
    val bpm = liveHr.currentBpm
    val zone = bpm?.let { HealthMath.heartRateZoneFor(it, maxHr) }

    val pulseTransition = rememberInfiniteTransition(label = "hrPulse")
    val halfBeatMs = ((60_000f / (bpm ?: 72).coerceIn(45, 195)) * 0.45f).toInt().coerceIn(180, 560)
    val heartScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isRunning && (bpm != null || liveHr.isMeasuring)) 1.18f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = halfBeatMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hrBeatScale"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (compact) 22.dp else 28.dp),
        color = colors.cardTintedRose
    ) {
        if (compact) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.heartAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = "Live heart rate",
                            tint = colors.heartAccent,
                            modifier = Modifier
                                .size(18.dp)
                                .scale(heartScale)
                        )
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = bpm?.toString() ?: "--",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = colors.onCardRose,
                                maxLines = 1
                            )
                            Text(
                                text = if (bpm != null) "bpm" else when {
                                    !liveHr.isConnected -> "No device"
                                    liveHr.isMeasuring -> "Measuring…"
                                    else -> "Waiting"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onCardRose.copy(alpha = 0.72f),
                                modifier = Modifier.padding(bottom = 3.dp),
                                maxLines = 1
                            )
                        }
                        if (bpm != null) {
                            val sub = buildString {
                                zone?.let { append("Z${it.number} ${it.label}") }
                                liveHr.avgBpm?.let {
                                    if (isNotEmpty()) append(" · ")
                                    append("Avg $it")
                                }
                            }
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = colors.onCardRose.copy(alpha = 0.74f),
                                maxLines = 1
                            )
                        } else if (!liveHr.statusNote.isNullOrBlank()) {
                            Text(
                                text = liveHr.statusNote!!,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onCardRose.copy(alpha = 0.68f),
                                maxLines = 1
                            )
                        }
                    }
                }

                if (liveHr.recentSamplesBpm.size >= 2) {
                    SmoothHeartRateSparkline(
                        samples = liveHr.recentSamplesBpm,
                        lineColor = colors.heartAccent,
                        modifier = Modifier
                            .width(74.dp)
                            .height(28.dp)
                            .padding(end = 4.dp)
                    )
                }

                when {
                    !liveHr.isConnected -> {
                        Surface(
                            onClick = onConnectDevice,
                            shape = ExpressiveShapes.Pill,
                            color = colors.heartAccent
                        ) {
                            Text(
                                text = "Connect",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    liveHr.isMeasuring && bpm == null -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = colors.heartAccent,
                            trackColor = colors.heartAccent.copy(alpha = 0.2f)
                        )
                    }
                    else -> {
                        Surface(
                            onClick = onRetryHr,
                            shape = CircleShape,
                            color = colors.heartAccent.copy(alpha = 0.14f),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Refresh heart rate",
                                    tint = colors.heartAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(colors.heartAccent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = "Live heart rate",
                                tint = colors.heartAccent,
                                modifier = Modifier
                                    .size(22.dp)
                                    .scale(heartScale)
                            )
                        }
                        Column {
                            Text(
                                text = "HEART RATE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = colors.onCardRose.copy(alpha = 0.65f)
                            )
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = bpm?.toString() ?: "--",
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        fontSize = 38.sp,
                                        lineHeight = 40.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = colors.onCardRose,
                                    maxLines = 1
                                )
                                Text(
                                    text = "bpm",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.onCardRose.copy(alpha = 0.72f),
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )
                            }
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        when {
                            zone != null -> {
                                Surface(
                                    shape = ExpressiveShapes.Pill,
                                    color = colors.heartAccent
                                ) {
                                    Text(
                                        text = "Z${zone.number} · ${zone.label}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                val summaryText = buildString {
                                    liveHr.avgBpm?.let { append("Avg $it") }
                                    liveHr.maxBpm?.let {
                                        if (isNotEmpty()) append(" · ")
                                        append("Max $it")
                                    }
                                }
                                if (summaryText.isNotEmpty()) {
                                    Text(
                                        text = summaryText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = colors.onCardRose.copy(alpha = 0.74f)
                                    )
                                }
                            }
                            !liveHr.isConnected -> {
                                Surface(
                                    onClick = onConnectDevice,
                                    shape = ExpressiveShapes.Pill,
                                    color = colors.heartAccent
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Bluetooth,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Connect",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White
                                        )
                                    }
                                }
                                Text(
                                    text = "No band linked",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onCardRose.copy(alpha = 0.68f)
                                )
                            }
                            liveHr.isMeasuring -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = colors.heartAccent,
                                        trackColor = colors.heartAccent.copy(alpha = 0.2f)
                                    )
                                    Text(
                                        text = liveHr.statusNote ?: "Measuring…",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.onCardRose.copy(alpha = 0.78f)
                                    )
                                }
                            }
                            else -> {
                                Surface(
                                    onClick = onRetryHr,
                                    shape = ExpressiveShapes.Pill,
                                    color = colors.heartAccent.copy(alpha = 0.14f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            tint = colors.heartAccent,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Check now",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = colors.heartAccent
                                        )
                                    }
                                }
                                liveHr.statusNote?.let {
                                    Text(
                                        text = it,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onCardRose.copy(alpha = 0.68f)
                                    )
                                }
                            }
                        }
                    }
                }

                if (liveHr.recentSamplesBpm.size >= 2) {
                    SmoothHeartRateSparkline(
                        samples = liveHr.recentSamplesBpm,
                        lineColor = colors.heartAccent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                    )
                }
            }
        }
    }
}

/**
 * Smooth cubic Bezier live heart-rate curve with subtle gradient area fill and trailing dot.
 */
@Composable
fun SmoothHeartRateSparkline(
    samples: List<Int>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    if (samples.size < 2) return
    Canvas(modifier = modifier) {
        val padX = 6f
        val padY = 6f
        val w = (size.width - padX * 2f).coerceAtLeast(1f)
        val h = (size.height - padY * 2f).coerceAtLeast(1f)
        val minVal = samples.minOrNull()?.toFloat() ?: 0f
        val maxVal = samples.maxOrNull()?.toFloat() ?: 1f
        val span = (maxVal - minVal).coerceAtLeast(8f)

        val pts = samples.mapIndexed { idx, v ->
            val x = padX + (idx.toFloat() / (samples.size - 1).toFloat()) * w
            val y = padY + (1f - ((v.toFloat() - minVal) / span)) * h
            Offset(x, y)
        }

        val linePath = Path().apply {
            moveTo(pts.first().x, pts.first().y)
            for (i in 1 until pts.size) {
                val p0 = pts[i - 1]
                val p1 = pts[i]
                val midX = (p0.x + p1.x) / 2f
                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
            }
        }

        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(pts.last().x, size.height)
            lineTo(pts.first().x, size.height)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.24f), lineColor.copy(alpha = 0.0f))
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        val last = pts.last()
        drawCircle(color = lineColor.copy(alpha = 0.25f), radius = 10f, center = last)
        drawCircle(color = lineColor, radius = 5f, center = last)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutDetailSheet(
    workout: WorkoutSession,
    detail: WorkoutDetail?,
    onDismiss: () -> Unit
) {
    val colors = QoreTheme.colors
    val dateLabel = runCatching {
        val dt = Instant.fromEpochMilliseconds(workout.startEpochMs)
            .toLocalDateTime(TimeZone.of(workout.timeZoneId))
        "${FormatUtils.shortDate(dt.date)} · ${FormatUtils.timeOfDay(workout.startEpochMs, workout.timeZoneId)}"
    }.getOrElse { workout.category }

    QoreModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.cardTintedLavender),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = workoutCategoryIconByName(workout.category),
                        contentDescription = null,
                        tint = colors.accentPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column {
                    Text(workout.title, style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                    Text(dateLabel, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                }
            }

            // Adaptive stats grid showing only actually recorded metrics
            val stats = buildList {
                add(Triple("Duration", "${workout.durationMinutes} min", colors.cardTintedLavender to colors.onCardLavender))
                workout.distanceMeters?.let {
                    add(Triple("Distance", FormatUtils.distanceKm(it), colors.cardTintedSky to colors.onCardSky))
                }
                detail?.avgPaceSecPerKm?.let {
                    add(Triple("Avg pace", "${HealthMath.formatPace(it)} /km", colors.cardTintedMint to colors.onCardMint))
                }
                detail?.steps?.let {
                    add(Triple("Steps", FormatUtils.steps(it), colors.cardTintedAmber to colors.onCardAmber))
                }
                workout.caloriesKcal?.let {
                    add(Triple("Calories", "${FormatUtils.steps(it)} kcal", colors.cardTintedAmber to colors.onCardAmber))
                }
                workout.avgHeartRateBpm?.let {
                    add(Triple("Avg HR", "$it bpm", colors.cardTintedRose to colors.onCardRose))
                }
            }

            stats.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { (label, value, tintPair) ->
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(22.dp),
                            color = tintPair.first
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tintPair.second.copy(alpha = 0.72f)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    value,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontSize = 20.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = tintPair.second
                                )
                            }
                        }
                    }
                    if (rowItems.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }

            if (detail != null && detail.routePoints.size >= 2) {
                Text("Route", style = MaterialTheme.typography.titleSmall, color = colors.textSecondary)
                RoutePolylineCanvas(points = detail.routePoints, modifier = Modifier.fillMaxWidth())
            }

            if (detail != null && detail.splits.isNotEmpty()) {
                Text("Splits", style = MaterialTheme.typography.titleSmall, color = colors.textSecondary)
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = colors.card,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        detail.splits.forEach { split ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (split.isAutoKm) "Km ${split.index}" else "Lap ${split.index}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textPrimary
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    split.distanceMeters?.let {
                                        Text(
                                            FormatUtils.distanceKm(it),
                                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                            color = colors.textSecondary
                                        )
                                    }
                                    split.avgPaceSecPerKm?.let {
                                        Text(
                                            "${HealthMath.formatPace(it)} /km",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                            color = colors.accentPrimary
                                        )
                                    }
                                    Text(
                                        HealthMath.formatTimer(split.durationMs),
                                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                        color = colors.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}
