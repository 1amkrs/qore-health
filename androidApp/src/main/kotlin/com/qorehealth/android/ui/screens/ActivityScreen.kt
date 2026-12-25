package com.qorehealth.android.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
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
import com.qorehealth.android.ui.components.WorkoutDetailSheet
import com.qorehealth.android.ui.components.expressiveEnter
import com.qorehealth.android.ui.components.rememberAnimatedInt
import com.qorehealth.android.ui.components.workoutCategoryIconByName
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.TimeRange
import com.qorehealth.core.domain.model.WorkoutCategory
import com.qorehealth.core.domain.model.WorkoutDetail
import com.qorehealth.core.domain.model.WorkoutGoal
import com.qorehealth.core.domain.model.WorkoutSession
import com.qorehealth.core.domain.usecase.HealthMath
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ActivityScreen(
    state: QoreUiState,
    workoutDetails: Map<String, WorkoutDetail>,
    hasStepSensor: Boolean,
    hasLocationPermission: Boolean,
    hasActivityPermission: Boolean,
    onSelectRange: (TimeRange) -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onStartLiveWorkout: (
        category: WorkoutCategory,
        goal: WorkoutGoal,
        trackGps: Boolean,
        trackSteps: Boolean,
        useCountdown: Boolean
    ) -> Unit,
    onLogWorkout: (title: String, category: String, durationMin: Int, distanceKm: Double?, caloriesKcal: Int?, date: LocalDate) -> Unit,
    onLogSteps: (stepsToAdd: Int, date: LocalDate) -> Unit
) {
    val colors = QoreTheme.colors
    val activity = state.selectedActivity
    var showSetupSheet by remember { mutableStateOf(false) }
    var showLogSheet by remember { mutableStateOf(false) }
    var selectedWorkout by remember { mutableStateOf<WorkoutSession?>(null) }

    Box(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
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
                            if (state.stepStreakDays >= 2 || state.personalBestSteps > 0) {
                                Spacer(Modifier.height(8.dp))
                                val streakBits = buildList {
                                    if (state.stepStreakDays >= 2) add("${state.stepStreakDays}d streak")
                                    if (state.personalBestSteps > 0) add("Best ${FormatUtils.steps(state.personalBestSteps)}")
                                }
                                Text(
                                    text = streakBits.joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.heroCardSubtle
                                )
                            }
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
                            icon = workoutCategoryIconByName(workout.category),
                            title = workout.title,
                            subtitle = subtitle,
                            trailingText = workout.caloriesKcal?.let { "${FormatUtils.steps(it)} kcal" },
                            index = idx,
                            totalCount = state.workouts.size,
                            iconBgColor = colors.cardTintedLavender,
                            iconTint = colors.accentPrimary,
                            onClick = { selectedWorkout = workout }
                        )
                    }
                }
            }
        }
        }

        // Tactile Material 3 Expressive FAB opposite the right-side nav pill
        FloatingActionButton(
            onClick = { showSetupSheet = true },
            shape = RoundedCornerShape(18.dp),
            containerColor = colors.accentPrimary,
            contentColor = colors.onAccentPrimary,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 8.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 18.dp, bottom = 16.dp)
                .size(58.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Start or log workout", modifier = Modifier.size(26.dp))
        }
    }

    if (showSetupSheet) {
        WorkoutSetupSheet(
            hasStepSensor = hasStepSensor,
            hasLocationPermission = hasLocationPermission,
            hasActivityPermission = hasActivityPermission,
            onStart = { category, goal, trackGps, trackSteps, useCountdown ->
                showSetupSheet = false
                onStartLiveWorkout(category, goal, trackGps, trackSteps, useCountdown)
            },
            onOpenManualLog = {
                showSetupSheet = false
                showLogSheet = true
            },
            onDismiss = { showSetupSheet = false }
        )
    }

    selectedWorkout?.let { workout ->
        WorkoutDetailSheet(
            workout = workout,
            detail = workoutDetails[workout.id],
            onDismiss = { selectedWorkout = null }
        )
    }

    if (showLogSheet) {
        var mode by remember { mutableIntStateOf(0) } // 0 = Workout, 1 = Steps
        var category by remember { mutableStateOf("Walk") }
        var title by remember { mutableStateOf("") }
        var durationMin by remember { mutableFloatStateOf(30f) }
        var distanceText by remember { mutableStateOf("") }
        var kcalText by remember { mutableStateOf("") }
        var stepsText by remember { mutableStateOf("1000") }

        ModalBottomSheet(
            onDismissRequest = { showLogSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.surfaceLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Log for ${FormatUtils.shortDate(state.selectedDate)}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary
                )

                // M3 Expressive segmented toggle
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "Workout", 1 to "Steps").forEach { (idx, label) ->
                        val selected = mode == idx
                        Surface(
                            shape = ExpressiveShapes.Pill,
                            color = if (selected) colors.accentPrimary else colors.surfaceContainer,
                            modifier = Modifier
                                .weight(1f)
                                .clip(ExpressiveShapes.Pill)
                                .clickable { mode = idx }
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) colors.onAccentPrimary else colors.textPrimary
                                )
                            }
                        }
                    }
                }

                if (mode == 0) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Walk", "Run", "Cycle", "Strength", "Yoga", "Swim", "HIIT").forEach { cat ->
                            val selected = category == cat
                            Surface(
                                shape = ExpressiveShapes.Pill,
                                color = if (selected) colors.cardTintedLavender else colors.surfaceContainer,
                                modifier = Modifier
                                    .clip(ExpressiveShapes.Pill)
                                    .clickable { category = cat }
                            ) {
                                Text(
                                    cat,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) colors.onCardLavender else colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title (optional)") },
                        placeholder = { Text(category) },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.card,
                            unfocusedContainerColor = colors.card,
                            focusedBorderColor = colors.accentPrimary,
                            unfocusedBorderColor = colors.surfaceHigh
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    val roundedMin = (durationMin / 5f).roundToInt() * 5
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Duration", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                            Text("$roundedMin min", style = MaterialTheme.typography.titleMedium, color = colors.accentPrimary)
                        }
                        Slider(
                            value = durationMin,
                            onValueChange = { durationMin = it },
                            valueRange = 5f..180f,
                            colors = SliderDefaults.colors(
                                thumbColor = colors.accentPrimary,
                                activeTrackColor = colors.accentPrimary,
                                inactiveTrackColor = colors.accentSoft
                            )
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = distanceText,
                            onValueChange = { distanceText = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("km (optional)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(18.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = colors.card,
                                unfocusedContainerColor = colors.card,
                                focusedBorderColor = colors.accentPrimary,
                                unfocusedBorderColor = colors.surfaceHigh
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = kcalText,
                            onValueChange = { kcalText = it.filter { c -> c.isDigit() } },
                            label = { Text("kcal (optional)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(18.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = colors.card,
                                unfocusedContainerColor = colors.card,
                                focusedBorderColor = colors.accentPrimary,
                                unfocusedBorderColor = colors.surfaceHigh
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Button(
                        onClick = {
                            onLogWorkout(
                                title,
                                category,
                                roundedMin.coerceAtLeast(1),
                                distanceText.toDoubleOrNull(),
                                kcalText.toIntOrNull(),
                                state.selectedDate
                            )
                            showLogSheet = false
                        },
                        shape = ExpressiveShapes.Pill,
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) {
                        Text("Save workout", style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(500, 1000, 2500, 5000).forEach { preset ->
                            Surface(
                                shape = ExpressiveShapes.Pill,
                                color = colors.cardTintedLavender,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(ExpressiveShapes.Pill)
                                    .clickable { stepsText = preset.toString() }
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "+${FormatUtils.steps(preset)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.onCardLavender
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = stepsText,
                        onValueChange = { stepsText = it.filter { c -> c.isDigit() } },
                        label = { Text("Steps to add") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.card,
                            unfocusedContainerColor = colors.card,
                            focusedBorderColor = colors.accentPrimary,
                            unfocusedBorderColor = colors.surfaceHigh
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            val add = stepsText.toIntOrNull() ?: 0
                            if (add > 0) {
                                onLogSteps(add, state.selectedDate)
                                showLogSheet = false
                            }
                        },
                        shape = ExpressiveShapes.Pill,
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) {
                        Text("Add steps", style = MaterialTheme.typography.labelLarge)
                    }
                }

                Spacer(Modifier.height(14.dp))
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
