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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qorehealth.android.ui.components.QoreCard
import com.qorehealth.android.ui.components.QoreModalBottomSheet
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.BodyMeasureEntry
import com.qorehealth.core.domain.model.BodyMeasureKey
import com.qorehealth.core.domain.usecase.BodyCompositionInput
import com.qorehealth.core.domain.usecase.BodyCompositionMath
import com.qorehealth.core.domain.usecase.BodyCompositionReport
import com.qorehealth.core.domain.usecase.CompositionRating
import com.qorehealth.core.protocol.ScaleStatus
import com.qorehealth.core.protocol.SmartScaleState
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BodyCompositionScreen(
    measures: List<BodyMeasureEntry>,
    smartScaleState: SmartScaleState,
    ageYears: Int,
    heightCm: Int,
    isMale: Boolean,
    onBack: () -> Unit,
    onStartWeighIn: () -> Unit,
    onStopWeighIn: () -> Unit,
    onSaveWeighIn: (weightKg: Double, bodyFatPercent: Double?) -> Unit,
    onUpdateProfile: (heightCm: Int, age: Int, isMale: Boolean) -> Unit
) {
    val colors = QoreTheme.colors
    var showLogDialog by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showExplainSheet by remember { mutableStateOf(false) }

    val latestWeightEntry = remember(measures) {
        measures.filter { it.key == BodyMeasureKey.WEIGHT }.maxByOrNull { it.dateEpochMs }
    }
    val latestBfEntry = remember(measures) {
        measures.filter { it.key == BodyMeasureKey.BODY_FAT }.maxByOrNull { it.dateEpochMs }
    }

    val activeWeightKg = smartScaleState.latestReading?.weightKg ?: latestWeightEntry?.value
    val savedImpedanceOhm = remember(latestWeightEntry?.note) {
        latestWeightEntry?.note?.let { Regex("(\\d+)\\s*Ω").find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }
    }
    val activeImpedance = smartScaleState.latestReading?.impedanceOhm ?: savedImpedanceOhm
    val report = remember(activeWeightKg, heightCm, ageYears, isMale, activeImpedance, latestBfEntry?.value) {
        activeWeightKg?.let { w ->
            BodyCompositionMath.calculate(
                BodyCompositionInput(
                    weightKg = w,
                    heightCm = heightCm.toDouble(),
                    ageYears = ageYears,
                    isMale = isMale,
                    impedanceOhm = activeImpedance,
                    knownBodyFatPercent = if (activeImpedance == null) latestBfEntry?.value else null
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
        // Header bar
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
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(onClick = { showLogDialog = true }) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Log weight", tint = colors.accentPrimary)
                }
                IconButton(onClick = { showExplainSheet = true }) {
                    Icon(Icons.Rounded.Info, contentDescription = "How we measure", tint = colors.textSecondary)
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Profile banner + live scale controls
            item {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = colors.heroCardBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .clickable { showProfileDialog = true }
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    "Profile baseline",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.heroCardText
                                )
                                Text(
                                    "Tap to edit height, age, or gender",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.heroCardSubtle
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            ProfileStat("Age", "$ageYears", colors.heroCardText, colors.heroCardSubtle)
                            ProfileStat("Height", "$heightCm cm", colors.heroCardText, colors.heroCardSubtle)
                            ProfileStat("Gender", if (isMale) "Male" else "Female", colors.heroCardText, colors.heroCardSubtle)
                        }
                        if (scaleBusy && !smartScaleState.statusMessage.isNullOrBlank()) {
                            Text(
                                text = smartScaleState.statusMessage!!,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accentPrimary
                            )
                        }
                    }
                }
            }

            if (report == null) {
                item {
                    QoreCard(containerColor = colors.card, shape = RoundedCornerShape(28.dp), contentPadding = 24.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Rounded.MonitorWeight,
                                contentDescription = null,
                                tint = colors.accentPrimary,
                                modifier = Modifier.size(40.dp)
                            )
                            Text("No weigh-in logged yet", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Text(
                                "Step on your smart scale or tap Log weight to calculate all 20+ body composition metrics offline.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = { showLogDialog = true }, shape = ExpressiveShapes.Pill) {
                                    Text("Log weight")
                                }
                                OutlinedButton(onClick = onStartWeighIn, shape = ExpressiveShapes.Pill) {
                                    Text("Step on scale")
                                }
                            }
                        }
                    }
                }
            } else {
                // Hero Weight + Body Score + BMI / Classification / Body Age
                item { BodyHeroCard(report = report) }

                // Body Fat
                item {
                    MetricSection(
                        title = "Body Fat",
                        subtitle = "Where your extra weight sits",
                        accent = colors.heartAccent
                    ) {
                        MetricRow(
                            listOf(
                                MetricCell("Body Fat", fmt(report.bodyFatPercent, 2), "%", report.bodyFatRating),
                                MetricCell("Fat Mass", fmt(report.fatMassKg, 2), "kg", report.bodyFatRating),
                                MetricCell("Subcutaneous", fmt(report.subcutaneousFatPercent, 2), "%", report.subcutaneousFatRating)
                            )
                        )
                        MetricRow(
                            listOf(
                                MetricCell("Visceral Fat", fmt(report.visceralFat, 2), "", report.visceralFatRating),
                                MetricCell("Obesity Level", report.obesityCode, "", null),
                                null
                            )
                        )
                    }
                }

                // Muscle & Bone
                item {
                    MetricSection(
                        title = "Muscle & Bone",
                        subtitle = "Strength and frame",
                        accent = colors.positiveGreen
                    ) {
                        MetricRow(
                            listOf(
                                MetricCell("Muscle Mass", fmt(report.muscleMassKg, 2), "kg", report.muscleMassRating),
                                MetricCell("Muscle Rate", fmt(report.muscleRatePercent, 2), "%", null),
                                MetricCell("Skeletal Muscle", fmt(report.skeletalMusclePercent, 2), "%", report.skeletalMuscleRating)
                            )
                        )
                        MetricRow(
                            listOf(
                                MetricCell("Skeletal Mass", fmt(report.skeletalMuscleMassKg, 2), "kg", report.skeletalMuscleRating),
                                MetricCell("Bone Mass", fmt(report.boneMassKg, 2), "kg", report.boneMassRating),
                                MetricCell("Lean Weight", fmt(report.leanBodyMassKg, 2), "kg", null)
                            )
                        )
                    }
                }

                // Water & Protein
                item {
                    MetricSection(
                        title = "Water & Protein",
                        subtitle = "Hydration and building blocks",
                        accent = colors.accentPrimary
                    ) {
                        MetricRow(
                            listOf(
                                MetricCell("Body Water", fmt(report.bodyWaterPercent, 2), "%", report.bodyWaterRating),
                                MetricCell("Water Weight", fmt(report.waterWeightKg, 2), "kg", report.bodyWaterRating)
                            )
                        )
                        MetricRow(
                            listOf(
                                MetricCell("Protein Mass", fmt(report.proteinMassKg, 2), "kg", report.proteinRating),
                                MetricCell("Protein", fmt(report.proteinPercent, 2), "%", report.proteinRating)
                            )
                        )
                    }
                }

                // Metabolism
                item {
                    MetricSection(
                        title = "Metabolism",
                        subtitle = "Energy and ideal weight",
                        accent = colors.positiveGreen
                    ) {
                        MetricRow(
                            listOf(
                                MetricCell("BMR", "${report.bmrKcal}", "kcal", report.bmrRating),
                                MetricCell("Ideal Weight", fmt(report.idealBodyWeightKg, 2), "kg", null)
                            )
                        )
                    }
                }

                // Your Goal (clean unwrapped titles, zero truncation!)
                item {
                    MetricSection(
                        title = "Your Goal",
                        subtitle = "To reach your standard body",
                        accent = colors.accentPrimary
                    ) {
                        MetricRow(
                            listOf(
                                MetricCell(
                                    label = "Target Weight",
                                    value = fmt(report.recommendedTargetWeightKg, 1),
                                    unit = "kg",
                                    rating = null,
                                    containerColor = colors.cardTintedLavender
                                ),
                                MetricCell(
                                    label = "Weight Control",
                                    value = signed(report.weightControlKg),
                                    unit = "kg",
                                    rating = null,
                                    note = controlNote(report.weightControlKg)
                                )
                            )
                        )
                        MetricRow(
                            listOf(
                                MetricCell(
                                    label = "Fat Control",
                                    value = signed(report.fatControlKg),
                                    unit = "kg",
                                    rating = null,
                                    note = controlNote(report.fatControlKg)
                                ),
                                MetricCell(
                                    label = "Muscle Control",
                                    value = signed(report.muscleControlKg),
                                    unit = "kg",
                                    rating = null,
                                    note = if (report.muscleControlKg > 0.05) "to gain" else "on target"
                                )
                            )
                        )
                    }
                }

                // Daily Nutrition split bar
                item {
                    MetricSection(
                        title = "Daily Nutrition",
                        subtitle = "Base ≈ ${report.bmrKcal} kcal/day",
                        accent = colors.cautionAmber
                    ) {
                        val totalG = (report.dailyProteinGrams + report.dailyCarbsGrams + report.dailyFatsGrams).coerceAtLeast(1)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(ExpressiveShapes.Pill),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Box(
                                Modifier
                                    .weight(report.dailyProteinGrams.toFloat() / totalG)
                                    .fillMaxSize()
                                    .background(colors.accentPrimary)
                            )
                            Box(
                                Modifier
                                    .weight(report.dailyCarbsGrams.toFloat() / totalG)
                                    .fillMaxSize()
                                    .background(colors.cautionAmber)
                            )
                            Box(
                                Modifier
                                    .weight(report.dailyFatsGrams.toFloat() / totalG)
                                    .fillMaxSize()
                                    .background(colors.heartAccent)
                            )
                        }
                        MetricRow(
                            listOf(
                                MetricCell("Protein", "${report.dailyProteinGrams}", "g/day", null, note = null),
                                MetricCell("Carbs", "${report.dailyCarbsGrams}", "g/day", null, note = null),
                                MetricCell("Fats", "${report.dailyFatsGrams}", "g/day", null, note = null)
                            )
                        )
                    }
                }

                // Explainer card
                item {
                    Surface(
                        onClick = { showExplainSheet = true },
                        shape = RoundedCornerShape(24.dp),
                        color = colors.card,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(colors.cardTintedLavender),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Info, contentDescription = null, tint = colors.accentPrimary)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("How we measure", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                Text(
                                    when {
                                        report.isImpedanceDerived -> "Calculated locally from scale weight + live impedance (${report.impedanceOhm} Ω)."
                                        report.isDirectBodyFatInput -> "Anchored to your logged body fat % and weight."
                                        else -> "Estimated offline from weight, height, age, and gender (stand barefoot once SSW526 sync finishes)."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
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

    if (showExplainSheet) {
        QoreModalBottomSheet(onDismissRequest = { showExplainSheet = false }, containerColor = colors.surfaceLow) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("How body composition works", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                Text(
                    "All calculations run 100% locally on your phone with zero cloud uploads. Weight comes from your real scale or manual log. When bioelectrical impedance (Ω) is received barefoot from a BIA scale, fat-free mass uses the published impedance index equation; otherwise Qore Health uses standard Deurenberg BMI-based estimates and Mifflin-St Jeor BMR. Treat composition breakdown numbers as trend estimates rather than clinical scans.",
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
private fun ProfileStat(label: String, value: String, fg: Color, sub: Color) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), color = fg)
        Text(label, style = MaterialTheme.typography.labelSmall, color = sub)
    }
}

@Composable
private fun BodyHeroCard(report: BodyCompositionReport) {
    val colors = QoreTheme.colors
    QoreCard(containerColor = colors.card, shape = RoundedCornerShape(28.dp), contentPadding = 18.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Weight", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = fmt(report.weightKg, 2),
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 40.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colors.textPrimary
                        )
                        Text("kg", style = MaterialTheme.typography.titleMedium, color = colors.textSecondary, modifier = Modifier.padding(bottom = 6.dp))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(modifier = Modifier.size(62.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawArc(
                                color = colors.positiveGreen.copy(alpha = 0.2f),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = colors.positiveGreen,
                                startAngle = -90f,
                                sweepAngle = 360f * (report.bodyScore / 100f),
                                useCenter = false,
                                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        Text(
                            text = "${report.bodyScore}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum"),
                            color = colors.positiveGreen
                        )
                    }
                    Column {
                        Text("Body Score", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                        Text(report.bodyScoreLabel, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = colors.positiveGreen)
                    }
                }
            }
            MetricRow(
                listOf(
                    MetricCell("BMI", fmt(report.bmi, 2), "", null),
                    MetricCell("Classification", report.bmiCategory, "", null),
                    MetricCell(
                        "Body Age",
                        "${report.bodyAge}",
                        "",
                        null,
                        note = when {
                            report.bodyAgeDeltaYears < 0 -> "${abs(report.bodyAgeDeltaYears)}y younger"
                            report.bodyAgeDeltaYears > 0 -> "${report.bodyAgeDeltaYears}y older"
                            else -> "on target"
                        }
                    )
                )
            )
        }
    }
}

@Composable
private fun MetricSection(
    title: String,
    subtitle: String,
    accent: Color,
    content: @Composable () -> Unit
) {
    val colors = QoreTheme.colors
    QoreCard(containerColor = colors.card, shape = RoundedCornerShape(28.dp), contentPadding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(18.dp)
                        .clip(ExpressiveShapes.Pill)
                        .background(accent)
                )
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary)
                Text("· $subtitle", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary, maxLines = 1)
            }
            content()
        }
    }
}

