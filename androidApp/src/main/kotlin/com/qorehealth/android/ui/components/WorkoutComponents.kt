package com.qorehealth.android.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Pool
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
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
    modifier: Modifier = Modifier
) {
    val colors = QoreTheme.colors
    val isRunning = state.phase == LiveWorkoutPhase.RUNNING
    val dotColor = if (isRunning) colors.positiveGreen else colors.cautionAmber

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
                Text(
                    text = HealthMath.formatTimer(state.elapsedMs),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Bold
                    ),
                    color = colors.heroCardText,
                    maxLines = 1
                )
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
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
