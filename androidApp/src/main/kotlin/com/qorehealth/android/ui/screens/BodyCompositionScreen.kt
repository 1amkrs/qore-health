package com.qorehealth.android.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qorehealth.android.ui.components.QoreCard
import com.qorehealth.android.ui.components.QoreModalBottomSheet
import com.qorehealth.android.ui.components.ScallopCookieShape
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
import com.qorehealth.core.domain.usecase.BodyTrainingGoal
import com.qorehealth.core.domain.usecase.BodyWorkoutRecommendation
import com.qorehealth.core.domain.usecase.CompositionRating
import com.qorehealth.core.protocol.ScaleStatus
import com.qorehealth.core.protocol.SmartScaleState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private enum class BodyDetailSheet {
    FAT, MUSCLE, WATER, FUEL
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
    var activeDetailSheet by remember { mutableStateOf<BodyDetailSheet?>(null) }

    val sortedWeights = remember(measures) {
        measures.filter { it.key == BodyMeasureKey.WEIGHT }.sortedBy { it.dateEpochMs }
    }
    val latestWeightEntry = sortedWeights.lastOrNull()
    val previousWeightKg = if (sortedWeights.size >= 2) sortedWeights[sortedWeights.lastIndex - 1].value else null
    val latestBfEntry = remember(measures) {
        measures
            .filter { it.key == BodyMeasureKey.BODY_FAT && !BodyCompositionMath.isDerivedBodyFatNote(it.note) }
            .maxByOrNull { it.dateEpochMs }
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

    val lastDateLabel = remember(latestWeightEntry?.dateEpochMs, report?.isImpedanceDerived) {
        val dateText = latestWeightEntry?.dateEpochMs?.let {
            SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(it))
        }
        val modeText = when {
            report?.isImpedanceDerived == true -> "Barefoot scan"
            report?.isDirectBodyFatInput == true -> "Saved body fat"
            report != null -> "Estimate"
            else -> null
        }
        listOfNotNull(dateText, modeText).joinToString(" · ")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .navigationBarsPadding()
    ) {
        // Clean expressive top bar matching Home tone
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 10.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                }
                Column {
                    Text(
                        text = "Body",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                    if (lastDateLabel.isNotEmpty()) {
                        Text(
                            text = lastDateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(onClick = { showLogDialog = true }) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Log weight", tint = colors.textPrimary)
                }
                IconButton(onClick = { showExplainSheet = true }) {
                    Icon(Icons.Rounded.Info, contentDescription = "How it works", tint = colors.textSecondary)
                }
            }
        }

        if (report == null) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(32.dp),
                        color = colors.heroCardBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(ScallopCookieShape(lobes = 9, depthFraction = 0.09f))
                                    .background(colors.heroCardText.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.MonitorWeight, contentDescription = null, tint = colors.heroCardText, modifier = Modifier.size(32.dp))
                            }
                            Text("Ready when you are", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = colors.heroCardText)
                            Text(
                                text = smartScaleState.statusMessage?.takeIf { scaleBusy }
                                    ?: "Step on your scale barefoot or log by hand.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.heroCardSubtle
                            )
                            Text(
                                text = "$ageYears y · $heightCm cm · ${if (isMale) "M" else "F"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.heroCardSubtle,
                                modifier = Modifier
                                    .clip(ExpressiveShapes.Pill)
                                    .clickable { showProfileDialog = true }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                            Spacer(Modifier.height(2.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (scaleBusy) {
                                    OutlinedButton(onClick = onStopWeighIn, shape = ExpressiveShapes.Pill) {
                                        Text("Stop")
                                    }
                                } else {
                                    Button(
                                        onClick = onStartWeighIn,
                                        shape = ExpressiveShapes.Pill,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.heroCardText,
                                            contentColor = colors.heroCardBg
                                        )
                                    ) {
                                        Text("Weigh in")
                                    }
                                }
                                OutlinedButton(onClick = { showLogDialog = true }, shape = ExpressiveShapes.Pill) {
                                    Text("Log", color = colors.heroCardText)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val workoutRec = remember(report, routines, exercises, equipmentPlace, trainingGoalOverride) {
                BodyCompositionMath.recommendWorkout(
                    report = report,
                    routines = routines,
                    exercises = exercises,
                    equipmentPlace = equipmentPlace,
                    goalOverride = trainingGoalOverride
                )
            }

            val heroCard: @Composable () -> Unit = {
                BodyHeroCard(
                    report = report,
                    weightDeltaKg = weightDeltaKg,
                    scaleBusy = scaleBusy,
                    scaleMessage = smartScaleState.statusMessage,
                    ageYears = ageYears,
                    heightCm = heightCm,
                    isMale = isMale,
                    onEditProfile = { showProfileDialog = true },
                    onStartWeighIn = onStartWeighIn,
                    onStopWeighIn = onStopWeighIn
                )
            }
            val bentoGrid: @Composable () -> Unit = {
                BodyBentoGrid(
                    report = report,
                    onOpenFat = { activeDetailSheet = BodyDetailSheet.FAT },
                    onOpenMuscle = { activeDetailSheet = BodyDetailSheet.MUSCLE },
                    onOpenWater = { activeDetailSheet = BodyDetailSheet.WATER }
                )
            }
            val trendCard: @Composable () -> Unit = {
                WeightTrendCard(
                    weights = sortedWeights,
                    currentWeightKg = report.weightKg,
                    targetWeightKg = report.recommendedTargetWeightKg,
                    weightControlKg = report.weightControlKg,
                    onEditGoal = { showTargetDialog = true }
                )
            }
            val splitStrip: @Composable () -> Unit = {
                BodySplitCard(report = report)
            }
            val actionCards: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GoalWorkoutCard(
                        report = report,
                        rec = workoutRec,
                        onOpenWorkouts = onOpenWorkouts
                    )
                    DailyFuelStrip(
                        report = report,
                        onClick = { activeDetailSheet = BodyDetailSheet.FUEL }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isLandscape) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(0.95f),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                heroCard()
                                trendCard()
                            }
                            Column(
                                modifier = Modifier.weight(1.05f),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                bentoGrid()
                                splitStrip()
                                actionCards()
                            }
                        }
                    }
                } else {
                    item { heroCard() }
                    item { bentoGrid() }
                    item { trendCard() }
                    item { splitStrip() }
                    item { actionCards() }
                }
            }
        }
    }

    // Drill-down detail sheets (keeps main page calm while preserving every metric!)
    if (report != null && activeDetailSheet != null) {
        QoreModalBottomSheet(
            onDismissRequest = { activeDetailSheet = null },
            containerColor = colors.surfaceLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                when (activeDetailSheet) {
                    BodyDetailSheet.FAT -> {
                        val bfHealthy = if (report.isMale) 10.0 to 18.0 else 18.0 to 25.0
                        val bfLow = if (report.isMale) 6.0 else 14.0
                        val bfHigh = if (report.isMale) 32.0 else 40.0
                        SheetHeader("Body fat", "${fmt(report.bodyFatPercent, 1)}%")
                        SheetMetricRow("Body fat", "${bfHealthy.first.toInt()}–${bfHealthy.second.toInt()}%", "${fmt(report.bodyFatPercent, 1)}%", report.bodyFatRating, RangeGaugeSpec(report.bodyFatPercent, bfLow, bfHigh, bfHealthy.first, bfHealthy.second))
                        SheetDivider()
                        SheetMetricRow("Fat mass", null, "${fmt(report.fatMassKg, 1)} kg", null)
                        SheetDivider()
                        SheetMetricRow("Under-skin fat", null, "${fmt(report.subcutaneousFatPercent, 1)}%", report.subcutaneousFatRating)
                        SheetDivider()
                        SheetMetricRow("Deep core fat", "≤ 9", fmt(report.visceralFat, 1), report.visceralFatRating, RangeGaugeSpec(report.visceralFat, 1.0, 20.0, 1.0, 9.0))
                        SheetDivider()
                        SheetMetricRow("BMI", "18.5–24.9", fmt(report.bmi, 1), null, RangeGaugeSpec(report.bmi, 15.0, 35.0, 18.5, 24.9))
                    }
                    BodyDetailSheet.MUSCLE -> {
                        val mHealthy = if (report.isMale) 72.0 to 82.0 else 64.0 to 74.0
                        val mLow = if (report.isMale) 58.0 else 50.0
                        val mHigh = if (report.isMale) 88.0 else 80.0
                        SheetHeader("Muscle & bone", "${fmt(report.muscleMassKg, 1)} kg")
                        SheetMetricRow("Muscle mass", null, "${fmt(report.muscleMassKg, 1)} kg", report.muscleMassRating)
                        SheetDivider()
                        SheetMetricRow("Muscle share", "${mHealthy.first.toInt()}–${mHealthy.second.toInt()}%", "${fmt(report.muscleRatePercent, 1)}%", null, RangeGaugeSpec(report.muscleRatePercent, mLow, mHigh, mHealthy.first, mHealthy.second))
                        SheetDivider()
                        SheetMetricRow("Active muscle", null, "${fmt(report.skeletalMusclePercent, 1)}%", report.skeletalMuscleRating)
                        SheetDivider()
                        SheetMetricRow("Active weight", null, "${fmt(report.skeletalMuscleMassKg, 1)} kg", null)
                        SheetDivider()
                        SheetMetricRow("Bone mass", null, "${fmt(report.boneMassKg, 1)} kg", report.boneMassRating)
                        SheetDivider()
                        SheetMetricRow("Lean weight", null, "${fmt(report.leanBodyMassKg, 1)} kg", null)
                    }
                    BodyDetailSheet.WATER -> {
                        val wHealthy = if (report.isMale) 55.0 to 65.0 else 48.0 to 58.0
                        SheetHeader("Water & protein", "${fmt(report.bodyWaterPercent, 1)}%")
                        SheetMetricRow("Body water", "${wHealthy.first.toInt()}–${wHealthy.second.toInt()}%", "${fmt(report.bodyWaterPercent, 1)}%", report.bodyWaterRating, RangeGaugeSpec(report.bodyWaterPercent, 38.0, 72.0, wHealthy.first, wHealthy.second))
                        SheetDivider()
                        SheetMetricRow("Water weight", null, "${fmt(report.waterWeightKg, 1)} kg", null)
                        SheetDivider()
                        SheetMetricRow("Protein share", "≥ 16%", "${fmt(report.proteinPercent, 1)}%", report.proteinRating, RangeGaugeSpec(report.proteinPercent, 10.0, 24.0, 16.0, 22.0))
                        SheetDivider()
                        SheetMetricRow("Protein mass", null, "${fmt(report.proteinMassKg, 1)} kg", null)
                    }
                    BodyDetailSheet.FUEL -> {
                        SheetHeader("Daily fuel", "${report.bmrKcal} kcal")
                        SheetMetricRow("Resting burn", "Baseline at rest", "${report.bmrKcal} kcal", report.bmrRating)
                        SheetDivider()
                        SheetMetricRow("Protein", null, "${report.dailyProteinGrams} g", null)
                        SheetDivider()
                        SheetMetricRow("Carbs", null, "${report.dailyCarbsGrams} g", null)
                        SheetDivider()
                        SheetMetricRow("Fats", null, "${report.dailyFatsGrams} g", null)
                        SheetDivider()
                        SheetMetricRow("Body age", "Based on composition", "${report.bodyAge} y", null)
                        SheetDivider()
                        SheetMetricRow("Healthy midpoint", null, "${fmt(report.idealBodyWeightKg, 1)} kg", null)
                    }
                    null -> Unit
                }
                Spacer(Modifier.height(16.dp))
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
                    "Everything stays private on your phone. Step onto your scale barefoot and Qore Health records automatically, combining your weight with your height, age, and gender to estimate fat, muscle, water, and daily fuel. Watch your weekly trend under the same morning routine.",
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

/**
 * Harmonious hero card mirroring Home's Steps hero: soft tonal surface, single
 * clean ring matching hero text tone (zero clashing neon), calm spacing.
 */
@Composable
private fun BodyHeroCard(
    report: BodyCompositionReport,
    weightDeltaKg: Double?,
    scaleBusy: Boolean,
    scaleMessage: String?,
    ageYears: Int,
    heightCm: Int,
    isMale: Boolean,
    onEditProfile: () -> Unit,
    onStartWeighIn: () -> Unit,
    onStopWeighIn: () -> Unit
) {
    val colors = QoreTheme.colors
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = colors.heroCardBg,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "$ageYears y · $heightCm cm · ${if (isMale) "M" else "F"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.heroCardSubtle,
                    modifier = Modifier
                        .clip(ExpressiveShapes.Pill)
                        .clickable(onClick = onEditProfile)
                        .padding(vertical = 2.dp)
                )

                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = fmt(report.weightKg, 2),
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontSize = 48.sp,
                            lineHeight = 50.sp,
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
                }

                when {
                    scaleBusy && !scaleMessage.isNullOrBlank() -> Text(
                        text = scaleMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.heroCardText,
                        maxLines = 1
                    )
                    weightDeltaKg != null -> {
                        val arrow = if (weightDeltaKg > 0) "↑" else "↓"
                        Text(
                            text = "$arrow ${fmt(abs(weightDeltaKg), 1)} kg · Body age ${report.bodyAge}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = colors.heroCardSubtle,
                            maxLines = 1
                        )
                    }
                    else -> Text(
                        text = "Body age ${report.bodyAge}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = colors.heroCardSubtle,
                        maxLines = 1
                    )
                }

                Spacer(Modifier.height(2.dp))
                if (scaleBusy) {
                    Surface(
                        onClick = onStopWeighIn,
                        shape = ExpressiveShapes.Pill,
                        color = colors.heroCardText.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = "Stop scan",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.heroCardText,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                } else {
                    Surface(
                        onClick = onStartWeighIn,
                        shape = ExpressiveShapes.Pill,
                        color = colors.heroCardText.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.MonitorWeight, contentDescription = null, tint = colors.heroCardText, modifier = Modifier.size(15.dp))
                            Text(
                                text = "Weigh in",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.heroCardText
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            Box(modifier = Modifier.size(112.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        color = colors.heroCardText.copy(alpha = 0.16f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 9.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = colors.heroCardText,
                        startAngle = -90f,
                        sweepAngle = 360f * (report.bodyScore / 100f),
                        useCenter = false,
                        style = Stroke(width = 9.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(ScallopCookieShape(lobes = 9, depthFraction = 0.08f))
                        .background(colors.heroCardText.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${report.bodyScore}",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum",
                                lineHeight = 24.sp
                            ),
                            color = colors.heroCardText
                        )
                        Text(
                            text = report.bodyScoreLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 11.sp),
                            color = colors.heroCardSubtle
                        )
                    }
                }
            }
        }
    }
}

