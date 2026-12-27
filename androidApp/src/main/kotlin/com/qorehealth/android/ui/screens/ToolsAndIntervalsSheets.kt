package com.qorehealth.android.ui.screens

import android.content.Intent
import android.media.AudioManager
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.IntentCompat
import com.qorehealth.android.ui.components.ExpressiveWavyCircularProgress
import com.qorehealth.android.ui.components.QoreCard
import com.qorehealth.android.ui.components.QoreModalBottomSheet
import com.qorehealth.android.ui.components.ScallopCookieShape
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.BodyMeasureEntry
import com.qorehealth.core.domain.model.BodyMeasureKey
import com.qorehealth.core.domain.model.CircuitDef
import com.qorehealth.core.domain.model.CircuitStep
import com.qorehealth.core.domain.model.CustomPlace
import com.qorehealth.core.domain.model.EffortScale
import com.qorehealth.core.domain.model.EquipmentType
import com.qorehealth.core.domain.model.GymSessionRecord
import com.qorehealth.core.domain.model.RecoveryProtocol
import com.qorehealth.core.domain.model.RecoverySessionRecord
import com.qorehealth.core.domain.model.WeightUnit
import com.qorehealth.core.domain.usecase.GymCalculators
import com.qorehealth.core.domain.usecase.GymMath
import com.qorehealth.core.domain.usecase.GymProgramsCatalog
import com.qorehealth.core.domain.usecase.HealthMath
import kotlinx.coroutines.delay
import java.util.Locale

enum class WorkoutToolDest(val label: String, val subtitle: String, val icon: ImageVector) {
    PROGRAMS("Programs", "14 templates", Icons.Rounded.FitnessCenter),
    CALCULATORS("Calculators", "12 formulas", Icons.Rounded.Calculate),
    PLACES("Places", "Bars & plates", Icons.Rounded.LocationOn),
    CIRCUITS("Circuits", "HIIT & EMOM", Icons.Rounded.Timer),
    RECOVERY("Recovery", "Sauna & breath", Icons.Rounded.SelfImprovement),
    MEASURES("Body", "12 measures", Icons.Rounded.MonitorWeight),
    PHOTOS("Photos", "Timeline", Icons.Rounded.PhotoLibrary),
    JOURNAL("Journal", "Notes & tags", Icons.Rounded.Book),
    AWARDS("Awards", "PRs & recap", Icons.Rounded.EmojiEvents),
    BACKUP("Backup", "ZIP & CSV", Icons.Rounded.CloudDownload),
    SETTINGS("Preferences", "Timers & weights", Icons.Rounded.Tune),
    NUTRITION("Nutrition", "Beta module", Icons.Rounded.Restaurant)
}

fun buildToolsSections(nutritionEnabled: Boolean): List<Pair<String, List<WorkoutToolDest>>> = buildList {
    add(
        "Training" to listOf(
            WorkoutToolDest.PROGRAMS,
            WorkoutToolDest.CIRCUITS,
            WorkoutToolDest.CALCULATORS,
            WorkoutToolDest.PLACES
        )
    )
    add(
        "Body & Mind" to buildList {
            add(WorkoutToolDest.RECOVERY)
            add(WorkoutToolDest.MEASURES)
            add(WorkoutToolDest.PHOTOS)
            add(WorkoutToolDest.JOURNAL)
            if (nutritionEnabled) add(WorkoutToolDest.NUTRITION)
        }
    )
    add(
        "Progress & Setup" to listOf(
            WorkoutToolDest.AWARDS,
            WorkoutToolDest.SETTINGS,
            WorkoutToolDest.BACKUP
        )
    )
}