private data class MetricCell(
    val label: String,
    val value: String,
    val unit: String,
    val rating: CompositionRating?,
    val note: String? = null,
    val containerColor: Color? = null
)

@Composable
private fun MetricRow(items: List<MetricCell?>) {
    val colors = QoreTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { cell ->
            if (cell == null) {
                Spacer(Modifier.weight(1f))
            } else {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(18.dp),
                    color = cell.containerColor ?: colors.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = cell.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            maxLines = 2
                        )
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = cell.value,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = colors.textPrimary,
                                maxLines = 1
                            )
                            if (cell.unit.isNotEmpty()) {
                                Text(
                                    text = cell.unit,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                    modifier = Modifier.padding(bottom = 1.dp)
                                )
                            }
                        }
                        when {
                            cell.rating != null -> {
                                val badgeColor = when (cell.rating) {
                                    CompositionRating.EXCELLENT, CompositionRating.OPTIMAL -> colors.positiveGreen
                                    CompositionRating.STANDARD -> colors.accentPrimary
                                    CompositionRating.LOW -> colors.cautionAmber
                                    CompositionRating.HIGH -> colors.heartAccent
                                }
                                Text(
                                    text = "● ${cell.rating.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeColor
                                )
                            }
                            !cell.note.isNullOrBlank() -> {
                                Text(
                                    text = cell.note,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun fmt(v: Double, decimals: Int): String = "%.${decimals}f".format(Locale.US, v)
private fun signed(v: Double): String = when {
    abs(v) < 0.05 -> "0.0"
    v > 0 -> "+${fmt(v, 1)}"
    else -> fmt(v, 1)
}
private fun controlNote(v: Double): String = when {
    v < -0.05 -> "to lose"
    v > 0.05 -> "to gain"
    else -> "on target"
}