/**
 * Signature color-blocked 2-column Bento grid echoing Home's berry Heart Rate,
 * cobalt Distance, and mint/amber tiles. Tapping any tile opens full details.
 */
@Composable
private fun BodyBentoGrid(
    report: BodyCompositionReport,
    onOpenFat: () -> Unit,
    onOpenMuscle: () -> Unit,
    onOpenWater: () -> Unit
) {
    val colors = QoreTheme.colors
    val bfHealthy = if (report.isMale) 10.0 to 18.0 else 18.0 to 25.0
    val bfLow = if (report.isMale) 6.0 else 14.0
    val bfHigh = if (report.isMale) 32.0 else 40.0

    Row(
        modifier = Modifier.fillMaxWidth().height(198.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Left tall Berry card: Body Fat
        Surface(
            onClick = onOpenFat,
            shape = RoundedCornerShape(30.dp),
            color = colors.cardTintedRose,
            modifier = Modifier.weight(1f).fillMaxHeight()
        ) {
            Column(
                modifier = Modifier.padding(18.dp).fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Body fat",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = colors.onCardRose.copy(alpha = 0.85f)
                    )
                    Surface(shape = ExpressiveShapes.Pill, color = colors.onCardRose.copy(alpha = 0.14f)) {
                        Text(
                            text = report.bodyFatRating.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.onCardRose,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "${fmt(report.bodyFatPercent, 1)}%",
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 38.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = colors.onCardRose
                    )
                    Text(
                        text = "${fmt(report.fatMassKg, 1)} kg · Core ${fmt(report.visceralFat, 1)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.onCardRose.copy(alpha = 0.72f)
                    )
                }
                TonalRangeBar(
                    value = report.bodyFatPercent,
                    min = bfLow,
                    max = bfHigh,
                    healthyStart = bfHealthy.first,
                    healthyEnd = bfHealthy.second,
                    tint = colors.onCardRose,
                    cardBg = colors.cardTintedRose
                )
            }
        }

        // Right stacked Cobalt + Mint cards: Muscle & Water
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                onClick = onOpenMuscle,
                shape = RoundedCornerShape(26.dp),
                color = colors.cardTintedSky,
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp).fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.onCardSky.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.FitnessCenter, contentDescription = null, tint = colors.onCardSky, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text(
                            text = "${fmt(report.muscleMassKg, 1)} kg",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum"),
                            color = colors.onCardSky
                        )
                        Text(
                            text = "Muscle · ${fmt(report.muscleRatePercent, 0)}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = colors.onCardSky.copy(alpha = 0.78f)
                        )
                    }
                }
            }

            Surface(
                onClick = onOpenWater,
                shape = RoundedCornerShape(26.dp),
                color = colors.cardTintedMint,
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp).fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.onCardMint.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = colors.onCardMint, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text(
                            text = "${fmt(report.bodyWaterPercent, 1)}%",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum"),
                            color = colors.onCardMint
                        )
                        Text(
                            text = "Water · ${report.bodyWaterRating.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onCardMint.copy(alpha = 0.78f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Honest weight history curve (zero fake progress bars!) with dashed target line.
 */
@Composable
private fun WeightTrendCard(
    weights: List<BodyMeasureEntry>,
    currentWeightKg: Double,
    targetWeightKg: Double,
    weightControlKg: Double,
    onEditGoal: () -> Unit
) {
    val colors = QoreTheme.colors
    val points = remember(weights) { weights.takeLast(14).map { it.value } }

    QoreCard(containerColor = colors.card, shape = RoundedCornerShape(28.dp), contentPadding = 18.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Weight & goal", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary)
                    Text(
                        text = if (abs(weightControlKg) < 0.1) "Right on target"
                        else "${fmt(abs(weightControlKg), 1)} kg ${if (weightControlKg < 0) "to lose" else "to gain"}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.textSecondary
                    )
                }
                Surface(
                    onClick = onEditGoal,
                    shape = ExpressiveShapes.Pill,
                    color = colors.surfaceContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Goal ${fmt(targetWeightKg, 1)} kg",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                            color = colors.textPrimary
                        )
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit goal", tint = colors.accentPrimary, modifier = Modifier.size(12.dp))
                    }
                }
            }

            if (points.size >= 2) {
                val dataMin = points.minOrNull() ?: currentWeightKg
                val dataMax = points.maxOrNull() ?: currentWeightKg
                val includeGoalLine = targetWeightKg in (dataMin - 3.0)..(dataMax + 3.0)
                val minVal = (if (includeGoalLine) minOf(dataMin, targetWeightKg) else dataMin) - 0.35
                val maxVal = (if (includeGoalLine) maxOf(dataMax, targetWeightKg) else dataMax) + 0.35
                val span = (maxVal - minVal).coerceAtLeast(0.8)
                val lineColor = colors.accentPrimary
                val targetColor = colors.positiveGreen.copy(alpha = 0.5f)
                val dotBg = colors.card

                Canvas(modifier = Modifier.fillMaxWidth().height(72.dp)) {
                    val padX = 10.dp.toPx()
                    val padY = 8.dp.toPx()
                    val plotW = (size.width - padX * 2).coerceAtLeast(1f)
                    val plotH = (size.height - padY * 2).coerceAtLeast(1f)

                    if (includeGoalLine) {
                        val goalY = padY + (1f - ((targetWeightKg - minVal) / span).toFloat()) * plotH
                        drawLine(
                            color = targetColor,
                            start = Offset(padX, goalY),
                            end = Offset(size.width - padX, goalY),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                        )
                    }

                    val coords = points.mapIndexed { i, v ->
                        val x = padX + (i.toFloat() / (points.size - 1)) * plotW
                        val y = padY + (1f - ((v - minVal) / span).toFloat()) * plotH
                        Offset(x, y)
                    }
                    val path = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        for (i in 0 until coords.lastIndex) {
                            val p0 = coords[i]
                            val p1 = coords[i + 1]
                            val cx = (p0.x + p1.x) / 2f
                            cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                        }
                    }
                    drawPath(path = path, color = lineColor, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                    coords.forEachIndexed { idx, pt ->
                        if (idx == coords.lastIndex) {
                            drawCircle(color = dotBg, radius = 6.5.dp.toPx(), center = pt)
                            drawCircle(color = lineColor, radius = 4.5.dp.toPx(), center = pt)
                        } else {
                            drawCircle(color = lineColor.copy(alpha = 0.55f), radius = 2.8.dp.toPx(), center = pt)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = "${fmt(points.first(), 1)} kg",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.textSecondary
                    )
                    Text(
                        text = "${fmt(points.last(), 1)} kg now",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                }
            }
        }
    }
}

