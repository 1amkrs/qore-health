package com.qorehealth.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.qorehealth.core.protocol.BleConnectionState
import com.qorehealth.core.protocol.LiveSensorStatus
import com.qorehealth.core.protocol.RealTimeReadingType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qorehealth.android.ui.FormatUtils
import com.qorehealth.android.ui.QoreUiState
import com.qorehealth.android.ui.components.EmptyStateCard
import com.qorehealth.android.ui.components.ExpressiveConnectedButtonGroup
import com.qorehealth.android.ui.components.ExpressiveHeartCurveChart
import com.qorehealth.android.ui.components.QoreCard
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import com.qorehealth.android.ui.components.QoreMotion
import com.qorehealth.android.ui.components.ScallopCookieShape
import com.qorehealth.android.ui.components.expressiveEnter
import com.qorehealth.android.ui.components.expressiveHeartbeatPulse
import com.qorehealth.android.ui.components.rememberAnimatedInt
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.TimeRange
import com.qorehealth.core.domain.usecase.HealthMath
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlin.math.roundToInt

private enum class VitalsChartMetric(val label: String, val unit: String) {
    HR("HR", "bpm"),
    SPO2("SpO₂", "%"),
    HRV("HRV", "ms"),
    STRESS("Stress", "")
}

@Composable
fun HeartHealthScreen(
    state: QoreUiState,
    liveSensor: LiveSensorStatus = LiveSensorStatus(),
    onBack: () -> Unit,
    onSelectRange: (TimeRange) -> Unit,
    onSelectDate: (LocalDate) -> Unit = {},
    onCheckHeartRate: () -> Unit = {},
    onCheckSpo2: () -> Unit = {},
    onStopLiveCheck: () -> Unit = {}
) {
    val colors = QoreTheme.colors
    val vitals = state.selectedVitals
    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var chartMetric by remember { mutableStateOf(VitalsChartMetric.HR) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = navBottomInset + 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(
                    onClick = onBack,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = colors.surfaceContainer,
                        contentColor = colors.textPrimary
                    )
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(10.dp))
                Text("Heart Health", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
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
            ExpressiveConnectedButtonGroup(selected = state.heartRange, onSelect = onSelectRange)
        }

        val bandConnected = state.bleConnectionState == BleConnectionState.CONNECTED
        if (bandConnected || liveSensor.activeType != null) {
            item {
                val measuringHr = liveSensor.activeType == RealTimeReadingType.HEART_RATE
                val measuringSpo2 = liveSensor.activeType == RealTimeReadingType.SPO2
                QoreCard(
                    containerColor = colors.card,
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = 14.dp
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                onClick = { if (measuringHr) onStopLiveCheck() else onCheckHeartRate() },
                                shape = ExpressiveShapes.Pill,
                                color = if (measuringHr) colors.heartAccent else colors.cardTintedRose,
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    if (measuringHr) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Color.White)
                                    } else {
                                        Icon(Icons.Rounded.Favorite, contentDescription = null, tint = colors.heartAccent, modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (measuringHr) "Stop HR" else "Check HR",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (measuringHr) Color.White else colors.onCardRose
                                    )
                                }
                            }
                            Surface(
                                onClick = { if (measuringSpo2) onStopLiveCheck() else onCheckSpo2() },
                                shape = ExpressiveShapes.Pill,
                                color = if (measuringSpo2) colors.distanceAccent else colors.cardTintedSky,
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    if (measuringSpo2) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Color.White)
                                    } else {
                                        Icon(Icons.Rounded.Bloodtype, contentDescription = null, tint = colors.distanceAccent, modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (measuringSpo2) "Stop SpO₂" else "Check SpO₂",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (measuringSpo2) Color.White else colors.onCardSky
                                    )
                                }
                            }
                        }
                        liveSensor.statusMessage?.let { msg ->
                            Text(msg, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                        Text(
                            "Wellness readings only, not for medical diagnosis.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary.copy(alpha = 0.72f)
                        )
                    }
                }
            }
        }

        val weekWindow = HealthMath.vitalsCalendarWindow(state.vitalsSummaries, state.selectedDate, 7)
        val monthWindow = HealthMath.vitalsCalendarWindow(state.vitalsSummaries, state.selectedDate, 30)
        val rangeVitalsList = when (state.heartRange) {
            TimeRange.DAY -> listOfNotNull(vitals)
            TimeRange.WEEK -> weekWindow.mapNotNull { it.second }
            TimeRange.MONTH -> monthWindow.mapNotNull { it.second }
        }

        if (rangeVitalsList.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Favorite,
                    title = if (state.heartRange == TimeRange.DAY) "No heart data for this day" else "No heart data yet",
                    message = "Heart rate, HRV, SpO₂, and stress appear here after your device syncs."
                )
            }
            return@LazyColumn
        }

        val (rangeMin, rangeAvg, rangeMax) = HealthMath.vitalsRangeStats(rangeVitalsList)
        val avgRestingHr = rangeVitalsList.mapNotNull { it.restingHeartRateBpm }.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
        val avgHrv = rangeVitalsList.mapNotNull { it.hrvMs }.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
        val avgSpo2 = rangeVitalsList.mapNotNull { it.spo2Percent }.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
        val avgStress = rangeVitalsList.mapNotNull { it.stressScore }.takeIf { it.isNotEmpty() }?.average()?.roundToInt()

        // Bold Hero BPM tonal card (range-aware)
        item {
            val animAvg = rememberAnimatedInt(rangeAvg ?: 0)
            QoreCard(
                modifier = Modifier.expressiveEnter(index = 0),
                containerColor = colors.cardTintedRose,
                shape = ExpressiveShapes.HeroTopCard,
                contentPadding = 20.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = when (state.heartRange) {
                                TimeRange.DAY -> "AVERAGE HEART RATE"
                                TimeRange.WEEK -> "7-DAY AVERAGE HR"
                                TimeRange.MONTH -> "30-DAY AVERAGE HR"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.heartAccent
                        )
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = if (rangeAvg != null) animAvg.toString() else "–",
                                style = MaterialTheme.typography.displayLarge.copy(fontSize = 54.sp),
                                color = colors.onCardRose
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "bpm",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.heartAccent,
                                modifier = Modifier.padding(bottom = 10.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .clip(ScallopCookieShape(lobes = 8, depthFraction = 0.09f))
                            .background(colors.heartAccent)
                            .expressiveHeartbeatPulse(enabled = rangeAvg != null),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                }
            }
        }

        // Prominent spline trend card (HR, SpO2, HRV, Stress) with interactive scrubbing + Min / Avg / Max
        item {
            val activeColor = when (chartMetric) {
                VitalsChartMetric.HR -> colors.heartAccent
                VitalsChartMetric.SPO2 -> colors.distanceAccent
                VitalsChartMetric.HRV -> colors.accentPrimary
                VitalsChartMetric.STRESS -> colors.calorieAccent
            }
            val activeBg = when (chartMetric) {
                VitalsChartMetric.HR -> colors.cardTintedRose
                VitalsChartMetric.SPO2 -> colors.cardTintedSky
                VitalsChartMetric.HRV -> colors.cardTintedLavender
                VitalsChartMetric.STRESS -> colors.cardTintedAmber
            }
            val activeFg = when (chartMetric) {
                VitalsChartMetric.HR -> colors.onCardRose
                VitalsChartMetric.SPO2 -> colors.onCardSky
                VitalsChartMetric.HRV -> colors.onCardLavender
                VitalsChartMetric.STRESS -> colors.onCardAmber
            }
            val window = when (state.heartRange) {
                TimeRange.WEEK -> weekWindow
                TimeRange.MONTH -> monthWindow
                TimeRange.DAY -> emptyList()
            }
            fun metricOf(v: com.qorehealth.core.domain.model.VitalsSummary?): Int? = when (chartMetric) {
                VitalsChartMetric.HR -> v?.avgHeartRateBpm
                VitalsChartMetric.SPO2 -> v?.spo2Percent
                VitalsChartMetric.HRV -> v?.hrvMs
                VitalsChartMetric.STRESS -> v?.stressScore
            }

            val dayPoints = if (chartMetric == VitalsChartMetric.HR && state.heartRange == TimeRange.DAY) {
                state.heartRateSamples.map {
                    FormatUtils.timeOfDay(it.timestampEpochMs, it.timeZoneId) to it.bpm.toFloat()
                }
            } else {
                emptyList()
            }
            val rangePoints = if (state.heartRange != TimeRange.DAY) {
                window.mapNotNull { (d, v) ->
                    metricOf(v)?.let { FormatUtils.shortDate(d) to it.toFloat() }
                }
            } else {
                emptyList()
            }
            val values = if (state.heartRange == TimeRange.DAY) dayPoints.map { it.second } else rangePoints.map { it.second }
            val pointLabels = if (state.heartRange == TimeRange.DAY) dayPoints.map { it.first } else rangePoints.map { it.first }
            val labels = when (state.heartRange) {
                TimeRange.DAY -> {
                    if (pointLabels.size >= 3) {
                        val firstLbl = pointLabels.first()
                        val midLbl = pointLabels[pointLabels.size / 2]
                        val lastLbl = pointLabels.last()
                        if (midLbl == firstLbl || midLbl == lastLbl) listOf(firstLbl, lastLbl).distinct()
                        else listOf(firstLbl, midLbl, lastLbl)
                    } else pointLabels.distinct()
                }
                TimeRange.WEEK -> window.filter { metricOf(it.second) != null }.map { (d, _) ->
                    d.dayOfWeek.name.take(3).lowercase().replaceFirstChar { c -> c.uppercase() }
                }
                TimeRange.MONTH -> {
                    val pts = window.filter { metricOf(it.second) != null }
                    if (pts.size >= 3) {
                        listOf("${pts.first().first.dayOfMonth}", "${pts[pts.size / 2].first.dayOfMonth}", "${pts.last().first.dayOfMonth}")
                    } else pts.map { "${it.first.dayOfMonth}" }
                }
            }
            val minVal = if (chartMetric == VitalsChartMetric.HR) rangeMin else values.minOrNull()?.roundToInt()
            val avgVal = if (chartMetric == VitalsChartMetric.HR) rangeAvg else values.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
            val maxVal = if (chartMetric == VitalsChartMetric.HR) rangeMax else values.maxOrNull()?.roundToInt()
            val fmt: (Float) -> String = { v ->
                when (chartMetric) {
                    VitalsChartMetric.HR -> "${v.roundToInt()} bpm"
                    VitalsChartMetric.SPO2 -> "${v.roundToInt()}%"
                    VitalsChartMetric.HRV -> "${v.roundToInt()} ms"
                    VitalsChartMetric.STRESS -> "${v.roundToInt()}"
                }
            }

            QoreCard(
                modifier = Modifier.expressiveEnter(index = 1),
                shape = RoundedCornerShape(28.dp),
                contentPadding = 18.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VitalsChartMetric.entries.forEach { m ->
                        val selected = chartMetric == m
                        Surface(
                            onClick = { chartMetric = m },
                            shape = ExpressiveShapes.Pill,
                            color = if (selected) activeColor else colors.surfaceContainer,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = m.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) Color.White else colors.textPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RangeStatChip("Min", minVal?.let { if (chartMetric == VitalsChartMetric.SPO2) "$it%" else "$it" } ?: "–", colors.surfaceContainer, colors.textPrimary)
                    RangeStatChip("Avg", avgVal?.let { if (chartMetric == VitalsChartMetric.SPO2) "$it%" else "$it" } ?: "–", activeBg, activeFg)
                    RangeStatChip("Max", maxVal?.let { if (chartMetric == VitalsChartMetric.SPO2) "$it%" else "$it" } ?: "–", colors.surfaceContainer, colors.textPrimary)
                }
                Spacer(Modifier.height(14.dp))
                AnimatedContent(
                    targetState = state.heartRange to chartMetric,
                    transitionSpec = {
                        (fadeIn(QoreMotion.effectsEnter()) + scaleIn(QoreMotion.spatialDefault(), 0.96f)) togetherWith fadeOut(QoreMotion.effectsDefault(140))
                    },
                    label = "hrRangeChart"
                ) { _ ->
                    if (values.size >= 2) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ExpressiveHeartCurveChart(
                                values = values,
                                labels = labels,
                                lineColor = activeColor,
                                pointLabels = pointLabels,
                                formatValue = fmt
                            )
                            val expectedCount = when (state.heartRange) {
                                TimeRange.WEEK -> 7
                                TimeRange.MONTH -> 30
                                TimeRange.DAY -> values.size
                            }
                            if (state.heartRange != TimeRange.DAY && values.size < expectedCount) {
                                Text(
                                    text = "Showing ${values.size} of $expectedCount days with readings.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    } else {
                        val hint = if (state.heartRange == TimeRange.DAY && chartMetric != VitalsChartMetric.HR) {
                            "Switch to Week or Month to view ${chartMetric.label} trends."
                        } else {
                            "More readings needed to draw your curve."
                        }
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }

        // Distinct tonal sections: Resting / Max / HRV
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                VitalsTonalTile(
                    icon = Icons.Rounded.Favorite,
                    iconTint = colors.heartAccent,
                    value = avgRestingHr?.toString() ?: "–",
                    unit = "bpm",
                    label = "Resting HR",
                    bg = colors.cardTintedRose,
                    fg = colors.onCardRose,
                    shape = ExpressiveShapes.AsymmetricStart,
                    modifier = Modifier.weight(1f)
                )
                VitalsTonalTile(
                    icon = Icons.Rounded.MonitorHeart,
                    iconTint = colors.heartAccent,
                    value = rangeMax?.toString() ?: "–",
                    unit = "bpm",
                    label = "Max HR",
                    bg = colors.cardTintedAmber,
                    fg = colors.onCardAmber,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                VitalsTonalTile(
                    icon = Icons.Rounded.Bloodtype,
                    iconTint = colors.accentPrimary,
                    value = avgHrv?.toString() ?: "–",
                    unit = "ms",
                    label = "HRV",
                    bg = colors.cardTintedLavender,
                    fg = colors.onCardLavender,
                    shape = ExpressiveShapes.AsymmetricEnd,
                    modifier = Modifier.weight(1f),
                    onClick = { chartMetric = VitalsChartMetric.HRV }
                )
            }
        }

        // SpO2 & Stress
        item {
            val stressValue = avgStress?.let {
                when (it) {
                    in 0..29 -> "Low"
                    in 30..59 -> "Mid"
                    else -> "High"
                }
            } ?: "–"
            val stressUnit = avgStress?.let { "($it)" } ?: ""
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                VitalsTonalTile(
                    icon = Icons.Rounded.WaterDrop,
                    iconTint = colors.distanceAccent,
                    value = avgSpo2?.let { "$it%" } ?: "–",
                    unit = "avg",
                    label = "Blood Oxygen (SpO₂)",
                    bg = colors.cardTintedSky,
                    fg = colors.onCardSky,
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier.weight(1f),
                    onClick = { chartMetric = VitalsChartMetric.SPO2 }
                )
                VitalsTonalTile(
                    icon = Icons.Rounded.SelfImprovement,
                    iconTint = colors.calorieAccent,
                    value = stressValue,
                    unit = stressUnit,
                    label = "Stress Level",
                    bg = colors.cardTintedAmber,
                    fg = colors.onCardAmber,
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier.weight(1f),
                    onClick = { chartMetric = VitalsChartMetric.STRESS }
                )
            }
        }

        // Informational disclaimer banner
        item {
            QoreCard(containerColor = colors.surfaceContainer, shape = RoundedCornerShape(22.dp), contentPadding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = colors.accentPrimary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "For everyday wellness only. Not for medical use. Talk to a doctor if something feels off.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun RangeStatChip(label: String, value: String, bg: Color, fg: Color) {
    Surface(shape = ExpressiveShapes.Pill, color = bg) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("$label ", style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.72f))
            Text(value, style = MaterialTheme.typography.labelLarge, color = fg)
        }
    }
}

@Composable
private fun VitalsTonalTile(
    icon: ImageVector,
    iconTint: Color,
    value: String,
    unit: String,
    label: String,
    bg: Color,
    fg: Color,
    shape: androidx.compose.ui.graphics.Shape,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    QoreCard(modifier = modifier, containerColor = bg, shape = shape, contentPadding = 15.dp, onClick = onClick) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(iconTint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = iconTint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = fg, maxLines = 1)
            if (unit.isNotEmpty()) {
                Spacer(Modifier.width(3.dp))
                Text(unit, style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.72f), modifier = Modifier.padding(bottom = 4.dp))
            }
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.75f))
    }
}
