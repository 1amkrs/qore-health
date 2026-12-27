package com.qorehealth.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qorehealth.android.ui.FormatUtils
import com.qorehealth.android.ui.QoreUiState
import com.qorehealth.android.ui.components.BarDatum
import com.qorehealth.android.ui.components.EmptyStateCard
import com.qorehealth.android.ui.components.ExpressiveBarChart
import com.qorehealth.android.ui.components.ExpressiveSparkline
import com.qorehealth.android.ui.components.ExpressiveWavyCircularProgress
import com.qorehealth.android.ui.components.QoreCard
import com.qorehealth.android.ui.components.ScallopCookieShape
import com.qorehealth.android.ui.components.SectionHeader
import com.qorehealth.android.ui.components.expressiveEnter
import com.qorehealth.android.ui.components.expressiveHeartbeatPulse
import com.qorehealth.android.ui.components.rememberAnimatedInt
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.InsightTone
import com.qorehealth.core.domain.usecase.HealthMath
import com.qorehealth.core.protocol.BleConnectionState
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

@Composable
fun HomeScreen(
    state: QoreUiState,
    bottomContentPadding: Dp = 108.dp,
    onNavigateActivity: () -> Unit,
    onNavigateHeart: () -> Unit,
    onNavigateSleep: () -> Unit,
    onNavigateDevice: () -> Unit
) {
    val colors = QoreTheme.colors
    val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
    val activity = state.todayActivity
    val vitals = state.todayVitals
    val sleep = state.todaySleep
    val isConnected = state.bleConnectionState == BleConnectionState.CONNECTED

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = bottomContentPadding + 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Expressive editorial header + high-contrast device status chip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = FormatUtils.greetingForHour(now.hour),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textSecondary
                    )
                    Text(
                        text = state.goals.userName,
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.textPrimary
                    )
                    Text(
                        text = FormatUtils.shortDate(state.todayDate),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                }
                val deviceBattery = state.pairedDevice?.batteryPercent
                val isLowBattery = isConnected && deviceBattery != null && deviceBattery <= 20 && !state.batteryIsCharging
                Surface(
                    shape = ExpressiveShapes.Pill,
                    color = when {
                        isLowBattery -> colors.cardTintedRose
                        isConnected -> colors.cardTintedMint
                        else -> colors.surfaceContainer
                    },
                    modifier = Modifier
                        .clip(ExpressiveShapes.Pill)
                        .clickable(onClick = onNavigateDevice)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isLowBattery) {
                            Icon(
                                imageVector = Icons.Rounded.BatteryAlert,
                                contentDescription = "Low device battery",
                                tint = colors.heartAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "$deviceBattery%",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onCardRose
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(if (isConnected) colors.positiveGreen else colors.textSecondary.copy(alpha = 0.55f))
                            )
                            Spacer(Modifier.width(7.dp))
                            Icon(
                                imageVector = Icons.Rounded.Watch,
                                contentDescription = "Device status",
                                tint = if (isConnected) colors.onCardMint else colors.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (isConnected) "Online" else "Offline",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isConnected) colors.onCardMint else colors.textPrimary
                            )
                        }
                    }
                }
            }
        }

        // HERO STEP CENTERPIECE — asymmetrical tonal container + wavy progress ring
        item {
            val steps = activity?.steps ?: 0
            val animatedSteps = rememberAnimatedInt(steps)
            val goal = state.goals.dailySteps.coerceAtLeast(1)
            val progress = steps.toFloat() / goal.toFloat()
            val pct = rememberAnimatedInt(((steps * 100) / goal).coerceAtMost(999))

            QoreCard(
                modifier = Modifier.expressiveEnter(index = 1),
                containerColor = colors.heroCardBg,
                shape = ExpressiveShapes.HeroTopCard,
                contentPadding = 16.dp,
                onClick = onNavigateActivity
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = ExpressiveShapes.Pill,
                                color = colors.accentPrimary.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = if (activity != null) "$pct% of goal" else "Ready to move",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.heroCardText,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            if (state.stepStreakDays >= 2) {
                                Surface(
                                    shape = ExpressiveShapes.Pill,
                                    color = colors.cardTintedMint
                                ) {
                                    Text(
                                        text = "${state.stepStreakDays}d streak",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.onCardMint,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (activity != null) FormatUtils.steps(animatedSteps) else "–",
                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 36.sp, lineHeight = 40.sp),
                            color = colors.heroCardText,
                            maxLines = 1
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (activity != null) "steps today" else "no steps recorded",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            color = colors.heroCardSubtle
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Goal ${FormatUtils.steps(goal)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.heroCardSubtle
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    ExpressiveWavyCircularProgress(
                        progress = progress,
                        size = 118.dp,
                        strokeWidth = 10.dp,
                        waveAmplitude = 3.dp,
                        waveCount = 8,
                        trackColor = colors.accentPrimary.copy(alpha = 0.18f),
                        progressColor = colors.accentPrimary
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(ScallopCookieShape(lobes = 8, depthFraction = 0.08f))
                                .background(colors.accentPrimary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.DirectionsWalk,
                                contentDescription = null,
                                tint = colors.onAccentPrimary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }
        }

        // ASYMMETRIC BENTO GRID: Tall Heart Health card + stacked Distance & Calories
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .expressiveEnter(index = 2),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QoreCard(
                    modifier = Modifier
                        .weight(1.12f)
                        .fillMaxHeight(),
                    containerColor = colors.cardTintedRose,
                    shape = ExpressiveShapes.AsymmetricStart,
                    contentPadding = 16.dp,
                    onClick = onNavigateHeart
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(colors.heartAccent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Favorite,
                                    contentDescription = "Heart Health",
                                    tint = colors.heartAccent,
                                    modifier = Modifier
                                        .size(19.dp)
                                        .expressiveHeartbeatPulse(enabled = vitals?.avgHeartRateBpm != null)
                                )
                            }
                            vitals?.restingHeartRateBpm?.let { rhr ->
                                Surface(
                                    shape = ExpressiveShapes.Pill,
                                    color = colors.heartAccent.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = "RHR $rhr",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onCardRose,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Column {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = vitals?.avgHeartRateBpm?.toString() ?: "–",
                                    style = MaterialTheme.typography.displayMedium.copy(fontSize = 38.sp),
                                    color = colors.onCardRose
                                )
                                if (vitals?.avgHeartRateBpm != null) {
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "bpm",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.heartAccent,
                                        modifier = Modifier.padding(bottom = 7.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Heart Rate",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onCardRose.copy(alpha = 0.78f)
                            )
                        }
                        if (state.todayHeartRateSamples.size >= 2) {
                            Spacer(Modifier.height(10.dp))
                            ExpressiveSparkline(
                                values = state.todayHeartRateSamples.map { it.bpm.toFloat() },
                                color = colors.heartAccent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(34.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QoreCard(
                        modifier = Modifier.weight(1f),
                        containerColor = colors.cardTintedSky,
                        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 28.dp, bottomStart = 12.dp, bottomEnd = 12.dp),
                        contentPadding = 14.dp,
                        onClick = onNavigateActivity
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.distanceAccent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Route, contentDescription = null, tint = colors.distanceAccent, modifier = Modifier.size(19.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = activity?.let { FormatUtils.distanceKm(it.distanceMeters) } ?: "–",
                                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                                    color = colors.onCardSky,
                                    maxLines = 1
                                )
                                Text(
                                    text = "Distance",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onCardSky.copy(alpha = 0.72f)
                                )
                            }
                        }
                    }

                    QoreCard(
                        modifier = Modifier.weight(1f),
                        containerColor = colors.cardTintedAmber,
                        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 12.dp, bottomEnd = 28.dp),
                        contentPadding = 14.dp,
                        onClick = onNavigateActivity
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.calorieAccent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = colors.calorieAccent, modifier = Modifier.size(19.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = activity?.let { FormatUtils.steps(it.caloriesKcal) } ?: "–",
                                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                                    color = colors.onCardAmber,
                                    maxLines = 1
                                )
                                Text(
                                    text = "kcal",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onCardAmber.copy(alpha = 0.72f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // SLEEP SUMMARY HERO
        item {
                QoreCard(
                    modifier = Modifier.expressiveEnter(index = 3),
                    containerColor = colors.cardTintedLavender,
                    shape = RoundedCornerShape(26.dp),
                    contentPadding = 13.dp,
                    onClick = onNavigateSleep
                ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(ScallopCookieShape(lobes = 8, depthFraction = 0.08f))
                            .background(colors.sleepDeep),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (sleep?.id?.startsWith("ble-nap-") == true) "Nap" else "Sleep",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onCardLavender.copy(alpha = 0.75f)
                        )
                        Text(
                            text = sleep?.let { FormatUtils.durationHoursMinutes(it.totalDurationMinutes) } ?: "Not recorded yet",
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp),
                            color = colors.onCardLavender
                        )
                    }
                    if (sleep?.sleepScore != null) {
                        Surface(
                            shape = ExpressiveShapes.Pill,
                            color = colors.sleepDeep
                        ) {
                            Text(
                                text = "Score ${sleep.sleepScore}",
                                style = MaterialTheme.typography.labelMedium,
                                color = androidx.compose.ui.graphics.Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.onCardLavender)
                }
            }
        }

        // WEEKLY CHART OR HONEST EMPTY STATE
        if (state.activities.isNotEmpty()) {
            item {
                val week = HealthMath.activityCalendarWindow(state.activities, state.todayDate, 7)
                val bars = week.mapIndexed { idx, (date, rec) ->
                    val label = date.dayOfWeek.name.take(3).lowercase().replaceFirstChar { it.uppercase() }
                    BarDatum(label = label, value = (rec?.steps ?: 0).toFloat(), highlight = idx == week.lastIndex)
                }
                Column(
                    modifier = Modifier.expressiveEnter(index = 4),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(
                        title = "This Week",
                        actionLabel = "Explore",
                        onAction = onNavigateActivity
                    )
                    QoreCard(shape = RoundedCornerShape(26.dp), contentPadding = 14.dp) {
                        ExpressiveBarChart(data = bars, height = 84.dp)
                    }
                }
            }
        } else {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Watch,
                    title = "Connect a device",
                    message = "Pair a supported health band, watch, or ring to see your daily stats.",
                    actionLabel = "Connect a device",
                    onAction = onNavigateDevice
                )
            }
        }

        // INSIGHT CHIP
        item {
            val topInsight = state.insights.firstOrNull()
            if (topInsight != null) {
                val bg = when (topInsight.tone) {
                    InsightTone.POSITIVE -> colors.cardTintedMint
                    InsightTone.CAUTION -> colors.surfaceContainer
                    InsightTone.INFO -> colors.surfaceContainer
                }
                val fg = when (topInsight.tone) {
                    InsightTone.POSITIVE -> colors.onCardMint
                    InsightTone.CAUTION -> colors.textPrimary
                    InsightTone.INFO -> colors.textPrimary
                }
                val badgeBg = when (topInsight.tone) {
                    InsightTone.POSITIVE -> colors.positiveGreen
                    InsightTone.CAUTION -> colors.accentPrimary
                    InsightTone.INFO -> colors.accentPrimary
                }
                QoreCard(
                    modifier = Modifier.expressiveEnter(index = 5),
                    containerColor = bg,
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = 14.dp
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(ScallopCookieShape(lobes = 8, depthFraction = 0.08f))
                                .background(badgeBg),
                            contentAlignment = Alignment.Center
                        ) {
                            val insightIcon = when {
                                topInsight.tone == InsightTone.POSITIVE -> Icons.Rounded.AutoAwesome
                                topInsight.title.contains("heart", ignoreCase = true) ||
                                    topInsight.title.contains("rhr", ignoreCase = true) -> Icons.Rounded.Favorite
                                topInsight.title.contains("sleep", ignoreCase = true) ||
                                    topInsight.title.contains("nap", ignoreCase = true) -> Icons.Rounded.Bedtime
                                else -> Icons.Rounded.Info
                            }
                            Icon(
                                imageVector = insightIcon,
                                contentDescription = null,
                                tint = androidx.compose.ui.graphics.Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(topInsight.title, style = MaterialTheme.typography.titleMedium, color = fg)
                            Text(topInsight.message, style = MaterialTheme.typography.bodyMedium, color = fg.copy(alpha = 0.78f))
                        }
                    }
                }
            }
        }

        item {
            val syncLabel = FormatUtils.relativeSyncTime(state.latestCheckpoint?.lastSyncEpochMs)
            Text(
                text = if (state.latestCheckpoint != null) "Synced $syncLabel · Private on your phone" else "Not synced yet · Private on your phone",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}