/**
 * Single crisp stacked composition strip reusing the exact bento palette colors.
 */
@Composable
private fun BodySplitCard(report: BodyCompositionReport) {
    val colors = QoreTheme.colors
    val total = report.weightKg.coerceAtLeast(1.0)
    val muscleFrac = (report.muscleMassKg / total).toFloat().coerceAtLeast(0.05f)
    val boneFrac = (report.boneMassKg / total).toFloat().coerceAtLeast(0.03f)
    val fatFrac = (report.fatMassKg / total).toFloat().coerceAtLeast(0.05f)

    QoreCard(containerColor = colors.card, shape = RoundedCornerShape(24.dp), contentPadding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Split", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary)
                Text("BMI ${fmt(report.bmi, 1)}", style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = colors.textSecondary)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(ExpressiveShapes.Pill),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Box(Modifier.weight(muscleFrac).fillMaxHeight().background(colors.distanceAccent))
                Box(Modifier.weight(boneFrac).fillMaxHeight().background(colors.heroCardText.copy(alpha = 0.7f)))
                Box(Modifier.weight(fatFrac).fillMaxHeight().background(colors.heartAccent))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                SplitLegend("Muscle", "${fmt(report.muscleRatePercent, 0)}%", colors.distanceAccent)
                SplitLegend("Bone", "${fmt(report.boneMassKg, 1)} kg", colors.heroCardText.copy(alpha = 0.7f))
                SplitLegend("Fat", "${fmt(report.bodyFatPercent, 0)}%", colors.heartAccent)
            }
        }
    }
}

