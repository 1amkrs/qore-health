package com.qorehealth.android.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qorehealth.android.ui.components.QoreCard
import com.qorehealth.android.ui.components.QoreModalBottomSheet
import com.qorehealth.android.ui.components.QoreMotion
import com.qorehealth.android.ui.components.rememberIsLandscape
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.BodyMeasureEntry
import com.qorehealth.core.domain.model.BodyMeasureKey
import com.qorehealth.core.domain.model.EquipmentPlace
import com.qorehealth.core.domain.model.ExerciseDef
import com.qorehealth.core.domain.model.RoutineDef
import com.qorehealth.core.domain.usecase.BodyCompositionInput
import com.qorehealth.core.domain.usecase.BodyCompositionMath
import com.qorehealth.core.domain.usecase.BodyCompositionReport
import com.qorehealth.core.domain.usecase.BodyTipTone
import com.qorehealth.core.domain.usecase.BodyTrainingGoal
import com.qorehealth.core.domain.usecase.BodyWorkoutRecommendation
import com.qorehealth.core.domain.usecase.CompositionRating
import com.qorehealth.core.protocol.ScaleStatus
import com.qorehealth.core.protocol.SmartScaleState
import java.util.Locale
import kotlin.math.abs

private enum class BodyTab(val label: String) {
    OVERVIEW("Overview"),
    FAT("Fat"),
    MUSCLE("Muscle"),
    HYDRATION("Water & fuel")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BodyCompositionScreen(
    measures: List<BodyMeasureEntry>,
    smartScaleState: SmartScaleState,
    ageYears: Int,
    heightCm: Int,
    isMale: Boolean,
    targetWeightKg: Double? = null,
    trainingGoalOverride: BodyTrainingGoal? = null,
    autoWeighInEnabled: Boolean = true,
    onToggleAutoWeighIn: (Boolean) -> Unit = {},
    routines: List<RoutineDef> = emptyList(),
    exercises: List<ExerciseDef> = emptyList(),
    equipmentPlace: EquipmentPlace = EquipmentPlace.ALL,
    onBack: () -> Unit,
    onStartWeighIn: () -> Unit,
    onStopWeighIn: () -> Unit,
    onSaveWeighIn: (weightKg: Double, bodyFatPercent: Double?) -> Unit,
    onUpdateProfile: (heightCm: Int, age: Int, isMale: Boolean) -> Unit,
    onSetTargetWeight: (Double?) -> Unit = {},
    onOpenWorkouts: () -> Unit = {}
) {
    val colors = QoreTheme.colors
    val isLandscape = rememberIsLandscape()
    var showLogDialog by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showTargetDialog by remember { mutableStateOf(false) }
    var showExplainSheet by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(BodyTab.OVERVIEW) }

    val sortedWeights = remember(measures) {
        measures.filter { it.key == BodyMeasureKey.WEIGHT }.sortedBy { it.dateEpochMs }
    }
    val latestWeightEntry = sortedWeights.lastOrNull()
    val previousWeightKg = if (sortedWeights.size >= 2) sortedWeights[sortedWeights.lastIndex - 1].value else null
    val latestBfEntry = remember(measures) {
        measures.filter { it.key == BodyMeasureKey.BODY_FAT }.maxByOrNull { it.dateEpochMs }
    }

    val activeWeightKg = smartScaleState.latestReading?.weightKg ?: latestWeightEntry?.value
    val weightDeltaKg = if (activeWeightKg != null && previousWeightKg != null &&
        abs(activeWeightKg - previousWeightKg) >= 0.05
    ) {
        activeWeightKg - previousWeightKg
    } else null

    val savedImpedanceOhm = remember(latestWeightEntry?.note) {
        BodyCompositionMath.parseImpedanceFromNote(latestWeightEntry?.note)
    }
    val activeImpedance = smartScaleState.latestReading?.impedanceOhm ?: savedImpedanceOhm
    val report = remember(activeWeightKg, heightCm, ageYears, isMale, activeImpedance, latestBfEntry?.value, targetWeightKg) {
        activeWeightKg?.let { w ->
            BodyCompositionMath.calculate(
                BodyCompositionInput(
                    weightKg = w,
                    heightCm = heightCm.toDouble(),
                    ageYears = ageYears,
                    isMale = isMale,
                    impedanceOhm = activeImpedance,
                    knownBodyFatPercent = if (activeImpedance == null) latestBfEntry?.value else null,
                    targetWeightKg = targetWeightKg
                )
            )
        }
    }

