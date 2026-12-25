package com.qorehealth.android.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.qorehealth.android.ui.components.workoutCategoryIcon
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.WorkoutCategory
import com.qorehealth.core.domain.model.WorkoutGoal
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WorkoutSetupSheet(
    hasStepSensor: Boolean,
    hasLocationPermission: Boolean,
    hasActivityPermission: Boolean,
    onStart: (
        category: WorkoutCategory,
        goal: WorkoutGoal,
        trackGps: Boolean,
        trackSteps: Boolean,
        useCountdown: Boolean
    ) -> Unit,
    onOpenManualLog: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = QoreTheme.colors
    var selectedCategory by remember { mutableStateOf(WorkoutCategory.RUN) }
    var goalType by remember { mutableIntStateOf(0) } // 0 = Open, 1 = Time, 2 = Distance
    var targetMinutes by remember { mutableFloatStateOf(30f) }
    var targetKm by remember { mutableFloatStateOf(5f) }
    var trackGps by remember { mutableStateOf(hasLocationPermission && selectedCategory.isOutdoor) }
    var trackSteps by remember { mutableStateOf(hasStepSensor && hasActivityPermission) }
    var useCountdown by remember { mutableStateOf(true) }
    var permissionNote by remember { mutableStateOf<String?>(null) }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        trackGps = granted
        permissionNote = if (granted) null else "Location declined. Route and distance will stay off."
    }

    val activityLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        trackSteps = granted
        permissionNote = if (granted) null else "Motion permission declined. Step counting stays off."
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Proceed with workout regardless; notification is purely optional.
    }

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Start workout",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )

            // Category chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WorkoutCategory.entries.forEach { cat ->
                    val selected = selectedCategory == cat
                    Surface(
                        shape = ExpressiveShapes.Pill,
                        color = if (selected) colors.accentPrimary else colors.surfaceContainer,
                        modifier = Modifier
                            .clip(ExpressiveShapes.Pill)
                            .clickable {
                                selectedCategory = cat
                                if (!cat.isOutdoor) {
                                    trackGps = false
                                    if (goalType == 2) goalType = 0
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = workoutCategoryIcon(cat),
                                contentDescription = null,
                                tint = if (selected) colors.onAccentPrimary else colors.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = cat.displayName,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) colors.onAccentPrimary else colors.textPrimary
                            )
                        }
                    }
                }
            }

            // Optional goal selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Target", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
                val options = buildList {
                    add(0 to "Open")
                    add(1 to "Time")
                    if (selectedCategory.isOutdoor) add(2 to "Distance")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    options.forEach { (id, label) ->
                        val active = goalType == id
                        Surface(
                            shape = ExpressiveShapes.Pill,
                            color = if (active) colors.cardTintedLavender else colors.surfaceContainer,
                            modifier = Modifier
                                .weight(1f)
                                .clip(ExpressiveShapes.Pill)
                                .clickable { goalType = id }
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) colors.onCardLavender else colors.textPrimary
                                )
                            }
                        }
                    }
                }
                if (goalType == 1) {
                    val mins = (targetMinutes / 5f).roundToInt() * 5
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Duration goal", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                        Text("$mins min", style = MaterialTheme.typography.titleMedium, color = colors.accentPrimary)
                    }
                    Slider(
                        value = targetMinutes,
                        onValueChange = { targetMinutes = it },
                        valueRange = 5f..180f,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.accentPrimary,
                            activeTrackColor = colors.accentPrimary,
                            inactiveTrackColor = colors.accentSoft
                        )
                    )
                } else if (goalType == 2 && selectedCategory.isOutdoor) {
                    val km = (targetKm * 2f).roundToInt() / 2f
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Distance goal", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                        Text("$km km", style = MaterialTheme.typography.titleMedium, color = colors.accentPrimary)
                    }
                    Slider(
                        value = targetKm,
                        onValueChange = { targetKm = it },
                        valueRange = 1f..42f,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.accentPrimary,
                            activeTrackColor = colors.accentPrimary,
                            inactiveTrackColor = colors.accentSoft
                        )
                    )
                }
            }

            // Sensor toggles (only real on-device sensors)
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colors.card,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    if (selectedCategory.isOutdoor) {
                        SetupToggleRow(
                            icon = Icons.Rounded.MyLocation,
                            title = "Track route (GPS)",
                            subtitle = "Stored only on this phone",
                            checked = trackGps,
                            onCheckedChange = { want ->
                                if (!want) {
                                    trackGps = false
                                    permissionNote = null
                                } else if (hasLocationPermission) {
                                    trackGps = true
                                } else {
                                    locationLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                }
                            }
                        )
                    }
                    if (hasStepSensor) {
                        SetupToggleRow(
                            icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
                            title = "Count phone steps",
                            subtitle = "Saved with workout summary",
                            checked = trackSteps,
                            onCheckedChange = { want ->
                                if (!want) {
                                    trackSteps = false
                                    permissionNote = null
                                } else if (hasActivityPermission || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                                    trackSteps = true
                                } else {
                                    activityLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                                }
                            }
                        )
                    }
                    SetupToggleRow(
                        icon = Icons.Rounded.Timer,
                        title = "3-2-1 countdown",
                        subtitle = "Short pause before starting",
                        checked = useCountdown,
                        onCheckedChange = { useCountdown = it }
                    )
                }
            }

            permissionNote?.let { note ->
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }

            Button(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && (trackGps || trackSteps)) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    val goal = when (goalType) {
                        1 -> WorkoutGoal.Time(((targetMinutes / 5f).roundToInt() * 5).coerceAtLeast(5))
                        2 -> if (selectedCategory.isOutdoor) {
                            WorkoutGoal.Distance(((targetKm * 2f).roundToInt() / 2.0) * 1000.0)
                        } else {
                            WorkoutGoal.None
                        }
                        else -> WorkoutGoal.None
                    }
                    onStart(selectedCategory, goal, trackGps, trackSteps, useCountdown)
                },
                shape = ExpressiveShapes.Pill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accentPrimary,
                    contentColor = colors.onAccentPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text("Start ${selectedCategory.displayName}", style = MaterialTheme.typography.titleMedium)
            }

            TextButton(
                onClick = onOpenManualLog,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text("Log a past workout instead", color = colors.textSecondary)
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun SetupToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = QoreTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = colors.accentPrimary, modifier = Modifier.size(21.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onAccentPrimary,
                checkedTrackColor = colors.accentPrimary
            )
        )
    }
}
