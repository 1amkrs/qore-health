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
import androidx.compose.material.icons.rounded.Edit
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
import com.qorehealth.core.domain.usecase.BodyCompositionInput
import com.qorehealth.core.domain.usecase.BodyCompositionMath
import com.qorehealth.core.domain.usecase.BodyCompositionReport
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
    onBack: () -> Unit,
    onStartWeighIn: () -> Unit,
    onStopWeighIn: () -> Unit,
    onSaveWeighIn: (weightKg: Double, bodyFatPercent: Double?) -> Unit,
    onUpdateProfile: (heightCm: Int, age: Int, isMale: Boolean) -> Unit
) {
    val colors = QoreTheme.colors
    val isLandscape = rememberIsLandscape()
    var showLogDialog by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showExplainSheet by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(BodyTab.OVERVIEW) }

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
                    Icon(Icons.Rounded.Info, contentDescription = "How we measure", tint = colors.textSecondary)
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
                            Text(
                                text = smartScaleState.statusMessage?.takeIf { scaleBusy }
                                    ?: "Step barefoot on your Dr Trust scale or log a weight manually.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                    Text("Log weight")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val heroBlock: @Composable () -> Unit = {
                BodyHeroSummary(
                    report = report,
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
            val highlightsBlock: @Composable () -> Unit = {
                BodyHighlightsGrid(report = report, onSelectTab = { selectedTab = it })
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
                                onOpenExplain = { showExplainSheet = true }
                            )
                            BodyTab.FAT -> DetailListCard(
                                title = "Body fat",
                                rows = listOf(
                                    DetailRowData("Body fat", "${fmt(report.bodyFatPercent, 2)}%", report.bodyFatRating),
                                    DetailRowData("Fat mass", "${fmt(report.fatMassKg, 2)} kg", report.bodyFatRating),
                                    DetailRowData("Subcutaneous fat", "${fmt(report.subcutaneousFatPercent, 2)}%", report.subcutaneousFatRating),
                                    DetailRowData("Visceral fat", fmt(report.visceralFat, 2), report.visceralFatRating),
                                    DetailRowData("Classification", "${report.bmiCategory} (${report.obesityCode})", null)
                                )
                            )
                            BodyTab.MUSCLE -> DetailListCard(
                                title = "Muscle & bone",
                                rows = listOf(
                                    DetailRowData("Muscle mass", "${fmt(report.muscleMassKg, 2)} kg", report.muscleMassRating),
                                    DetailRowData("Muscle rate", "${fmt(report.muscleRatePercent, 2)}%", null),
                                    DetailRowData("Skeletal muscle", "${fmt(report.skeletalMusclePercent, 2)}%", report.skeletalMuscleRating),
                                    DetailRowData("Skeletal mass", "${fmt(report.skeletalMuscleMassKg, 2)} kg", null),
                                    DetailRowData("Bone mass", "${fmt(report.boneMassKg, 2)} kg", report.boneMassRating),
                                    DetailRowData("Weight without fat", "${fmt(report.leanBodyMassKg, 2)} kg", null)
                                )
                            )
                            BodyTab.HYDRATION -> DetailListCard(
                                title = "Water, protein & metabolism",
                                rows = listOf(
                                    DetailRowData("Body water", "${fmt(report.bodyWaterPercent, 2)}%", report.bodyWaterRating),
                                    DetailRowData("Water weight", "${fmt(report.waterWeightKg, 2)} kg", null),
                                    DetailRowData("Protein", "${fmt(report.proteinPercent, 2)}%", report.proteinRating),
                                    DetailRowData("Protein mass", "${fmt(report.proteinMassKg, 2)} kg", null),
                                    DetailRowData("BMR", "${report.bmrKcal} kcal/day", report.bmrRating),
                                    DetailRowData("Ideal body weight", "${fmt(report.idealBodyWeightKg, 2)} kg", null)
                                )
                            )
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
                                highlightsBlock()
                            }
                            Column(modifier = Modifier.weight(1.05f)) {
                                detailBlock()
                            }
                        }
                    }
                } else {
                    item { heroBlock() }
                    item { highlightsBlock() }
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

    if (showExplainSheet) {
        QoreModalBottomSheet(onDismissRequest = { showExplainSheet = false }, containerColor = colors.surfaceLow) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("How we measure", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                Text(
                    "All calculations run locally on your phone. Your Dr Trust SSW526 sends real weight (kg) and barefoot foot-to-foot impedance (Ω). Fat-free mass uses a peer-reviewed standing foot-to-foot DXA-validated BIA equation, so numbers can differ from Dr Trust's private alg=0x03 curve. When no Ω reading is available, Qore Health falls back to standard Deurenberg BMI-based estimates and Mifflin-St Jeor BMR. Focus on weekly trends under consistent morning conditions.",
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
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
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
                    }
                    Text(
                        text = when {
                            scaleBusy && !scaleMessage.isNullOrBlank() -> scaleMessage
                            report.isImpedanceDerived -> "${report.impedanceOhm} Ω · BIA reading"
                            report.isDirectBodyFatInput -> "Logged body fat baseline"
                            else -> "BMI-based estimate"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accentPrimary
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(modifier = Modifier.size(64.dp), contentAlignment = Alignment.Center) {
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeroChip("BMI ${fmt(report.bmi, 1)}", colors.card.copy(alpha = 0.55f), colors.heroCardText, Modifier.weight(1f))
                HeroChip(report.bmiCategory, colors.card.copy(alpha = 0.55f), colors.heroCardText, Modifier.weight(1f))
                HeroChip("Body age ${report.bodyAge}", colors.card.copy(alpha = 0.55f), colors.heroCardText, Modifier.weight(1.15f))
            }
        }
    }
}

@Composable
private fun HeroChip(text: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = ExpressiveShapes.Pill, color = bg) {
        Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), contentAlignment = Alignment.Center) {
            Text(text, style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = fg, maxLines = 1)
        }
    }
}