    val scaleBusy = smartScaleState.status == ScaleStatus.SCANNING ||
        smartScaleState.status == ScaleStatus.CONNECTING ||
        smartScaleState.status == ScaleStatus.CONNECTED

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .navigationBarsPadding()
    ) {
        // Minimal top header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                }
                Text("Body composition", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            }
            Row {
                IconButton(onClick = { showLogDialog = true }) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Log weight", tint = colors.accentPrimary)
                }
                IconButton(onClick = { showExplainSheet = true }) {
                    Icon(Icons.Rounded.Info, contentDescription = "How it works", tint = colors.textSecondary)
                }
            }
        }

        if (report == null) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    QoreCard(containerColor = colors.card, shape = RoundedCornerShape(30.dp), contentPadding = 28.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(colors.cardTintedLavender),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.MonitorWeight, contentDescription = null, tint = colors.accentPrimary, modifier = Modifier.size(32.dp))
                            }
                            Text("Ready for your first weigh-in", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                            Text(
                                text = "$ageYears y · $heightCm cm · ${if (isMale) "Male" else "Female"}",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.accentPrimary,
                                modifier = Modifier.clickable { showProfileDialog = true }
                            )
                            Surface(
                                onClick = { showTargetDialog = true },
                                shape = ExpressiveShapes.Pill,
                                color = colors.surfaceContainer
                            ) {
                                Text(
                                    text = targetWeightKg?.let { "Goal ${fmt(it, 1)} kg · Edit" } ?: "Set target weight",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                            Text(
                                text = smartScaleState.statusMessage?.takeIf { scaleBusy }
                                    ?: "Step barefoot on your Dr Trust scale or log a weight by hand.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    onClick = { onToggleAutoWeighIn(!autoWeighInEnabled) },
                                    shape = ExpressiveShapes.Pill,
                                    color = if (autoWeighInEnabled) colors.positiveGreen.copy(alpha = 0.16f) else colors.surfaceContainer
                                ) {
                                    Text(
                                        text = if (autoWeighInEnabled) "Auto on" else "Auto off",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (autoWeighInEnabled) colors.positiveGreen else colors.textSecondary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                    )
                                }
                                if (scaleBusy) {
                                    OutlinedButton(onClick = onStopWeighIn, shape = ExpressiveShapes.Pill) {
                                        Text("Stop")
                                    }
                                } else {
                                    Button(onClick = onStartWeighIn, shape = ExpressiveShapes.Pill) {
                                        Text("Weigh in")
                                    }
                                }
                                OutlinedButton(onClick = { showLogDialog = true }, shape = ExpressiveShapes.Pill) {
                                    Text("Log")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val tips = remember(report) { BodyCompositionMath.buildImprovementTips(report) }
            val workoutRec = remember(report, routines, exercises, equipmentPlace, trainingGoalOverride) {
                BodyCompositionMath.recommendWorkout(
                    report = report,
                    routines = routines,
                    exercises = exercises,
                    equipmentPlace = equipmentPlace,
                    goalOverride = trainingGoalOverride
                )
            }
            val heroBlock: @Composable () -> Unit = {
                BodyHeroSummary(
                    report = report,
                    weightDeltaKg = weightDeltaKg,
                    scaleBusy = scaleBusy,
                    scaleMessage = smartScaleState.statusMessage,
                    ageYears = ageYears,
                    heightCm = heightCm,
                    isMale = isMale,
                    autoWeighInEnabled = autoWeighInEnabled,
                    onToggleAutoWeighIn = onToggleAutoWeighIn,
                    onEditProfile = { showProfileDialog = true },
                    onEditTargetWeight = { showTargetDialog = true },
                    onStartWeighIn = onStartWeighIn,
                    onStopWeighIn = onStopWeighIn
                )
            }
            val makeupBlock: @Composable () -> Unit = {
                BodyMakeupBarCard(report = report, onSelectTab = { selectedTab = it })
            }
            val detailBlock: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(BodyTab.entries) { tab ->
                            val active = tab == selectedTab
                            Surface(
                                onClick = { selectedTab = tab },
                                shape = ExpressiveShapes.Pill,
                                color = if (active) colors.accentPrimary else colors.surfaceContainer
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (active) colors.onAccentPrimary else colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }

                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = { fadeIn(QoreMotion.effectsEnter()) togetherWith fadeOut(QoreMotion.effectsDefault(100)) },
                        label = "bodyTabSwitch"
                    ) { tab ->
                        when (tab) {
                            BodyTab.OVERVIEW -> OverviewTabContent(
                                report = report,
                                tips = tips,
                                workoutRec = workoutRec,
                                onEditTargetWeight = { showTargetDialog = true },
                                onOpenWorkouts = onOpenWorkouts
                            )
                            BodyTab.FAT -> {
                                val bfLow = if (report.isMale) 6.0 else 14.0
                                val bfHigh = if (report.isMale) 32.0 else 40.0
                                val bfHealthy = if (report.isMale) 10.0 to 18.0 else 18.0 to 25.0
                                DetailListCard(
                                    title = "Fat",
                                    rows = listOf(
                                        DetailRowData(
                                            label = "Body fat",
                                            helper = "${bfHealthy.first.toInt()}–${bfHealthy.second.toInt()}%",
                                            value = "${fmt(report.bodyFatPercent, 1)}%",
                                            rating = report.bodyFatRating,
                                            gauge = RangeGaugeSpec(report.bodyFatPercent, bfLow, bfHigh, bfHealthy.first, bfHealthy.second)
                                        ),
                                        DetailRowData(
                                            label = "Fat mass",
                                            value = "${fmt(report.fatMassKg, 1)} kg",
                                            rating = null
                                        ),
                                        DetailRowData(
                                            label = "Under-skin fat",
                                            value = "${fmt(report.subcutaneousFatPercent, 1)}%",
                                            rating = report.subcutaneousFatRating
                                        ),
                                        DetailRowData(
                                            label = "Deep core fat",
                                            helper = "≤ 9",
                                            value = fmt(report.visceralFat, 1),
                                            rating = report.visceralFatRating,
                                            gauge = RangeGaugeSpec(report.visceralFat, 1.0, 20.0, 1.0, 9.0)
                                        ),
                                        DetailRowData(
                                            label = "BMI",
                                            helper = "18.5–24.9",
                                            value = fmt(report.bmi, 1),
                                            rating = null,
                                            gauge = RangeGaugeSpec(report.bmi, 15.0, 35.0, 18.5, 24.9)
                                        )
                                    )
                                )
                            }
                            BodyTab.MUSCLE -> {
                                val mLow = if (report.isMale) 58.0 else 50.0
                                val mHigh = if (report.isMale) 88.0 else 80.0
                                val mHealthy = if (report.isMale) 72.0 to 82.0 else 64.0 to 74.0
                                DetailListCard(
                                    title = "Muscle & bone",
                                    rows = listOf(
                                        DetailRowData(
                                            label = "Muscle mass",
                                            value = "${fmt(report.muscleMassKg, 1)} kg",
                                            rating = report.muscleMassRating
                                        ),
                                        DetailRowData(
                                            label = "Muscle share",
                                            helper = "${mHealthy.first.toInt()}–${mHealthy.second.toInt()}%",
                                            value = "${fmt(report.muscleRatePercent, 1)}%",
                                            rating = null,
                                            gauge = RangeGaugeSpec(report.muscleRatePercent, mLow, mHigh, mHealthy.first, mHealthy.second)
                                        ),
                                        DetailRowData(
                                            label = "Active muscle",
                                            value = "${fmt(report.skeletalMusclePercent, 1)}%",
                                            rating = report.skeletalMuscleRating
                                        ),
                                        DetailRowData(
                                            label = "Active weight",
                                            value = "${fmt(report.skeletalMuscleMassKg, 1)} kg",
                                            rating = null
                                        ),
                                        DetailRowData(
                                            label = "Bone mass",
                                            value = "${fmt(report.boneMassKg, 1)} kg",
                                            rating = report.boneMassRating
                                        ),
                                        DetailRowData(
                                            label = "Lean weight",
                                            value = "${fmt(report.leanBodyMassKg, 1)} kg",
                                            rating = null
                                        )
                                    )
                                )
                            }
                            BodyTab.HYDRATION -> {
                                val wHealthy = if (report.isMale) 55.0 to 65.0 else 48.0 to 58.0
                                DetailListCard(
                                    title = "Water & fuel",
                                    rows = listOf(
                                        DetailRowData(
                                            label = "Body water",
                                            helper = "${wHealthy.first.toInt()}–${wHealthy.second.toInt()}%",
                                            value = "${fmt(report.bodyWaterPercent, 1)}%",
                                            rating = report.bodyWaterRating,
                                            gauge = RangeGaugeSpec(report.bodyWaterPercent, 38.0, 72.0, wHealthy.first, wHealthy.second)
                                        ),
                                        DetailRowData(
                                            label = "Water weight",
                                            value = "${fmt(report.waterWeightKg, 1)} kg",
                                            rating = null
                                        ),
                                        DetailRowData(
                                            label = "Protein share",
                                            helper = "≥ 16%",
                                            value = "${fmt(report.proteinPercent, 1)}%",
                                            rating = report.proteinRating,
                                            gauge = RangeGaugeSpec(report.proteinPercent, 10.0, 24.0, 16.0, 22.0)
                                        ),
                                        DetailRowData(
                                            label = "Protein mass",
                                            value = "${fmt(report.proteinMassKg, 1)} kg",
                                            rating = null
                                        ),
                                        DetailRowData(
                                            label = "Resting burn",
                                            value = "${report.bmrKcal} kcal",
                                            rating = report.bmrRating
                                        ),
                                        DetailRowData(
                                            label = "Healthy midpoint",
                                            value = "${fmt(report.idealBodyWeightKg, 1)} kg",
                                            rating = null
                                        )
                                    )
                                )
                            }
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (isLandscape) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(0.95f),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                heroBlock()
                                makeupBlock()
                            }
                            Column(modifier = Modifier.weight(1.05f)) {
                                detailBlock()
                            }
                        }
                    }
                } else {
                    item { heroBlock() }
                    item { makeupBlock() }
                    item { detailBlock() }
                }
            }
        }
    }

    if (showLogDialog) {
        var weightText by remember { mutableStateOf(activeWeightKg?.let { fmt(it, 2) } ?: "") }
        var bfText by remember { mutableStateOf(latestBfEntry?.value?.let { fmt(it, 2) } ?: "") }
        AlertDialog(
            onDismissRequest = { showLogDialog = false },
            containerColor = colors.surfaceLow,
            title = { Text("Log weigh-in", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Weight (kg)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bfText,
                        onValueChange = { bfText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Body fat % (optional)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val w = weightText.toDoubleOrNull()
                        if (w != null && w in 20.0..300.0) {
                            onSaveWeighIn(w, bfText.toDoubleOrNull()?.takeIf { it in 3.0..65.0 })
                            showLogDialog = false
                        }
                    }
                ) { Text("Save", color = colors.accentPrimary) }
            },
            dismissButton = {
                TextButton(onClick = { showLogDialog = false }) { Text("Cancel", color = colors.textPrimary) }
            }
        )
    }

    if (showProfileDialog) {
        var hText by remember { mutableStateOf(heightCm.toString()) }
        var aText by remember { mutableStateOf(ageYears.toString()) }
        var male by remember { mutableStateOf(isMale) }
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            containerColor = colors.surfaceLow,
            title = { Text("Body profile", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = aText,
                        onValueChange = { aText = it.filter(Char::isDigit) },
                        label = { Text("Age (years)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = hText,
                        onValueChange = { hText = it.filter(Char::isDigit) },
                        label = { Text("Height (cm)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = { male = true },
                            shape = ExpressiveShapes.Pill,
                            color = if (male) colors.accentPrimary else colors.surfaceContainer,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                Text("Male", color = if (male) colors.onAccentPrimary else colors.textPrimary)
                            }
                        }
                        Surface(
                            onClick = { male = false },
                            shape = ExpressiveShapes.Pill,
                            color = if (!male) colors.accentPrimary else colors.surfaceContainer,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                Text("Female", color = if (!male) colors.onAccentPrimary else colors.textPrimary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val h = (hText.toIntOrNull() ?: heightCm).coerceIn(100, 240)
                        val a = (aText.toIntOrNull() ?: ageYears).coerceIn(10, 100)
                        onUpdateProfile(h, a, male)
                        showProfileDialog = false
                    }
                ) { Text("Save", color = colors.accentPrimary) }
            },
            dismissButton = {
                TextButton(onClick = { showProfileDialog = false }) { Text("Cancel", color = colors.textPrimary) }
            }
        )
    }

    if (showTargetDialog) {
        TargetWeightDialog(
            currentWeightKg = activeWeightKg,
            savedTargetWeightKg = targetWeightKg,
            suggestedTargetWeightKg = report?.recommendedTargetWeightKg ?: ((22.0 * (heightCm / 100.0) * (heightCm / 100.0))),
            onDismiss = { showTargetDialog = false },
            onSave = { kg ->
                onSetTargetWeight(kg)
                showTargetDialog = false
            }
        )
    }

    if (showExplainSheet) {
        QoreModalBottomSheet(onDismissRequest = { showExplainSheet = false }, containerColor = colors.surfaceLow) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("How it works", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                Text(
                    "Everything stays private on your phone. Step onto your scale barefoot for a full body scan; Qore Health combines your weight with your height, age, and gender to estimate fat, muscle, water, and daily energy needs. If you log weight by hand, we build a quick estimate from your profile instead. Numbers can vary slightly from other scale apps, so watch your weekly trend under the same morning routine.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Button(
                    onClick = { showExplainSheet = false },
                    shape = ExpressiveShapes.Pill,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Got it") }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun BodyHeroSummary(
    report: BodyCompositionReport,
    weightDeltaKg: Double?,
    scaleBusy: Boolean,
    scaleMessage: String?,
    ageYears: Int,
    heightCm: Int,
    isMale: Boolean,
    autoWeighInEnabled: Boolean,
    onToggleAutoWeighIn: (Boolean) -> Unit,
    onEditProfile: () -> Unit,
    onEditTargetWeight: () -> Unit,
    onStartWeighIn: () -> Unit,
    onStopWeighIn: () -> Unit
) {
    val colors = QoreTheme.colors
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = colors.heroCardBg,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onEditProfile,
                    shape = ExpressiveShapes.Pill,
                    color = colors.card.copy(alpha = 0.55f)
                ) {
                    Text(
                        text = "$ageYears y · $heightCm cm · ${if (isMale) "Male" else "Female"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.heroCardText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        onClick = { onToggleAutoWeighIn(!autoWeighInEnabled) },
                        shape = ExpressiveShapes.Pill,
                        color = if (autoWeighInEnabled) colors.positiveGreen.copy(alpha = 0.16f) else colors.card.copy(alpha = 0.55f)
                    ) {
                        Text(
                            text = if (autoWeighInEnabled) "Auto" else "Manual",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (autoWeighInEnabled) colors.positiveGreen else colors.heroCardSubtle,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    if (scaleBusy) {
                        OutlinedButton(onClick = onStopWeighIn, shape = ExpressiveShapes.Pill) {
                            Text("Stop")
                        }
                    } else {
                        Button(onClick = onStartWeighIn, shape = ExpressiveShapes.Pill) {
                            Icon(Icons.Rounded.MonitorWeight, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Weigh in")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = fmt(report.weightKg, 2),
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontSize = 46.sp,
                                lineHeight = 48.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colors.heroCardText
                        )
                        Text(
                            text = "kg",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.heroCardSubtle,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        weightDeltaKg?.let { delta ->
                            val arrow = if (delta > 0) "↑" else "↓"
                            Surface(
                                shape = ExpressiveShapes.Pill,
                                color = colors.card.copy(alpha = 0.65f),
                                modifier = Modifier.padding(bottom = 10.dp)
                            ) {
                                Text(
                                    text = "$arrow ${fmt(abs(delta), 1)}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = colors.heroCardText,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    if (scaleBusy && !scaleMessage.isNullOrBlank()) {
                        Text(
                            text = scaleMessage,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.heroCardText.copy(alpha = 0.85f),
                            maxLines = 1
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onEditTargetWeight,
                            shape = ExpressiveShapes.Pill,
                            color = colors.card.copy(alpha = 0.65f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Goal ${fmt(report.recommendedTargetWeightKg, 1)} kg",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = colors.heroCardText
                                )
                                Icon(
                                    Icons.Rounded.Edit,
                                    contentDescription = "Edit target weight",
                                    tint = colors.heroCardText.copy(alpha = 0.78f),
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        }
                        Surface(
                            shape = ExpressiveShapes.Pill,
                            color = colors.card.copy(alpha = 0.45f)
                        ) {
                            Text(
                                text = "Age ${report.bodyAge}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = colors.heroCardSubtle,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(modifier = Modifier.size(66.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawArc(
                                color = colors.positiveGreen.copy(alpha = 0.22f),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = 6.5.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = colors.positiveGreen,
                                startAngle = -90f,
                                sweepAngle = 360f * (report.bodyScore / 100f),
                                useCenter = false,
                                style = Stroke(width = 6.5.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        Text(
                            text = "${report.bodyScore}",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colors.positiveGreen
                        )
                    }
                    Text(
                        text = report.bodyScoreLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.heroCardSubtle
                    )
                }
            }
        }
    }
}

/**
 * Single visual answer to "what is my weight made of?": stacked capsule split
 * showing muscle, bone, and body fat proportions side-by-side at a glance.
 */
@Composable
private fun BodyMakeupBarCard(
    report: BodyCompositionReport,
    onSelectTab: (BodyTab) -> Unit
) {
    val colors = QoreTheme.colors
    val total = report.weightKg.coerceAtLeast(1.0)
    val muscleFrac = (report.muscleMassKg / total).toFloat().coerceAtLeast(0.05f)
    val boneFrac = (report.boneMassKg / total).toFloat().coerceAtLeast(0.03f)
    val fatFrac = (report.fatMassKg / total).toFloat().coerceAtLeast(0.05f)

    QoreCard(containerColor = colors.card, shape = RoundedCornerShape(28.dp), contentPadding = 18.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "What your weight is made of",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                Text(
                    text = "BMI ${fmt(report.bmi, 1)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = colors.textSecondary
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp)
                    .clip(ExpressiveShapes.Pill),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Box(
                    Modifier
                        .weight(muscleFrac)
                        .fillMaxHeight()
                        .background(colors.positiveGreen)
                        .clickable { onSelectTab(BodyTab.MUSCLE) }
                )
                Box(
                    Modifier
                        .weight(boneFrac)
                        .fillMaxHeight()
                        .background(colors.accentPrimary)
                        .clickable { onSelectTab(BodyTab.MUSCLE) }
                )
                Box(
                    Modifier
                        .weight(fatFrac)
                        .fillMaxHeight()
                        .background(colors.heartAccent)
                        .clickable { onSelectTab(BodyTab.FAT) }
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MakeupLegendItem(
                    label = "Muscle",
                    value = "${fmt(report.muscleMassKg, 1)} kg",
                    sub = "${fmt(report.muscleRatePercent, 0)}%",
                    dotColor = colors.positiveGreen,
                    onClick = { onSelectTab(BodyTab.MUSCLE) }
                )
                MakeupLegendItem(
                    label = "Bone",
                    value = "${fmt(report.boneMassKg, 1)} kg",
                    sub = "${fmt(report.boneMassKg / total * 100.0, 0)}%",
                    dotColor = colors.accentPrimary,
                    onClick = { onSelectTab(BodyTab.MUSCLE) }
                )
                MakeupLegendItem(
                    label = "Fat",
                    value = "${fmt(report.fatMassKg, 1)} kg",
                    sub = "${fmt(report.bodyFatPercent, 0)}%",
                    dotColor = colors.heartAccent,
                    onClick = { onSelectTab(BodyTab.FAT) }
                )
            }
        }
    }
}

@Composable
private fun MakeupLegendItem(
    label: String,
    value: String,
    sub: String,
    dotColor: Color,
    onClick: () -> Unit
) {
    val colors = QoreTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(dotColor))
        Column {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                color = colors.textPrimary
            )
            Text(
                text = "$label · $sub",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
private fun OverviewTabContent(
    report: BodyCompositionReport,
    tips: List<com.qorehealth.core.domain.usecase.BodyImprovementTip>,
    workoutRec: BodyWorkoutRecommendation,
    onEditTargetWeight: () -> Unit,
    onOpenWorkouts: () -> Unit
) {
    val colors = QoreTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Visual 2-tile snapshot: Body fat + Body water (zero prose)
        val bfHealthy = if (report.isMale) 10.0 to 18.0 else 18.0 to 25.0
        val wHealthy = if (report.isMale) 55.0 to 65.0 else 48.0 to 58.0
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            VisualMetricTile(
                modifier = Modifier.weight(1f),
                label = "Body fat",
                value = "${fmt(report.bodyFatPercent, 1)}%",
                rangeLabel = "${bfHealthy.first.toInt()}–${bfHealthy.second.toInt()}%",
                rating = report.bodyFatRating,
                gauge = RangeGaugeSpec(
                    value = report.bodyFatPercent,
                    min = if (report.isMale) 6.0 else 14.0,
                    max = if (report.isMale) 32.0 else 40.0,
                    healthyStart = bfHealthy.first,
                    healthyEnd = bfHealthy.second
                )
            )
            VisualMetricTile(
                modifier = Modifier.weight(1f),
                label = "Body water",
                value = "${fmt(report.bodyWaterPercent, 1)}%",
                rangeLabel = "${wHealthy.first.toInt()}–${wHealthy.second.toInt()}%",
                rating = report.bodyWaterRating,
                gauge = RangeGaugeSpec(
                    value = report.bodyWaterPercent,
                    min = 38.0,
                    max = 72.0,
                    healthyStart = wHealthy.first,
                    healthyEnd = wHealthy.second
                )
            )
        }

        // 2. Scannable focus chips (compact pills instead of paragraphs)
        if (tips.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tips) { tip ->
                    val (icon, tint, bg) = when (tip.tone) {
                        BodyTipTone.FOCUS -> Triple(Icons.AutoMirrored.Rounded.TrendingUp, colors.heartAccent, colors.cardTintedRose)
                        BodyTipTone.BOOST -> Triple(Icons.Rounded.AutoAwesome, colors.accentPrimary, colors.cardTintedLavender)
                        BodyTipTone.GOOD -> Triple(Icons.Rounded.CheckCircle, colors.positiveGreen, colors.cardTintedMint)
                    }
                    Surface(shape = RoundedCornerShape(18.dp), color = bg) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                            Text(
                                text = tip.title,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // 3. Target weight + Workout link in one crisp visual card
        BodyTrainingLinkCard(
            report = report,
            recommendation = workoutRec,
            onEditTargetWeight = onEditTargetWeight,
            onOpenWorkouts = onOpenWorkouts
        )

        // 4. Daily fuel visual bar
        QoreCard(containerColor = colors.card, shape = RoundedCornerShape(24.dp), contentPadding = 16.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Daily fuel", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary)
                    Text("${report.bmrKcal} kcal", style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.SemiBold), color = colors.textSecondary)
                }
                val totalG = (report.dailyProteinGrams + report.dailyCarbsGrams + report.dailyFatsGrams).coerceAtLeast(1)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(ExpressiveShapes.Pill),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Box(Modifier.weight(report.dailyProteinGrams.toFloat() / totalG).fillMaxSize().background(colors.accentPrimary))
                    Box(Modifier.weight(report.dailyCarbsGrams.toFloat() / totalG).fillMaxSize().background(colors.cautionAmber))
                    Box(Modifier.weight(report.dailyFatsGrams.toFloat() / totalG).fillMaxSize().background(colors.heartAccent))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MacroItem("Protein", "${report.dailyProteinGrams} g", colors.accentPrimary)
                    MacroItem("Carbs", "${report.dailyCarbsGrams} g", colors.cautionAmber)
                    MacroItem("Fats", "${report.dailyFatsGrams} g", colors.heartAccent)
                }
            }
        }
    }
}

@Composable
private fun VisualMetricTile(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    rangeLabel: String,
    rating: CompositionRating,
    gauge: RangeGaugeSpec
) {
    val colors = QoreTheme.colors
    val badgeColor = when (rating) {
        CompositionRating.EXCELLENT, CompositionRating.OPTIMAL -> colors.positiveGreen
        CompositionRating.STANDARD -> colors.accentPrimary
        CompositionRating.LOW -> colors.cautionAmber
        CompositionRating.HIGH -> colors.heartAccent
    }
    QoreCard(modifier = modifier, containerColor = colors.card, shape = RoundedCornerShape(24.dp), contentPadding = 14.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary, maxLines = 1)
                Surface(shape = ExpressiveShapes.Pill, color = badgeColor.copy(alpha = 0.14f)) {
                    Text(
                        text = rating.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum"),
                color = colors.textPrimary
            )
            RangeGaugeBar(spec = gauge, markerColor = badgeColor)
            Text(
                text = "Ideal $rangeLabel",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = colors.textSecondary
            )
        }
    }
}

@Composable
private fun MacroItem(label: String, value: String, dotColor: Color) {
    val colors = QoreTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor))
        Column {
            Text(value, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), color = colors.textPrimary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
        }
    }
}

private data class RangeGaugeSpec(
    val value: Double,
    val min: Double,
    val max: Double,
    val healthyStart: Double,
    val healthyEnd: Double
)

private data class DetailRowData(
    val label: String,
    val helper: String? = null,
    val value: String,
    val rating: CompositionRating?,
    val note: String? = null,
    val gauge: RangeGaugeSpec? = null,
    val actionLabel: String? = null,
    val onClick: (() -> Unit)? = null
)

@Composable
private fun DetailListCard(
    title: String,
    rows: List<DetailRowData>
) {
    val colors = QoreTheme.colors
    QoreCard(containerColor = colors.card, shape = RoundedCornerShape(26.dp), contentPadding = 18.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            rows.forEachIndexed { idx, row ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .then(if (row.onClick != null) Modifier.clickable(onClick = row.onClick) else Modifier)
                        .padding(vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(row.label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = colors.textPrimary)
                            row.helper?.let {
                                Text(it, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            when {
                                row.rating != null -> {
                                    val badgeColor = when (row.rating) {
                                        CompositionRating.EXCELLENT, CompositionRating.OPTIMAL -> colors.positiveGreen
                                        CompositionRating.STANDARD -> colors.accentPrimary
                                        CompositionRating.LOW -> colors.cautionAmber
                                        CompositionRating.HIGH -> colors.heartAccent
                                    }
                                    Surface(shape = ExpressiveShapes.Pill, color = badgeColor.copy(alpha = 0.14f)) {
                                        Text(
                                            text = row.rating.label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = badgeColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                !row.note.isNullOrBlank() -> {
                                    Text(row.note, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                }
                                !row.actionLabel.isNullOrBlank() -> {
                                    Surface(shape = ExpressiveShapes.Pill, color = colors.cardTintedLavender) {
                                        Text(
                                            text = row.actionLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = colors.accentPrimary,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = row.value,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = colors.textPrimary
                            )
                        }
                    }
                    row.gauge?.let { spec ->
                        RangeGaugeBar(spec = spec, markerColor = when (row.rating) {
                            CompositionRating.EXCELLENT, CompositionRating.OPTIMAL -> colors.positiveGreen
                            CompositionRating.HIGH -> colors.heartAccent
                            CompositionRating.LOW -> colors.cautionAmber
                            else -> colors.accentPrimary
                        })
                    }
                }
                if (idx < rows.lastIndex) {
                    HorizontalDivider(color = colors.surfaceHigh.copy(alpha = 0.55f), thickness = 0.75.dp)
                }
            }
        }
    }
}

/**
 * Clean 3-zone horizontal gauge showing low, healthy, and high ranges with a crisp
 * marker dot indicating exactly where the user currently sits.
 */
@Composable
private fun RangeGaugeBar(
    spec: RangeGaugeSpec,
    markerColor: Color
) {
    val colors = QoreTheme.colors
    val span = (spec.max - spec.min).coerceAtLeast(1.0)
    val startFrac = ((spec.healthyStart - spec.min) / span).toFloat().coerceIn(0f, 1f)
    val endFrac = ((spec.healthyEnd - spec.min) / span).toFloat().coerceIn(startFrac, 1f)
    val valueFrac = ((spec.value - spec.min) / span).toFloat().coerceIn(0.02f, 0.98f)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(14.dp)
    ) {
        val barH = 6.dp.toPx()
        val cy = size.height / 2f
        val trackColor = colors.surfaceHigh
        drawLine(
            color = trackColor,
            start = Offset(0f, cy),
            end = Offset(size.width, cy),
            strokeWidth = barH,
            cap = StrokeCap.Round
        )
        drawLine(
            color = colors.positiveGreen.copy(alpha = 0.5f),
            start = Offset(size.width * startFrac, cy),
            end = Offset(size.width * endFrac, cy),
            strokeWidth = barH,
            cap = StrokeCap.Round
        )
        val mx = size.width * valueFrac
        drawCircle(color = colors.card, radius = 7.dp.toPx(), center = Offset(mx, cy))
        drawCircle(color = markerColor, radius = 5.dp.toPx(), center = Offset(mx, cy))
    }
}

private fun fmt(v: Double, decimals: Int): String = "%.${decimals}f".format(Locale.US, v)

@Composable
private fun BodyTrainingLinkCard(
    report: BodyCompositionReport,
    recommendation: BodyWorkoutRecommendation,
    onEditTargetWeight: () -> Unit,
    onOpenWorkouts: () -> Unit
) {
    val colors = QoreTheme.colors
    val (badgeBg, badgeFg) = when (recommendation.goal) {
        BodyTrainingGoal.FAT_LOSS -> colors.cardTintedRose to colors.heartAccent
        BodyTrainingGoal.MUSCLE_GAIN -> colors.cardTintedLavender to colors.accentPrimary
        BodyTrainingGoal.RECOMP -> colors.cardTintedSky to colors.distanceAccent
        BodyTrainingGoal.MAINTAIN -> colors.cardTintedMint to colors.positiveGreen
    }
    QoreCard(containerColor = colors.card, shape = RoundedCornerShape(24.dp), contentPadding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(shape = ExpressiveShapes.Pill, color = badgeBg) {
                        Text(
                            text = recommendation.goal.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = if (abs(report.weightControlKg) < 0.1) "On target" else "${signed(report.weightControlKg)} kg",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                        color = colors.textPrimary
                    )
                }
                Surface(
                    onClick = onEditTargetWeight,
                    shape = ExpressiveShapes.Pill,
                    color = colors.surfaceContainer
                ) {
                    Text(
                        text = "Edit goal",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = colors.accentPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${fmt(report.weightKg, 1)}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                    color = colors.textPrimary
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .clip(ExpressiveShapes.Pill)
                        .background(colors.surfaceHigh)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (abs(report.weightControlKg) < 0.1) 1f else 0.35f)
                            .fillMaxHeight()
                            .clip(ExpressiveShapes.Pill)
                            .background(badgeFg)
                    )
                }
                Text(
                    text = "${fmt(report.recommendedTargetWeightKg, 1)} kg",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                    color = badgeFg
                )
            }

            Button(
                onClick = onOpenWorkouts,
                shape = ExpressiveShapes.Pill,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.FitnessCenter, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = recommendation.recommendedRoutineName ?: "${recommendation.recommendedCardioMinutes}m ${recommendation.recommendedCardioCategory.displayName}",
                    maxLines = 1
                )
                Spacer(Modifier.width(2.dp))
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun TargetWeightDialog(
    currentWeightKg: Double?,
    savedTargetWeightKg: Double?,
    suggestedTargetWeightKg: Double,
    onDismiss: () -> Unit,
    onSave: (Double?) -> Unit
) {
    val colors = QoreTheme.colors
    var text by remember {
        mutableStateOf(fmt(savedTargetWeightKg ?: suggestedTargetWeightKg, 1))
    }
    val parsed = text.toDoubleOrNull()?.takeIf { it.isFinite() && it in 25.0..250.0 }
    val previewDelta = if (parsed != null && currentWeightKg != null) parsed - currentWeightKg else null

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceLow,
        title = { Text("Target weight", color = colors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Your workout picks in the Workouts tab adjust automatically to match this goal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { raw ->
                        text = raw.filter { it.isDigit() || it == '.' }
                    },
                    label = { Text("Goal weight (kg)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (currentWeightKg != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(-5.0 to "-5 kg", -2.0 to "-2 kg", 3.0 to "+3 kg").forEach { (delta, label) ->
                            val preset = (currentWeightKg + delta).coerceIn(25.0, 250.0)
                            Surface(
                                onClick = { text = fmt(preset, 1) },
                                shape = ExpressiveShapes.Pill,
                                color = colors.surfaceContainer
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
                previewDelta?.let { d ->
                    Text(
                        text = when {
                            abs(d) < 0.1 -> "Matches your current weight (${fmt(currentWeightKg!!, 1)} kg)."
                            d < 0 -> "${fmt(abs(d), 1)} kg to lose from ${fmt(currentWeightKg!!, 1)} kg."
                            else -> "${fmt(d, 1)} kg to gain from ${fmt(currentWeightKg!!, 1)} kg."
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accentPrimary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val v = parsed ?: return@TextButton
                    onSave(v)
                },
                enabled = parsed != null
            ) { Text("Save", color = if (parsed != null) colors.accentPrimary else colors.textSecondary) }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (savedTargetWeightKg != null) {
                    TextButton(onClick = { onSave(null) }) {
                        Text("Suggested", color = colors.textSecondary)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = colors.textPrimary)
                }
            }
        }
    )
}
private fun signed(v: Double): String = when {
    abs(v) < 0.05 -> "0.0"
    v > 0 -> "+${fmt(v, 1)}"
    else -> fmt(v, 1)
}
private fun controlNote(v: Double): String = when {
    v < -0.05 -> "to lose"
    v > 0.05 -> "to gain"
    else -> "on track"
}
