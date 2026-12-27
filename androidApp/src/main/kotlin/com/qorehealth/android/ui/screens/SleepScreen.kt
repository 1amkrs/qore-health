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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Info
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import com.qorehealth.android.ui.FormatUtils
import com.qorehealth.android.ui.QoreUiState
import com.qorehealth.android.ui.components.BarDatum
import com.qorehealth.android.ui.components.EmptyStateCard
import com.qorehealth.android.ui.components.ExpressiveBarChart
import com.qorehealth.android.ui.components.ExpressiveConnectedButtonGroup
import com.qorehealth.android.ui.components.ExpressiveHypnogram
import com.qorehealth.android.ui.components.QoreCard
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import com.qorehealth.android.ui.components.QoreMotion
import com.qorehealth.android.ui.components.ScallopCookieShape
import com.qorehealth.android.ui.components.expressiveEnter
import com.qorehealth.android.ui.components.rememberAnimatedInt
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.SleepSession
import com.qorehealth.core.domain.model.TimeRange
import com.qorehealth.core.domain.usecase.HealthMath

@Composable
fun SleepScreen(
    state: QoreUiState,
    bottomContentPadding: Dp = 108.dp,
    onSelectRange: (TimeRange) -> Unit,
    onSelectDate: (LocalDate) -> Unit = {}
) {
    val colors = QoreTheme.colors
    val sleep = state.selectedSleep

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Sleep",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.textPrimary
                )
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
            ExpressiveConnectedButtonGroup(selected = state.sleepRange, onSelect = onSelectRange)
        }

        val rangeDays = when (state.sleepRange) {
            TimeRange.DAY -> 1
            TimeRange.WEEK -> 7
            TimeRange.MONTH -> 30
        }
        val rangeWindow = HealthMath.sleepCalendarWindow(state.sleepSessions, state.selectedDate, rangeDays)
        val rangeSessions = if (state.sleepRange == TimeRange.DAY) {
            listOfNotNull(sleep)
        } else {
            rangeWindow.mapNotNull { it.second }
        }

        if (rangeSessions.isEmpty()) {
            item {
                val baseMsg = "Wear your device overnight to track sleep and trends."
                EmptyStateCard(
                    icon = Icons.Rounded.Bedtime,
                    title = if (state.sleepRange == TimeRange.DAY) "No sleep for this night" else "No sleep logged yet",
                    message = state.sleepSyncNote?.let { "$it $baseMsg" } ?: baseMsg
                )
            }
            return@LazyColumn
        }

        // Expressive Sleep Hero (range-aware) + Scalloped Sleep Score Badge (score only if present!)
        item {
            val headlineMin = if (state.sleepRange == TimeRange.DAY) {
                sleep?.totalDurationMinutes ?: 0
            } else {
                HealthMath.averageSleepMinutes(rangeSessions) ?: 0
            }
            QoreCard(
                modifier = Modifier.expressiveEnter(index = 0),
                containerColor = colors.heroCardBg,
                shape = ExpressiveShapes.HeroTopCard,
                contentPadding = 20.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (state.sleepRange) {
                                TimeRange.DAY -> FormatUtils.shortDate(sleep?.date ?: state.selectedDate).uppercase()
                                TimeRange.WEEK -> "7-DAY AVERAGE"
                                TimeRange.MONTH -> "30-DAY AVERAGE"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accentPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = FormatUtils.durationHoursMinutes(headlineMin),
                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 46.sp),
                            color = colors.heroCardText
                        )
                        Text(
                            text = when {
                                state.sleepRange != TimeRange.DAY -> "Average asleep"
                                sleep?.id?.startsWith("ble-nap-") == true -> "Nap"
                                else -> "Asleep"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            color = colors.heroCardSubtle
                        )
                        if (state.sleepStreakDays >= 2) {
                            Spacer(Modifier.height(8.dp))
                            Surface(
                                shape = ExpressiveShapes.Pill,
                                color = colors.cardTintedMint
                            ) {
                                Text(
                                    text = "${state.sleepStreakDays}d sleep streak",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onCardMint,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    if (state.sleepRange == TimeRange.DAY) sleep?.sleepScore?.let { score ->
                        val animScore = rememberAnimatedInt(score)
                        val quality = when {
                            score >= 85 -> "Good"
                            score >= 70 -> "Fair"
                            else -> "Rest"
                        }
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(ScallopCookieShape(lobes = 10, depthFraction = 0.08f))
                                .background(colors.sleepDeep),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "$animScore",
                                    style = MaterialTheme.typography.headlineLarge.copy(fontSize = 30.sp),
                                    color = Color.White
                                )
                                Text(
                                    text = quality,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.sleepRange == TimeRange.DAY && sleep != null) {
            if (sleep.stages.isNotEmpty()) {
                item {
                    QoreCard(shape = RoundedCornerShape(28.dp), contentPadding = 18.dp) {
                        ExpressiveHypnogram(
                            segments = sleep.stages,
                            startLabel = FormatUtils.timeOfDay(sleep.startEpochMs, sleep.timeZoneId),
                            endLabel = FormatUtils.timeOfDay(sleep.endEpochMs, sleep.timeZoneId)
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StageLegendPill("Deep", colors.sleepDeep, Modifier.weight(1f))
                            StageLegendPill("Light", colors.sleepLight, Modifier.weight(1f))
                            StageLegendPill("REM", colors.sleepRem, Modifier.weight(1f))
                            StageLegendPill("Awake", colors.sleepAwake, Modifier.weight(1f))
                        }
                    }
                }
            }

            if (HealthMath.hasAnySleepStage(sleep)) {
                item {
                    QoreCard(shape = RoundedCornerShape(28.dp), contentPadding = 18.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            sleep.deepMinutes?.let { SleepStageBarRow("Deep", it, sleep, colors.sleepDeep) }
                            sleep.lightMinutes?.let { SleepStageBarRow("Light", it, sleep, colors.sleepLight) }
                            sleep.remMinutes?.let { SleepStageBarRow("REM", it, sleep, colors.sleepRem) }
                            sleep.awakeMinutes?.let { SleepStageBarRow("Awake", it, sleep, colors.sleepAwake) }
                        }
                    }
                }
            } else {
                item {
                    QoreCard(containerColor = colors.surfaceContainer, shape = RoundedCornerShape(22.dp), contentPadding = 14.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = colors.accentPrimary)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Sleep stages aren't available for this night.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }
        } else {
            item {
                val days = if (state.sleepRange == TimeRange.WEEK) 7 else 30
                val window = HealthMath.sleepCalendarWindow(state.sleepSessions, state.selectedDate, days)
                val bars = window.mapIndexed { idx, (date, s) ->
                    val label = if (state.sleepRange == TimeRange.WEEK) {
                        date.dayOfWeek.name.take(3).lowercase().replaceFirstChar { it.uppercase() }
                    } else {
                        if (idx % 6 == 0 || idx == window.lastIndex) date.dayOfMonth.toString() else ""
                    }
                    val mins = s?.totalDurationMinutes ?: 0
                    BarDatum(
                        label = label,
                        value = mins / 60f,
                        highlight = idx == window.lastIndex,
                        detailLabel = FormatUtils.shortDate(date),
                        valueText = if (mins > 0) FormatUtils.durationHoursMinutes(mins) else "No sleep"
                    )
                }
                QoreCard(shape = RoundedCornerShape(28.dp), contentPadding = 18.dp) {
                    ExpressiveBarChart(
                        data = bars,
                        barColor = colors.sleepLight.copy(alpha = 0.55f),
                        highlightColor = colors.sleepDeep,
                        height = 156.dp
                    )
                }
            }
        }

        item {
            QoreCard(containerColor = colors.surfaceContainer, shape = RoundedCornerShape(22.dp), contentPadding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = colors.accentPrimary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Scores and stages appear when your device shares them.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun StageLegendPill(label: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = ExpressiveShapes.Pill,
        color = QoreTheme.colors.surfaceContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = QoreTheme.colors.textPrimary, maxLines = 1)
        }
    }
}

@Composable
private fun SleepStageBarRow(label: String, minutes: Int, session: SleepSession, barColor: Color) {
    val colors = QoreTheme.colors
    val fraction = HealthMath.sleepStageFraction(minutes, session)
    val pct = HealthMath.sleepStagePercent(minutes, session)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(barColor))
            Spacer(Modifier.width(10.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, modifier = Modifier.weight(1f))
            Text(FormatUtils.durationHoursMinutes(minutes), style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
            Spacer(Modifier.width(10.dp))
            Text("$pct%", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(ExpressiveShapes.Pill)
                .background(colors.surfaceContainer)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceAtLeast(0.03f))
                    .height(10.dp)
                    .clip(ExpressiveShapes.Pill)
                    .background(barColor)
            )
        }
    }
}