@Composable
private fun SplitLegend(label: String, value: String, color: Color) {
    val colors = QoreTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(
            text = "$label $value",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.Medium),
            color = colors.textSecondary
        )
    }
}

@Composable
private fun GoalWorkoutCard(
    report: BodyCompositionReport,
    rec: BodyWorkoutRecommendation,
    onOpenWorkouts: () -> Unit
) {
    val colors = QoreTheme.colors
    Surface(
        onClick = onOpenWorkouts,
        shape = RoundedCornerShape(26.dp),
        color = colors.card,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = rec.goal.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.accentPrimary
                )
                Text(
                    text = rec.recommendedRoutineName ?: "${rec.recommendedCardioMinutes}m ${rec.recommendedCardioCategory.displayName}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                Text(
                    text = "${rec.weeklyStrengthSessions} lifts · ${rec.weeklyCardioSessions} cardio / wk · ${report.dailyProteinGrams}g protein",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = colors.textSecondary
                )
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(ScallopCookieShape(lobes = 8, depthFraction = 0.08f))
                    .background(colors.accentPrimary),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = "Open Workouts", tint = colors.onAccentPrimary, modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun DailyFuelStrip(
    report: BodyCompositionReport,
    onClick: () -> Unit
) {
    val colors = QoreTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = colors.cardTintedAmber,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(colors.onCardAmber.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = colors.onCardAmber, modifier = Modifier.size(20.dp))
                }
                Column {
                    Text(
                        text = "${report.bmrKcal} kcal",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum"),
                        color = colors.onCardAmber
                    )
                    Text(
                        text = "P ${report.dailyProteinGrams}g · C ${report.dailyCarbsGrams}g · F ${report.dailyFatsGrams}g",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.onCardAmber.copy(alpha = 0.78f)
                    )
                }
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = "Details", tint = colors.onCardAmber.copy(alpha = 0.72f))
        }
    }
}

