package com.qorehealth.android.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qorehealth.android.ui.FormatUtils
import com.qorehealth.android.ui.components.RoutePolylineCanvas
import com.qorehealth.android.ui.components.SmoothHeartRateSparkline
import com.qorehealth.android.ui.components.workoutCategoryIcon
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.LiveWorkoutState
import com.qorehealth.core.domain.usecase.HealthMath
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

@Composable
fun WorkoutSummaryScreen(
    state: LiveWorkoutState,
    onSave: (title: String, caloriesKcal: Int?) -> Unit,
    onDiscard: () -> Unit
) {
    val colors = QoreTheme.colors
    var title by remember { mutableStateOf(state.category.displayName) }
    var caloriesText by remember { mutableStateOf("") }
    var confirmDiscard by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }

    BackHandler { if (!submitted) confirmDiscard = true }

    val dateLine = remember(state.startedAtEpochMs) {
        if (state.startedAtEpochMs > 0L) {
            val tz = TimeZone.currentSystemDefault()
            val d = Instant.fromEpochMilliseconds(state.startedAtEpochMs).toLocalDateTime(tz).date
            "${FormatUtils.shortDate(d)} · ${FormatUtils.timeOfDay(state.startedAtEpochMs, tz.id)}"
        } else {
            state.category.displayName
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.cardTintedMint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = workoutCategoryIcon(state.category),
                    contentDescription = null,
                    tint = colors.onCardMint,
                    modifier = Modifier.size(28.dp)
                )
            }
            Column {
                Text(
                    text = state.category.completedTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary
                )
                Text(dateLine, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            }
        }

        // Captured stats grid (zero fabricated metrics)
        val stats = buildList {
            add(Triple("Duration", HealthMath.formatTimer(state.elapsedMs), colors.cardTintedLavender to colors.onCardLavender))
            if (state.trackGps && state.distanceMeters >= 10.0) {
                add(Triple("Distance", FormatUtils.distanceKm(state.distanceMeters), colors.cardTintedSky to colors.onCardSky))
            }
            state.avgPaceSecPerKm?.let {
                add(Triple("Avg pace", "${HealthMath.formatPace(it)} /km", colors.cardTintedMint to colors.onCardMint))
            }
            if (state.trackSteps && state.steps > 0) {
                add(Triple("Steps", FormatUtils.steps(state.steps), colors.cardTintedAmber to colors.onCardAmber))
            }
            val avgHr = state.avgHeartRateBpm ?: state.liveHeartRateBpm
            avgHr?.let {
                add(Triple("Avg HR", "$it bpm", colors.cardTintedRose to colors.onCardRose))
            }
            state.maxHeartRateBpm?.let {
                add(Triple("Max HR", "$it bpm", colors.cardTintedRose to colors.onCardRose))
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            stats.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { (label, value, colorPair) ->
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(24.dp),
                            color = colorPair.first
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorPair.second.copy(alpha = 0.72f)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    value,
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontSize = 24.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = colorPair.second
                                )
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        if (state.heartRateSamplesBpm.size >= 2) {
            Text("Heart rate", style = MaterialTheme.typography.titleSmall, color = colors.textSecondary)
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colors.cardTintedRose,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${state.heartRateSamplesBpm.size} readings",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onCardRose.copy(alpha = 0.7f)
                        )
                        Text(
                            text = "${state.heartRateSamplesBpm.minOrNull()}–${state.heartRateSamplesBpm.maxOrNull()} bpm",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = colors.onCardRose
                        )
                    }
                    SmoothHeartRateSparkline(
                        samples = state.heartRateSamplesBpm,
                        lineColor = colors.heartAccent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(76.dp)
                    )
                }
            }
        }

        if (state.routePoints.size >= 2) {
            Text("Route", style = MaterialTheme.typography.titleSmall, color = colors.textSecondary)
            RoutePolylineCanvas(points = state.routePoints, modifier = Modifier.fillMaxWidth())
        }

        if (state.splits.isNotEmpty()) {
            Text("Splits", style = MaterialTheme.typography.titleSmall, color = colors.textSecondary)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colors.card,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    state.splits.forEach { split ->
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

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Title") },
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

        OutlinedTextField(
            value = caloriesText,
            onValueChange = { caloriesText = it.filter { c -> c.isDigit() } },
            label = { Text("Calories burned in kcal (optional)") },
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

        Spacer(Modifier.height(4.dp))

        Button(
            onClick = {
                if (!submitted) {
                    submitted = true
                    onSave(title, caloriesText.toIntOrNull())
                }
            },
            enabled = !submitted,
            shape = ExpressiveShapes.Pill,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.accentPrimary,
                contentColor = colors.onAccentPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Text("Save workout", style = MaterialTheme.typography.titleMedium)
        }

        TextButton(
            onClick = { confirmDiscard = true },
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text("Discard workout", color = colors.heartAccent)
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            containerColor = colors.surfaceLow,
            title = { Text("Discard workout?", color = colors.textPrimary) },
            text = { Text("This session will not be saved to your history.", color = colors.textSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDiscard = false
                        onDiscard()
                    }
                ) {
                    Text("Discard", color = colors.heartAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) {
                    Text("Keep", color = colors.textPrimary)
                }
            }
        )
    }
}