@Composable
private fun BodyHighlightsGrid(
    report: BodyCompositionReport,
    onSelectTab: (BodyTab) -> Unit
) {
    val colors = QoreTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HighlightTile(
                label = "Body fat",
                value = "${fmt(report.bodyFatPercent, 1)}%",
                sub = "${fmt(report.fatMassKg, 1)} kg · ${report.bodyFatRating.label}",
                bg = colors.cardTintedRose,
                fg = colors.onCardRose,
                modifier = Modifier.weight(1f),
                onClick = { onSelectTab(BodyTab.FAT) }
            )
            HighlightTile(
                label = "Muscle mass",
                value = "${fmt(report.muscleMassKg, 1)} kg",
                sub = "${fmt(report.muscleRatePercent, 1)}% of weight",
                bg = colors.cardTintedMint,
                fg = colors.onCardMint,
                modifier = Modifier.weight(1f),
                onClick = { onSelectTab(BodyTab.MUSCLE) }
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HighlightTile(
                label = "Body water",
                value = "${fmt(report.bodyWaterPercent, 1)}%",
                sub = "${fmt(report.waterWeightKg, 1)} kg · ${report.bodyWaterRating.label}",
                bg = colors.cardTintedSky,
                fg = colors.onCardSky,
                modifier = Modifier.weight(1f),
                onClick = { onSelectTab(BodyTab.HYDRATION) }
            )
            HighlightTile(
                label = "BMR",
                value = "${report.bmrKcal} kcal",
                sub = "Ideal ${fmt(report.idealBodyWeightKg, 1)} kg",
                bg = colors.cardTintedLavender,
                fg = colors.onCardLavender,
                modifier = Modifier.weight(1f),
                onClick = { onSelectTab(BodyTab.HYDRATION) }
            )
        }
    }
}

@Composable
private fun HighlightTile(
    label: String,
    value: String,
    sub: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(26.dp),
        color = bg
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = fg.copy(alpha = 0.72f), maxLines = 1)
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum"
                ),
                color = fg,
                maxLines = 1
            )
            Text(sub, style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = fg.copy(alpha = 0.74f), maxLines = 1)
        }
    }
}

@Composable
private fun OverviewTabContent(
    report: BodyCompositionReport,
    onOpenExplain: () -> Unit
) {
    val colors = QoreTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Your Goal card
        DetailListCard(
            title = "Your goal",
            rows = listOf(
                DetailRowData("Target weight", "${fmt(report.recommendedTargetWeightKg, 1)} kg", null),
                DetailRowData("Weight control", "${signed(report.weightControlKg)} kg", null, controlNote(report.weightControlKg)),
                DetailRowData("Fat control", "${signed(report.fatControlKg)} kg", null, controlNote(report.fatControlKg)),
                DetailRowData("Muscle control", "${signed(report.muscleControlKg)} kg", null, if (report.muscleControlKg > 0.05) "to gain" else "on target")
            )
        )

        // Daily nutrition split card
        QoreCard(containerColor = colors.card, shape = RoundedCornerShape(26.dp), contentPadding = 18.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Daily nutrition", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary)
                    Text("${report.bmrKcal} kcal", style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = colors.textSecondary)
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

        Surface(
            onClick = onOpenExplain,
            shape = RoundedCornerShape(22.dp),
            color = colors.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = colors.accentPrimary, modifier = Modifier.size(18.dp))
                Text(
                    text = if (report.isImpedanceDerived) {
                        "Calculated from real ${report.impedanceOhm} Ω impedance. Tap to learn more."
                    } else {
                        "Estimated from profile metrics. Tap to learn more."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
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

private data class DetailRowData(
    val label: String,
    val value: String,
    val rating: CompositionRating?,
    val note: String? = null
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(row.label, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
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
                if (idx < rows.lastIndex) {
                    HorizontalDivider(color = colors.surfaceHigh.copy(alpha = 0.6f), thickness = 0.75.dp)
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