@Composable
private fun TonalRangeBar(
    value: Double,
    min: Double,
    max: Double,
    healthyStart: Double,
    healthyEnd: Double,
    tint: Color,
    cardBg: Color,
    healthyZoneColor: Color = tint
) {
    val span = (max - min).coerceAtLeast(1.0)
    val startFrac = ((healthyStart - min) / span).toFloat().coerceIn(0f, 1f)
    val endFrac = ((healthyEnd - min) / span).toFloat().coerceIn(startFrac, 1f)
    val valueFrac = ((value - min) / span).toFloat().coerceIn(0.03f, 0.97f)
    Canvas(modifier = Modifier.fillMaxWidth().height(12.dp)) {
        val cy = size.height / 2f
        val h = 5.dp.toPx()
        drawLine(color = tint.copy(alpha = 0.18f), start = Offset(0f, cy), end = Offset(size.width, cy), strokeWidth = h, cap = StrokeCap.Round)
        drawLine(color = healthyZoneColor.copy(alpha = 0.52f), start = Offset(size.width * startFrac, cy), end = Offset(size.width * endFrac, cy), strokeWidth = h, cap = StrokeCap.Round)
        val mx = size.width * valueFrac
        drawCircle(color = cardBg, radius = 6.dp.toPx(), center = Offset(mx, cy))
        drawCircle(color = tint, radius = 4.dp.toPx(), center = Offset(mx, cy))
    }
}

