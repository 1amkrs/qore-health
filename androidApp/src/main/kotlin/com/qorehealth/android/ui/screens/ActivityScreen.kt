package com.qorehealth.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qorehealth.android.ui.FormatUtils
import com.qorehealth.android.ui.QoreUiState
import com.qorehealth.android.ui.components.BarDatum
import com.qorehealth.android.ui.components.EmptyStateCard
import com.qorehealth.android.ui.components.ExpressiveBarChart
import com.qorehealth.android.ui.components.ExpressiveConnectedButtonGroup
import com.qorehealth.android.ui.components.ExpressiveGroupRow
import com.qorehealth.android.ui.components.ExpressiveWavyLinearProgress
import com.qorehealth.android.ui.components.QoreCard
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import com.qorehealth.android.ui.components.QoreMotion
import com.qorehealth.android.ui.components.ScallopCookieShape
import com.qorehealth.android.ui.components.SectionHeader
import com.qorehealth.android.ui.components.expressiveEnter
import com.qorehealth.android.ui.components.rememberAnimatedInt
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.TimeRange
import com.qorehealth.core.domain.usecase.HealthMath
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

@Composable
fun ActivityScreen(
    state: QoreUiState,
    onSelectRange: (TimeRange) -> Unit,
    onSelectDate: (LocalDate) -> Unit
) {
    val colors = QoreTheme.colors
    val activity = state.selectedActivity

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Bold header + pill date stepper
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Activity", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
                Surface(shape = ExpressiveShapes.Pill, color = colors.surfaceContainer) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        IconButton(
                            onClick = { onSelectDate(state.selectedDate.minus(DatePeriod(days = 1))) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous day", tint = colors.textPrimary)
                        }
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, tint = colors.accentPrimary, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(FormatUtils.shortDate(state.selectedDate), style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                        IconButton(
                            onClick = { onSelectDate(state.selectedDate.plus(DatePeriod(days = 1))) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Next day", tint = colors.textPrimary)
                        }
                    }
                }
            }
        }

        item {
            ExpressiveConnectedButtonGroup(selected = state.activityRange, onSelect = onSelectRange)
        }

        val weekWindow = HealthMath.activityCalendarWindow(state.activities, state.selectedDate, 7)
        val monthWindow = HealthMath.activityCalendarWindow(state.activities, state.selectedDate, 30)
        val rangeRecords = when (state.activityRange) {
            TimeRange.DAY -> listOfNotNull(activity)
            TimeRange.WEEK -> weekWindow.mapNotNull { it.second }
            TimeRange.MONTH -> monthWindow.mapNotNull { it.second }
        }

        if (rangeRecords.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
                    title = if (state.activityRange == TimeRange.DAY) "No activity for this day" else "No activity yet",
                    message = "Steps, workouts, and trends appear here after your device syncs."
                )
            }
            return@LazyColumn
        }

        // Oversized metric hero + expressive bar chart card
        item {
            val headlineSteps = when (state.activityRange) {
                TimeRange.DAY -> activity?.steps ?: 0
                TimeRange.WEEK -> weekWindow.sumOf { it.second?.steps ?: 0 }
                TimeRange.MONTH -> monthWindow.sumOf { it.second?.steps ?: 0 }
            }
            val barData = when (state.activityRange) {
                TimeRange.DAY -> {
                    val hourly = activity?.hourlyBreakdown.orEmpty()
                    if (hourly.isEmpty()) {
                        emptyList()
                    } else {
                        val fixedBuckets = HealthMath.twoHourStepBuckets(hourly)
                        val peakTotal = fixedBuckets.maxOfOrNull { it.second } ?: 0
                        fixedBuckets.map { (hour, total) ->
                            val label = if (hour % 6 == 0) {
                                when (hour) {
                                    0 -> "12A"
                                    6 -> "6A"
                                    12 -> "12P"
                                    else -> "6P"
                                }
                            } else ""
                            BarDatum(
                                label = label,
                                value = total.toFloat(),
                                highlight = peakTotal > 0 && total == peakTotal
                            )
                        }
                    }
                }
                TimeRange.WEEK -> {
                    weekWindow.mapIndexed { idx, (date, rec) ->
                        BarDatum(
                            label = date.dayOfWeek.name.take(3).lowercase().replaceFirstChar { it.uppercase() },
                            value = (rec?.steps ?: 0).toFloat(),
                            highlight = idx == weekWindow.lastIndex
                        )
                    }
                }
                TimeRange.MONTH -> {
                    monthWindow.mapIndexed { idx, (date, rec) ->
                        BarDatum(
                            label = if (idx % 6 == 0 || idx == monthWindow.lastIndex) date.dayOfMonth.toString() else "",
                            value = (rec?.steps ?: 0).toFloat(),
                            highlight = idx == monthWindow.lastIndex
                        )
                    }
                }
            }

            val animHeadlineSteps = rememberAnimatedInt(headlineSteps)
            QoreCard(
                modifier = Modifier.expressiveEnter(index = 0),
                shape = RoundedCornerShape(30.dp),
                contentPadding = 20.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = when (state.activityRange) {
                                TimeRange.DAY -> FormatUtils.shortDate(state.selectedDate).uppercase()
                                TimeRange.WEEK -> "PAST 7 DAYS"
                                TimeRange.MONTH -> "PAST 30 DAYS"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accentPrimary
                        )
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = FormatUtils.steps(animHeadlineSteps),
                                style = MaterialTheme.typography.displayMedium.copy(fontSize = 44.sp),
                                color = colors.textPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "steps",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                AnimatedContent(
                    targetState = state.activityRange,
                    transitionSpec = {
                        (fadeIn(QoreMotion.effectsEnter()) + scaleIn(QoreMotion.spatialDefault(), 0.96f)) togetherWith fadeOut(QoreMotion.effectsDefault(140))
                    },
                    label = "activityRangeChart"
                ) { _ ->
                    if (barData.isNotEmpty()) {
                        ExpressiveBarChart(data = barData, height = 148.dp)
                    } else {
                        Text(
                            text = "No hourly data for this day.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }

        // Distinctive tonal stat trio (range-aware)
        item {
            val totalDist = rangeRecords.sumOf { it.distanceMeters }
            val totalKcal = rangeRecords.sumOf { it.caloriesKcal }
            val totalActive = rangeRecords.sumOf { it.activeMinutes }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .expressiveEnter(index = 1),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ActivityStatTile(
                    icon = Icons.Rounded.Route,
                    iconTint = colors.distanceAccent,
                    value = FormatUtils.distanceKm(totalDist),
                    label = "Distance",
                    bg = colors.cardTintedSky,
                    fg = colors.onCardSky,
                    shape = ExpressiveShapes.AsymmetricStart,
                    modifier = Modifier.weight(1f)
                )
                ActivityStatTile(
                    icon = Icons.Rounded.LocalFireDepartment,
                    iconTint = colors.calorieAccent,
                    value = FormatUtils.steps(totalKcal),
                    label = if (state.healthConnectResolvedCalorieMode == com.qorehealth.core.domain.model.CalorieMode.TOTAL) {
                        "Total kcal"
                    } else {
                        "Active kcal"
                    },
                    bg = colors.cardTintedAmber,
                    fg = colors.onCardAmber,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                ActivityStatTile(
                    icon = Icons.Rounded.Timer,
                    iconTint = colors.accentPrimary,
                    value = FormatUtils.durationHoursMinutes(totalActive),
                    label = "Active time",
                    bg = colors.cardTintedLavender,
                    fg = colors.onCardLavender,
                    shape = ExpressiveShapes.AsymmetricEnd,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Wavy daily goal progress card with scalloped trophy badge
        if (state.activityRange == TimeRange.DAY && activity != null) {
            item {
                val goal = state.goals.dailySteps.coerceAtLeast(1)
                val pct = rememberAnimatedInt(((activity.steps * 100) / goal).coerceAtMost(999))
                QoreCard(
                    modifier = Modifier.expressiveEnter(index = 2),
                    containerColor = colors.heroCardBg,
                    shape = RoundedCornerShape(28.dp),
                    contentPadding = 18.dp
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(ScallopCookieShape(lobes = 9, depthFraction = 0.09f))
                                .background(colors.accentPrimary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Text(
                                    text = "$pct% Daily Goal",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = colors.heroCardText
                                )
                                Text(
                                    text = FormatUtils.steps(goal),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.heroCardSubtle
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            ExpressiveWavyLinearProgress(
                                progress = activity.steps.toFloat() / goal.toFloat(),
                                trackColor = colors.accentPrimary.copy(alpha = 0.18f),
                                progressColor = colors.accentPrimary
                            )
                        }
                    }
                }
            }
        }

        // Activity History connected group
        item {
            SectionHeader(title = "Workouts")
        }

        if (state.workouts.isEmpty()) {
            item {
                QoreCard(shape = ExpressiveShapes.GroupSingle) {
                    Text("No workouts yet.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                }
            }
        } else {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    state.workouts.forEachIndexed { idx, workout ->
                        val dateLabel = runCatching {
                            val d = Instant.fromEpochMilliseconds(workout.startEpochMs)
                                .toLocalDateTime(TimeZone.of(workout.timeZoneId)).date
                            FormatUtils.shortDate(d)
                        }.getOrNull()
                        val dist = workout.distanceMeters?.let { " · ${FormatUtils.distanceKm(it)}" } ?: ""
                        val hr = workout.avgHeartRateBpm?.let { " · $it bpm" } ?: ""
                        val subtitle = listOfNotNull(dateLabel, "${workout.durationMinutes} min").joinToString(" · ") + dist + hr
                        ExpressiveGroupRow(
                            icon = if (workout.category.contains("Run", true)) {
                                Icons.AutoMirrored.Rounded.DirectionsRun
                            } else {
                                Icons.AutoMirrored.Rounded.DirectionsWalk
                            },
                            title = workout.title,
                            subtitle = subtitle,
                            trailingText = workout.caloriesKcal?.let { "${FormatUtils.steps(it)} kcal" },
                            index = idx,
                            totalCount = state.workouts.size,
                            iconBgColor = colors.cardTintedLavender,
                            iconTint = colors.accentPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityStatTile(
    icon: ImageVector,
    iconTint: Color,
    value: String,
    label: String,
    bg: Color,
    fg: Color,
    shape: androidx.compose.ui.graphics.Shape,
    modifier: Modifier = Modifier
) {
    QoreCard(modifier = modifier, containerColor = bg, shape = shape, contentPadding = 14.dp) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Icon(icon, contentDescription = label, tint = iconTint, modifier = Modifier.size(21.dp))
            Spacer(Modifier.height(10.dp))
            Text(value, style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp), color = fg, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.72f))
        }
    }
}