@Composable
fun ToolsHubGridSections(
    nutritionEnabled: Boolean,
    liveSubtitles: Map<WorkoutToolDest, String> = emptyMap(),
    columns: Int = 2,
    onSelect: (WorkoutToolDest) -> Unit
) {
    val colors = QoreTheme.colors
    val sections = remember(nutritionEnabled) { buildToolsSections(nutritionEnabled) }
    val safeColumns = columns.coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        sections.forEach { (sectionTitle, items) ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = sectionTitle.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp
                    ),
                    color = colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                items.chunked(safeColumns).forEach { rowItems ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rowItems.forEach { dest ->
                            val (bg, fg, iconTint) = when (dest) {
                                WorkoutToolDest.PROGRAMS, WorkoutToolDest.AWARDS ->
                                    Triple(colors.cardTintedLavender, colors.onCardLavender, colors.accentPrimary)
                                WorkoutToolDest.CIRCUITS, WorkoutToolDest.CALCULATORS ->
                                    Triple(colors.cardTintedSky, colors.onCardSky, colors.distanceAccent)
                                WorkoutToolDest.RECOVERY, WorkoutToolDest.NUTRITION, WorkoutToolDest.PLACES ->
                                    Triple(colors.cardTintedMint, colors.onCardMint, colors.positiveGreen)
                                WorkoutToolDest.MEASURES ->
                                    Triple(colors.cardTintedAmber, colors.onCardAmber, colors.calorieAccent)
                                WorkoutToolDest.PHOTOS, WorkoutToolDest.JOURNAL ->
                                    Triple(colors.cardTintedRose, colors.onCardRose, colors.heartAccent)
                                else ->
                                    Triple(colors.card, colors.textPrimary, colors.accentPrimary)
                            }
                            Surface(
                                onClick = { onSelect(dest) },
                                shape = RoundedCornerShape(24.dp),
                                color = bg,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(
                                                    if (dest == WorkoutToolDest.AWARDS) ScallopCookieShape(lobes = 8, depthFraction = 0.08f)
                                                    else RoundedCornerShape(13.dp)
                                                )
                                                .background(iconTint.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(dest.icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
                                        }
                                        Icon(
                                            Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            tint = fg.copy(alpha = 0.45f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text(dest.label, style = MaterialTheme.typography.titleSmall, color = fg, maxLines = 1)
                                        Text(
                                            text = liveSubtitles[dest] ?: dest.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = fg.copy(alpha = 0.72f),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                        repeat(safeColumns - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsHubModal(
    nutritionEnabled: Boolean,
    liveSubtitles: Map<WorkoutToolDest, String> = emptyMap(),
    onSelect: (WorkoutToolDest) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = QoreTheme.colors
    QoreModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(ScallopCookieShape(lobes = 9, depthFraction = 0.08f))
                        .background(colors.accentPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.GridView, contentDescription = null, tint = colors.onAccentPrimary, modifier = Modifier.size(22.dp))
                }
                Column {
                    Text("Workout Tools", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                    Text("Training, tracking, and gear in one place.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                }
            }

            ToolsHubGridSections(
                nutritionEnabled = nutritionEnabled,
                liveSubtitles = liveSubtitles,
                onSelect = onSelect
            )
            Spacer(Modifier.height(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CalculatorsModal(
    unit: WeightUnit,
    activePlace: CustomPlace?,
    bodyMeasures: List<BodyMeasureEntry> = emptyList(),
    gymSessions: List<GymSessionRecord> = emptyList(),
    savedHeightCm: Int = 175,
    savedAge: Int = 26,
    savedIsMale: Boolean = true,
    onSaveProfile: (heightCm: Int, age: Int, isMale: Boolean) -> Unit = { _, _, _ -> },
    onDismiss: () -> Unit
) {
    val colors = QoreTheme.colors
    val names = listOf("1RM", "Plates", "Warm-up", "RPE/RIR", "BMI", "Body Fat", "TDEE", "DOTS", "Wilks", "FFMI", "Protein", "Water")
    var selected by remember { mutableIntStateOf(0) }

    val autoFill = remember(bodyMeasures, gymSessions) {
        fun latestVal(key: BodyMeasureKey): Double? =
            bodyMeasures.filter { it.key == key && it.value > 0.0 }.maxByOrNull { it.dateEpochMs }?.value
        val bestSet = gymSessions
            .flatMap { it.entries }
            .flatMap { it.sets }
            .filter { it.completed && it.weightKg > 0.0 && it.reps > 0 }
            .maxByOrNull {
                GymCalculators.oneRepMax(it.weightKg, it.reps).averageKg
            }
        val bestLiftByName = gymSessions
            .flatMap { it.entries }
            .mapNotNull { ex ->
                val max1Rm = ex.sets
                    .filter { it.completed && it.weightKg > 0.0 && it.reps > 0 }
                    .maxOfOrNull { GymCalculators.oneRepMax(it.weightKg, it.reps).averageKg }
                if (max1Rm != null) ex.exerciseName.lowercase() to max1Rm else null
            }
        val squat = bestLiftByName.filter { "squat" in it.first }.maxOfOrNull { it.second } ?: 0.0
        val bench = bestLiftByName.filter { "bench" in it.first }.maxOfOrNull { it.second } ?: 0.0
        val deadlift = bestLiftByName.filter { "deadlift" in it.first }.maxOfOrNull { it.second } ?: 0.0
        val sbdTotal = if (squat > 0 && bench > 0 && deadlift > 0) squat + bench + deadlift else null
        CalcAutoFill(
            weightKg = latestVal(BodyMeasureKey.WEIGHT),
            waistCm = latestVal(BodyMeasureKey.WAIST),
            neckCm = latestVal(BodyMeasureKey.NECK),
            hipsCm = latestVal(BodyMeasureKey.HIPS),
            bodyFatPct = latestVal(BodyMeasureKey.BODY_FAT),
            bestSetWeightKg = bestSet?.weightKg,
            bestSetReps = bestSet?.reps,
            sbdTotalKg = sbdTotal
        )
    }

    var weightStr by remember(autoFill.bestSetWeightKg) {
        mutableStateOf(autoFill.bestSetWeightKg?.let { GymMath.formatWeight(it) } ?: "80")
    }
    var repsStr by remember(autoFill.bestSetReps) {
        mutableStateOf(autoFill.bestSetReps?.toString() ?: "8")
    }
    var barStr by remember { mutableStateOf(GymMath.formatWeight(activePlace?.barWeightKg ?: unit.barDefault)) }
    var heightStr by remember(savedHeightCm) { mutableStateOf(savedHeightCm.toString()) }
    var bwStr by remember(autoFill.weightKg) {
        mutableStateOf(autoFill.weightKg?.let { GymMath.formatWeight(it) } ?: "75")
    }
    var ageStr by remember(savedAge) { mutableStateOf(savedAge.toString()) }
    var waistStr by remember(autoFill.waistCm) {
        mutableStateOf(autoFill.waistCm?.let { GymMath.formatWeight(it) } ?: "82")
    }
    var neckStr by remember(autoFill.neckCm) {
        mutableStateOf(autoFill.neckCm?.let { GymMath.formatWeight(it) } ?: "38")
    }
    var hipStr by remember(autoFill.hipsCm) {
        mutableStateOf(autoFill.hipsCm?.let { GymMath.formatWeight(it) } ?: "95")
    }
    var bfStr by remember(autoFill.bodyFatPct) {
        mutableStateOf(autoFill.bodyFatPct?.let { String.format(Locale.US, "%.1f", it) } ?: "16")
    }
    var totalStr by remember(autoFill.sbdTotalKg) {
        mutableStateOf(autoFill.sbdTotalKg?.let { GymMath.formatWeight(it) } ?: "400")
    }
    var trainMinStr by remember { mutableStateOf("60") }
    var isMale by remember(savedIsMale) { mutableStateOf(savedIsMale) }

    fun persistProfile(hText: String = heightStr, aText: String = ageStr, male: Boolean = isMale) {
        val hVal = hText.toDoubleOrNull()?.toInt() ?: savedHeightCm
        val aVal = aText.toIntOrNull() ?: savedAge
        onSaveProfile(hVal, aVal, male)
    }

    QoreModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Calculators (12)", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                if (autoFill.hasAny) {
                    Surface(shape = ExpressiveShapes.Pill, color = colors.cardTintedMint) {
                        Text(
                            text = "From your logs",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.onCardMint,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(names.indices.toList()) { i ->
                    val active = selected == i
                    Surface(
                        onClick = { selected = i },
                        shape = ExpressiveShapes.Pill,
                        color = if (active) colors.accentPrimary else colors.surfaceContainer
                    ) {
                        Text(names[i], style = MaterialTheme.typography.labelMedium, color = if (active) colors.onAccentPrimary else colors.textPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                    }
                }
            }

            val w = weightStr.toDoubleOrNull() ?: 0.0
            val r = repsStr.toIntOrNull() ?: 1
            val bw = bwStr.toDoubleOrNull() ?: 75.0
            val h = heightStr.toDoubleOrNull() ?: 175.0

            when (selected) {
                0 -> { // 1RM
                    CalcField("Weight (kg)", weightStr) { weightStr = it }
                    CalcField("Reps", repsStr) { repsStr = it }
                    val res = GymCalculators.oneRepMax(w, r)
                    QoreCard(modifier = Modifier.fillMaxWidth(), containerColor = colors.cardTintedLavender, shape = RoundedCornerShape(22.dp), contentPadding = 16.dp) {
                        Text("Estimated 1RM", style = MaterialTheme.typography.labelSmall, color = colors.onCardLavender.copy(alpha = 0.72f))
                        Text(GymMath.formatWeightWithUnit(res.averageKg, unit), style = MaterialTheme.typography.displaySmall, color = colors.onCardLavender)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            res.percentages.forEach { (pct, kg) ->
                                Surface(shape = ExpressiveShapes.Pill, color = colors.card.copy(alpha = 0.65f)) {
                                    Text("$pct%: ${GymMath.formatWeightWithUnit(kg, unit)}", style = MaterialTheme.typography.labelSmall, color = colors.onCardLavender, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                                }
                            }
                        }
                    }
                }
                1 -> { // Inventory-aware plates
                    CalcField("Target total (${unit.label})", weightStr) { weightStr = it }
                    CalcField("Bar (${unit.label})", barStr) { barStr = it }
                    val res = GymCalculators.loadPlatesWithInventory(w, barStr.toDoubleOrNull() ?: unit.barDefault, unit, activePlace?.plateCountsKg.takeIf { unit == WeightUnit.KG })
                    QoreCard(modifier = Modifier.fillMaxWidth(), containerColor = colors.cardTintedSky, shape = RoundedCornerShape(22.dp), contentPadding = 16.dp) {
                        Text(activePlace?.let { "Using ${it.name} plates" } ?: "Standard plates per side", style = MaterialTheme.typography.labelSmall, color = colors.onCardSky.copy(alpha = 0.72f))
                        Spacer(Modifier.height(6.dp))
                        if (res.perSide.isEmpty()) Text("Bar only.", color = colors.onCardSky)
                        else FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            res.perSide.forEach { p ->
                                Surface(shape = ExpressiveShapes.Pill, color = colors.card) {
                                    Text("${GymMath.formatWeight(p)} ${unit.label}", style = MaterialTheme.typography.labelLarge, color = colors.onCardSky, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                                }
                            }
                        }
                        if (res.remainder > 0.05) {
                            Spacer(Modifier.height(6.dp))
                            Text("Achieved ${GymMath.formatWeight(res.achievedTotal)} ${unit.label} (short ${GymMath.formatWeight(res.remainder)})", style = MaterialTheme.typography.bodySmall, color = colors.heartAccent)
                        }
                    }
                }
                2 -> { // Warm-up ramp
                    CalcField("Working weight (kg)", weightStr) { weightStr = it }
                    val ramp = GymCalculators.warmupRamp(w, activePlace?.barWeightKg ?: 20.0)
                    QoreCard(modifier = Modifier.fillMaxWidth(), containerColor = colors.card, shape = RoundedCornerShape(22.dp), contentPadding = 14.dp) {
                        ramp.forEach { st ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(st.label, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                Text("${GymMath.formatWeightWithUnit(st.weightKg, unit)} × ${st.reps}", style = MaterialTheme.typography.labelLarge, color = colors.accentPrimary)
                            }
                        }
                    }
                }
                3 -> { // RPE/RIR table
                    CalcField("Reps (1-15)", repsStr) { repsStr = it }
                    QoreCard(modifier = Modifier.fillMaxWidth(), containerColor = colors.card, shape = RoundedCornerShape(22.dp), contentPadding = 14.dp) {
                        listOf(10f, 9.5f, 9f, 8.5f, 8f, 7.5f, 7f, 6f).forEach { rpe ->
                            val pct = GymCalculators.rpePercentOf1Rm(r, rpe)
                            val rir = GymCalculators.rpeToRir(rpe)
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("RPE $rpe · RIR $rir", style = MaterialTheme.typography.bodySmall, color = colors.textPrimary)
                                Text(String.format(Locale.US, "%.0f%% 1RM", pct), style = MaterialTheme.typography.labelLarge, color = colors.accentPrimary)
                            }
                        }
                    }
                }
                4 -> { // BMI
                    CalcField("Weight (kg)", bwStr) { bwStr = it }
                    CalcField("Height (cm)", heightStr) { heightStr = it; persistProfile(hText = it) }
                    val (bmiVal, band) = GymCalculators.bmi(bw, h)
                    CalcResultCard("BMI", String.format(Locale.US, "%.1f", bmiVal), band, colors.cardTintedMint, colors.onCardMint)
                }
                5 -> { // Body fat
                    SexToggleRow(isMale) { isMale = it; persistProfile(male = it) }
                    CalcField("Height (cm)", heightStr) { heightStr = it; persistProfile(hText = it) }
                    CalcField("Waist (cm)", waistStr) { waistStr = it }
                    CalcField("Neck (cm)", neckStr) { neckStr = it }
                    if (!isMale) CalcField("Hip (cm)", hipStr) { hipStr = it }
                    val bf = GymCalculators.bodyFatNavy(isMale, h, waistStr.toDoubleOrNull() ?: 0.0, neckStr.toDoubleOrNull() ?: 0.0, hipStr.toDoubleOrNull() ?: 0.0)
                    CalcResultCard("U.S. Navy Body Fat", bf?.let { String.format(Locale.US, "%.1f%%", it) } ?: "–", "Wellness estimate only", colors.cardTintedAmber, colors.onCardAmber)
                }
                6 -> { // TDEE
                    SexToggleRow(isMale) { isMale = it; persistProfile(male = it) }
                    CalcField("Weight (kg)", bwStr) { bwStr = it }
                    CalcField("Height (cm)", heightStr) { heightStr = it; persistProfile(hText = it) }
                    CalcField("Age", ageStr) { ageStr = it; persistProfile(aText = it) }
                    val res = GymCalculators.tdee(isMale, bw, h, ageStr.toIntOrNull() ?: 26)
                    QoreCard(modifier = Modifier.fillMaxWidth(), containerColor = colors.cardTintedLavender, shape = RoundedCornerShape(22.dp), contentPadding = 16.dp) {
                        Text("Maintenance: ${res.maintenanceKcal} kcal", style = MaterialTheme.typography.titleLarge, color = colors.onCardLavender)
                        Text("BMR ${res.bmrKcal} · Cut ${res.cutKcal} · Bulk ${res.bulkKcal} kcal", style = MaterialTheme.typography.bodySmall, color = colors.onCardLavender.copy(alpha = 0.8f))
                    }
                }
                7 -> { // DOTS
                    SexToggleRow(isMale) { isMale = it; persistProfile(male = it) }
                    CalcField("Bodyweight (kg)", bwStr) { bwStr = it }
                    CalcField("S/B/D Total (kg)", totalStr) { totalStr = it }
                    val sc = GymCalculators.dotsScore(isMale, bw, totalStr.toDoubleOrNull() ?: 0.0)
                    CalcResultCard("DOTS Score", String.format(Locale.US, "%.1f", sc), "Powerlifting relative strength", colors.cardTintedSky, colors.onCardSky)
                }
                8 -> { // Wilks
                    SexToggleRow(isMale) { isMale = it; persistProfile(male = it) }
                    CalcField("Bodyweight (kg)", bwStr) { bwStr = it }
                    CalcField("S/B/D Total (kg)", totalStr) { totalStr = it }
                    val sc = GymCalculators.wilksScore(isMale, bw, totalStr.toDoubleOrNull() ?: 0.0)
                    CalcResultCard("Wilks Score", String.format(Locale.US, "%.1f", sc), "Classic relative strength", colors.cardTintedSky, colors.onCardSky)
                }
                9 -> { // FFMI
                    CalcField("Weight (kg)", bwStr) { bwStr = it }
                    CalcField("Height (cm)", heightStr) { heightStr = it; persistProfile(hText = it) }
                    CalcField("Body fat (%)", bfStr) { bfStr = it }
                    val (raw, norm) = GymCalculators.ffmi(bw, h, bfStr.toDoubleOrNull() ?: 16.0)
                    CalcResultCard("FFMI", String.format(Locale.US, "%.1f", raw), String.format(Locale.US, "Height-normalized: %.1f", norm), colors.cardTintedMint, colors.onCardMint)
                }
                10 -> { // Protein
                    CalcField("Bodyweight (kg)", bwStr) { bwStr = it }
                    val rng = GymCalculators.proteinRangeGrams(bw, "Build")
                    CalcResultCard("Daily Protein", "${rng.first}–${rng.last} g", "Muscle building estimate (1.6–2.2 g/kg)", colors.cardTintedMint, colors.onCardMint)
                }
                else -> { // Water
                    CalcField("Bodyweight (kg)", bwStr) { bwStr = it }
                    CalcField("Training min", trainMinStr) { trainMinStr = it }
                    val ml = GymCalculators.waterTargetMl(bw, trainMinStr.toIntOrNull() ?: 0)
                    CalcResultCard("Daily Water", String.format(Locale.US, "%.1f L", ml / 1000.0), "$ml mL adjusted for training", colors.cardTintedSky, colors.onCardSky)
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

private data class CalcAutoFill(
    val weightKg: Double? = null,
    val waistCm: Double? = null,
    val neckCm: Double? = null,
    val hipsCm: Double? = null,
    val bodyFatPct: Double? = null,
    val bestSetWeightKg: Double? = null,
    val bestSetReps: Int? = null,
    val sbdTotalKg: Double? = null
) {
    val hasAny: Boolean
        get() = weightKg != null || waistCm != null || neckCm != null ||
            hipsCm != null || bodyFatPct != null || bestSetWeightKg != null || sbdTotalKg != null
}

@Composable
internal fun CalcField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { s -> onChange(s.filter { it.isDigit() || it == '.' }) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun SexToggleRow(isMale: Boolean, onChange: (Boolean) -> Unit) {
    val colors = QoreTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(true to "Male", false to "Female").forEach { (m, label) ->
            Surface(
                onClick = { onChange(m) },
                shape = ExpressiveShapes.Pill,
                color = if (isMale == m) colors.accentPrimary else colors.surfaceContainer,
                modifier = Modifier.weight(1f)
            ) {
                Box(modifier = Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                    Text(label, style = MaterialTheme.typography.labelLarge, color = if (isMale == m) colors.onAccentPrimary else colors.textPrimary)
                }
            }
        }
    }
}

@Composable
private fun CalcResultCard(title: String, big: String, sub: String, bg: Color, fg: Color) {
    QoreCard(modifier = Modifier.fillMaxWidth(), containerColor = bg, shape = RoundedCornerShape(22.dp), contentPadding = 16.dp) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.72f))
        Text(big, style = MaterialTheme.typography.displaySmall, color = fg)
        Text(sub, style = MaterialTheme.typography.bodySmall, color = fg.copy(alpha = 0.8f))
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomPlacesModal(
    places: List<CustomPlace>,
    activePlaceId: String?,
    onSetActive: (String?) -> Unit,
    onSave: (CustomPlace) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = QoreTheme.colors
    var name by remember { mutableStateOf("") }
    var barKg by remember { mutableStateOf("20") }
    var dumbbellsText by remember { mutableStateOf("5, 10, 15, 20") }
    val selectedEquip = remember { mutableStateListOf(*EquipmentType.entries.toTypedArray()) }
    val plateCounts = remember {
        mutableStateMapOf<Double, Int>().apply { putAll(CustomPlace.defaultMetricPlates()) }
    }
    val plateSizes = remember { listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25) }

    QoreModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Custom Places", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            Surface(
                onClick = { onSetActive(null) },
                shape = RoundedCornerShape(18.dp),
                color = if (activePlaceId == null) colors.cardTintedMint else colors.card,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Use global preset filter", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary, modifier = Modifier.padding(14.dp))
            }
            places.forEach { p ->
                Surface(
                    onClick = { onSetActive(p.id) },
                    shape = RoundedCornerShape(18.dp),
                    color = if (activePlaceId == p.id) colors.cardTintedLavender else colors.card,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            Text("Bar ${GymMath.formatWeight(p.barWeightKg)} kg · ${p.allowedEquipment.size} kit types", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                        IconButton(onClick = { onDelete(p.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = colors.heartAccent)
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("Add new place", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Place name (e.g. Home Garage)") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
            CalcField("Barbell weight (kg)", barKg) { barKg = it }
            OutlinedTextField(value = dumbbellsText, onValueChange = { dumbbellsText = it }, label = { Text("Dumbbells (kg, comma separated)") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                EquipmentType.entries.forEach { eq ->
                    val on = eq in selectedEquip
                    Surface(
                        onClick = { if (on) selectedEquip.remove(eq) else selectedEquip.add(eq) },
                        shape = ExpressiveShapes.Pill,
                        color = if (on) colors.accentPrimary else colors.surfaceContainer
                    ) {
                        Text(eq.displayName, style = MaterialTheme.typography.labelSmall, color = if (on) colors.onAccentPrimary else colors.textPrimary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                }
            }
            Text("Owned plate pairs (kg)", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                plateSizes.forEach { sizeKg ->
                    val count = plateCounts[sizeKg] ?: 0
                    val pairs = count / 2
                    Surface(shape = ExpressiveShapes.Pill, color = if (pairs > 0) colors.cardTintedSky else colors.surfaceContainer) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                "−",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (pairs > 0) colors.textPrimary else colors.textSecondary.copy(alpha = 0.4f),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(enabled = pairs > 0) {
                                        plateCounts[sizeKg] = (count - 2).coerceAtLeast(0)
                                    }
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                            Text(
                                "${GymMath.formatWeight(sizeKg)}: ${pairs}p",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (pairs > 0) colors.onCardSky else colors.textSecondary
                            )
                            Text(
                                "+",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.accentPrimary,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        plateCounts[sizeKg] = (count + 2).coerceAtMost(40)
                                    }
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
            Button(
                onClick = {
                    val dbs = dumbbellsText.split(",").mapNotNull { it.trim().toDoubleOrNull() }
                    if (name.isNotBlank()) {
                        onSave(
                            CustomPlace(
                                id = "place-${System.currentTimeMillis()}",
                                name = name.trim(),
                                allowedEquipment = selectedEquip.toSet().ifEmpty { EquipmentType.entries.toSet() },
                                barWeightKg = barKg.toDoubleOrNull() ?: 20.0,
                                plateCountsKg = plateCounts.filterValues { it > 0 }.toMap(),
                                dumbbellsKg = dbs
                            )
                        )
                        name = ""
                    }
                },
                enabled = name.isNotBlank(),
                shape = ExpressiveShapes.Pill,
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text("Save place") }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CircuitsModal(
    circuits: List<CircuitDef>,
    onSave: (CircuitDef) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = QoreTheme.colors
    val context = LocalContext.current
    var running by remember { mutableStateOf<CircuitDef?>(null) }
    var roundIdx by remember { mutableIntStateOf(0) }
    var stepIdx by remember { mutableIntStateOf(0) }
    var isWork by remember { mutableStateOf(true) }
    var remSec by remember { mutableIntStateOf(0) }
    var newName by remember { mutableStateOf("") }
    var newWork by remember { mutableStateOf("40") }
    var newRest by remember { mutableStateOf("20") }
    var newRounds by remember { mutableStateOf("4") }

    fun beep() {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
            tg.startTone(ToneGenerator.TONE_PROP_BEEP, 160)
        }
        runCatching {
            val v: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(VibratorManager::class.java))?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Vibrator::class.java)
            }
            v?.vibrate(VibrationEffect.createOneShot(180L, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    LaunchedEffect(running, roundIdx, stepIdx, isWork) {
        val c = running ?: return@LaunchedEffect
        val step = c.steps.getOrNull(stepIdx) ?: run { running = null; return@LaunchedEffect }
        remSec = if (isWork) step.workSeconds else step.restSeconds
        while (remSec > 0 && running != null) {
            delay(1000L)
            remSec -= 1
        }
        if (running == null) return@LaunchedEffect
        beep()
        if (isWork && step.restSeconds > 0) {
            isWork = false
        } else {
            isWork = true
            if (stepIdx + 1 < c.steps.size) stepIdx++
            else if (roundIdx + 1 < c.rounds) { stepIdx = 0; roundIdx++ }
            else running = null
        }
    }

    QoreModalBottomSheet(
        onDismissRequest = { running = null; onDismiss() },
        containerColor = colors.surfaceLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val active = running
            if (active != null) {
                val step = active.steps.getOrNull(stepIdx)
                val total = (if (isWork) step?.workSeconds else step?.restSeconds)?.coerceAtLeast(1) ?: 1
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(active.name, style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                    Text("Round ${roundIdx + 1} / ${active.rounds} · ${if (isWork) "WORK" else "REST"}", style = MaterialTheme.typography.labelLarge, color = if (isWork) colors.accentPrimary else colors.positiveGreen)
                    ExpressiveWavyCircularProgress(
                        progress = remSec.toFloat() / total.toFloat(),
                        size = 180.dp,
                        progressColor = if (isWork) colors.accentPrimary else colors.positiveGreen,
                        trackColor = colors.surfaceContainer
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(HealthMath.formatTimer(remSec * 1000L), style = MaterialTheme.typography.displaySmall, color = colors.textPrimary)
                            Text(step?.label.orEmpty(), style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                    }
                    Button(onClick = { running = null }, shape = ExpressiveShapes.Pill) { Text("Stop circuit") }
                }
            } else {
                Text("Circuits & Intervals", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                circuits.forEach { c ->
                    QoreCard(containerColor = colors.card, shape = RoundedCornerShape(22.dp), contentPadding = 14.dp) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(c.name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                Text("${c.rounds} ${if (c.rounds == 1) "round" else "rounds"} · ${c.steps.size} ${if (c.steps.size == 1) "step" else "steps"}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            }
                            if (!c.isStarter) {
                                IconButton(onClick = { onDelete(c.id) }) { Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = colors.heartAccent) }
                            }
                            Surface(
                                onClick = { roundIdx = 0; stepIdx = 0; isWork = true; running = c },
                                shape = ExpressiveShapes.Pill,
                                color = colors.accentPrimary
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = colors.onAccentPrimary, modifier = Modifier.size(18.dp))
                                    Text("Run", color = colors.onAccentPrimary, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
                Text("Quick custom interval", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("Name") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { CalcField("Work s", newWork) { newWork = it } }
                    Box(Modifier.weight(1f)) { CalcField("Rest s", newRest) { newRest = it } }
                    Box(Modifier.weight(1f)) { CalcField("Rounds", newRounds) { newRounds = it } }
                }
                Button(
                    onClick = {
                        if (newName.isNotBlank()) {
                            onSave(
                                CircuitDef(
                                    id = "circuit-${System.currentTimeMillis()}",
                                    name = newName.trim(),
                                    rounds = (newRounds.toIntOrNull() ?: 4).coerceIn(1, 30),
                                    steps = listOf(CircuitStep("s1", "Work", (newWork.toIntOrNull() ?: 40).coerceIn(5, 600), (newRest.toIntOrNull() ?: 20).coerceIn(0, 300)))
                                )
                            )
                            newName = ""
                        }
                    },
                    enabled = newName.isNotBlank(),
                    shape = ExpressiveShapes.Pill,
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) { Text("Save circuit") }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecoveryModal(
    history: List<RecoverySessionRecord>,
    onComplete: (RecoverySessionRecord) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = QoreTheme.colors
    var active by remember { mutableStateOf<RecoveryProtocol?>(null) }
    var phaseIdx by remember { mutableIntStateOf(0) }
    var remSec by remember { mutableIntStateOf(0) }
    var startedAt by remember { mutableStateOf(0L) }

    LaunchedEffect(active, phaseIdx) {
        val p = active ?: return@LaunchedEffect
        val phase = p.phases.getOrNull(phaseIdx) ?: run {
            val dur = p.phases.sumOf { it.seconds }
            onComplete(RecoverySessionRecord("rec-${System.currentTimeMillis()}", p.kind, p.name, startedAt, dur))
            active = null
            return@LaunchedEffect
        }
        remSec = phase.seconds
        while (remSec > 0 && active != null) {
            delay(1000L)
            remSec -= 1
        }
        if (active != null) phaseIdx++
    }

    QoreModalBottomSheet(
        onDismissRequest = { active = null; onDismiss() },
        containerColor = colors.surfaceLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val p = active
            if (p != null) {
                val ph = p.phases.getOrNull(phaseIdx)
                val ringColor = when {
                    ph?.isHeat == true -> colors.calorieAccent
                    ph?.isCold == true -> colors.distanceAccent
                    else -> colors.positiveGreen
                }
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(p.name, style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                    Text("${ph?.label.orEmpty()} (${phaseIdx + 1}/${p.phases.size})", style = MaterialTheme.typography.titleMedium, color = ringColor)
                    ExpressiveWavyCircularProgress(
                        progress = if (ph != null && ph.seconds > 0) remSec.toFloat() / ph.seconds.toFloat() else 0f,
                        size = 180.dp,
                        progressColor = ringColor,
                        trackColor = colors.surfaceContainer
                    ) {
                        Text(HealthMath.formatTimer(remSec * 1000L), style = MaterialTheme.typography.displaySmall, color = colors.textPrimary)
                    }
                    Button(onClick = { active = null }, shape = ExpressiveShapes.Pill) { Text("End session") }
                }
            } else {
                Text("Recovery Timers", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                GymProgramsCatalog.recoveryProtocols.forEach { proto ->
                    QoreCard(containerColor = colors.card, shape = RoundedCornerShape(22.dp), contentPadding = 14.dp) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(proto.kind.displayName.uppercase(), style = MaterialTheme.typography.labelSmall, color = colors.accentPrimary)
                                Text(proto.name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                Text(proto.summary, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            }
                            Surface(
                                onClick = { startedAt = System.currentTimeMillis(); phaseIdx = 0; active = proto },
                                shape = ExpressiveShapes.Pill,
                                color = colors.accentPrimary
                            ) {
                                Text("Start", color = colors.onAccentPrimary, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp))
                            }
                        }
                    }
                }
                if (history.isNotEmpty()) {
                    Text("Recent recovery (${history.size})", style = MaterialTheme.typography.titleSmall, color = colors.textSecondary)
                    history.take(5).forEach { r ->
                        Text("${r.title} · ${r.durationSeconds / 60}m", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProWorkoutPrefsModal(
    effortScale: EffortScale,
    deloadPercent: Int,
    voiceCoachEnabled: Boolean,
    restSoundUri: String?,
    onSetEffortScale: (EffortScale) -> Unit,
    onSetDeloadPercent: (Int) -> Unit,
    onSetVoiceCoach: (Boolean) -> Unit,
    onSetRestSoundUri: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = QoreTheme.colors
    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val picked = res.data?.let { IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java) }
        onSetRestSoundUri(picked?.toString())
    }
    QoreModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Workout settings", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            QoreCard(containerColor = colors.card, shape = RoundedCornerShape(22.dp), contentPadding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Effort tracking", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                    Text(
                        "Pick how you rate hard sets: 1 to 10 scale (RPE) or reps left (RIR).",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EffortScale.entries.forEach { sc ->
                            Surface(
                                onClick = { onSetEffortScale(sc) },
                                shape = ExpressiveShapes.Pill,
                                color = if (effortScale == sc) colors.accentPrimary else colors.surfaceContainer,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                    Text(sc.label, style = MaterialTheme.typography.labelLarge, color = if (effortScale == sc) colors.onAccentPrimary else colors.textPrimary)
                                }
                            }
                        }
                    }
                }
            }
            QoreCard(containerColor = colors.card, shape = RoundedCornerShape(22.dp), contentPadding = 16.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Lighter week weights", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                    Text(if (deloadPercent == 0) "Off" else "-$deloadPercent%", style = MaterialTheme.typography.labelLarge, color = colors.accentPrimary)
                }
                Slider(value = deloadPercent.toFloat(), onValueChange = { onSetDeloadPercent((it / 5f).toInt() * 5) }, valueRange = 0f..40f)
                Text("Lowers suggested weights on new workouts for easy recovery weeks.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            }
            QoreCard(containerColor = colors.card, shape = RoundedCornerShape(22.dp), contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = colors.accentPrimary)
                        Column {
                            Text("Voice rest timer", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            Text("Speaks rest start, 10s left, and end.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                    }
                    Switch(checked = voiceCoachEnabled, onCheckedChange = onSetVoiceCoach)
                }
            }
            QoreCard(containerColor = colors.card, shape = RoundedCornerShape(22.dp), contentPadding = 16.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Rest alarm sound", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                        Text(if (restSoundUri == null) "Default alert sound" else "Custom tone selected", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    }
                    TextButton(onClick = {
                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION or RingtoneManager.TYPE_ALARM)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        }
                        ringtonePicker.launch(intent)
                    }) { Text("Choose") }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}