private data class RangeGaugeSpec(
    val value: Double,
    val min: Double,
    val max: Double,
    val healthyStart: Double,
    val healthyEnd: Double
)

@Composable
private fun SheetHeader(title: String, value: String) {
    val colors = QoreTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary)
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum"), color = colors.accentPrimary)
    }
}

@Composable
private fun SheetDivider() {
    HorizontalDivider(color = QoreTheme.colors.surfaceHigh.copy(alpha = 0.55f), thickness = 0.75.dp)
}

@Composable
private fun SheetMetricRow(
    label: String,
    rangeHint: String?,
    value: String,
    rating: CompositionRating?,
    gauge: RangeGaugeSpec? = null
) {
    val colors = QoreTheme.colors
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = colors.textPrimary)
                rangeHint?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = colors.textSecondary)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rating?.let { r ->
                    val badgeColor = when (r) {
                        CompositionRating.EXCELLENT, CompositionRating.OPTIMAL -> colors.positiveGreen
                        CompositionRating.STANDARD -> colors.accentPrimary
                        CompositionRating.LOW -> colors.cautionAmber
                        CompositionRating.HIGH -> colors.heartAccent
                    }
                    Surface(shape = ExpressiveShapes.Pill, color = badgeColor.copy(alpha = 0.14f)) {
                        Text(
                            text = r.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), color = colors.textPrimary)
            }
        }
        gauge?.let { spec ->
            val markerColor = when (rating) {
                CompositionRating.EXCELLENT, CompositionRating.OPTIMAL -> colors.positiveGreen
                CompositionRating.HIGH -> colors.heartAccent
                CompositionRating.LOW -> colors.cautionAmber
                else -> colors.accentPrimary
            }
            TonalRangeBar(
                value = spec.value,
                min = spec.min,
                max = spec.max,
                healthyStart = spec.healthyStart,
                healthyEnd = spec.healthyEnd,
                tint = markerColor,
                cardBg = colors.surfaceLow,
                healthyZoneColor = colors.positiveGreen
            )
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
                    text = "Workouts adjusts automatically to match this goal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { raw -> text = raw.filter { it.isDigit() || it == '.' } },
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
                            abs(d) < 0.1 -> "Matches current (${fmt(currentWeightKg!!, 1)} kg)."
                            d < 0 -> "${fmt(abs(d), 1)} kg to lose."
                            else -> "${fmt(d, 1)} kg to gain."
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accentPrimary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { val v = parsed ?: return@TextButton; onSave(v) },
                enabled = parsed != null
            ) { Text("Save", color = if (parsed != null) colors.accentPrimary else colors.textSecondary) }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (savedTargetWeightKg != null) {
                    TextButton(onClick = { onSave(null) }) { Text("Suggested", color = colors.textSecondary) }
                }
                TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textPrimary) }
            }
        }
    )
}

private fun fmt(v: Double, decimals: Int): String = "%.${decimals}f".format(Locale.US, v)
