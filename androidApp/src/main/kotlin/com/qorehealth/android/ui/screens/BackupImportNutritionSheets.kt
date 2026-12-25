package com.qorehealth.android.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.qorehealth.android.data.BackupZipHelper
import com.qorehealth.android.data.DataExportHelper
import com.qorehealth.android.ui.components.QoreCard
import com.qorehealth.android.ui.components.QoreModalBottomSheet
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.FullBackupBundle
import com.qorehealth.core.domain.model.GymSessionRecord
import com.qorehealth.core.domain.model.ImportedWorkoutPreview
import com.qorehealth.core.domain.model.MealSlot
import com.qorehealth.core.domain.model.NutritionFoodLog
import com.qorehealth.core.domain.model.RoutePoint
import com.qorehealth.core.domain.model.SupplementDef
import com.qorehealth.core.domain.model.WorkoutDetail
import com.qorehealth.core.domain.usecase.GymBackupAndImport
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupImportModal(
    workoutDetails: Map<String, WorkoutDetail>,
    onBuildBackup: suspend () -> FullBackupBundle,
    onRestoreZip: (android.net.Uri) -> Unit,
    onImportSessions: (List<GymSessionRecord>) -> Unit,
    onImportGpxRoute: (String, List<RoutePoint>) -> Unit = { _, _ -> },
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = QoreTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var preview by remember { mutableStateOf<ImportedWorkoutPreview?>(null) }

    val zipRestorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onRestoreZip(uri)
    }

    val csvImportPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                preview = GymBackupAndImport.parseWorkoutCsv(text)
            }.onFailure { onShowToast("Couldn't read CSV file.") }
        }
    }

    val gpxImportPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val xml = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val points = GymBackupAndImport.parseGpx(xml)
                if (points.size >= 2) {
                    val trackName = Regex("""<trk>\s*<name>([^<]+)</name>""").find(xml)?.groupValues?.get(1)?.trim()
                        ?.ifBlank { null } ?: "Imported GPX Route"
                    onImportGpxRoute(trackName, points)
                } else {
                    onShowToast("No GPS track points found in GPX file.")
                }
            }.onFailure { onShowToast("Couldn't read GPX file.") }
        }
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Backup & Importers", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            QoreCard(modifier = Modifier.fillMaxWidth(), containerColor = colors.cardTintedLavender, shape = RoundedCornerShape(22.dp), contentPadding = 16.dp) {
                Text("Full ZIP Backup", style = MaterialTheme.typography.titleMedium, color = colors.onCardLavender)
                Text("Exports health records, workouts, places, notes, passes, and local media.", style = MaterialTheme.typography.bodySmall, color = colors.onCardLavender.copy(alpha = 0.8f))
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            scope.launch {
                                val bundle = onBuildBackup()
                                val ok = BackupZipHelper.createAndShareZip(context, bundle)
                                if (!ok) onShowToast("Couldn't share ZIP backup.")
                            }
                        },
                        shape = ExpressiveShapes.Pill,
                        modifier = Modifier.weight(1f)
                    ) { Text("Export ZIP") }
                    Surface(
                        onClick = { zipRestorePicker.launch(arrayOf("application/zip", "application/octet-stream")) },
                        shape = ExpressiveShapes.Pill,
                        color = colors.card,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(modifier = Modifier.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                            Text("Restore ZIP", style = MaterialTheme.typography.labelLarge, color = colors.onCardLavender)
                        }
                    }
                }
            }

            QoreCard(modifier = Modifier.fillMaxWidth(), containerColor = colors.card, shape = RoundedCornerShape(22.dp), contentPadding = 16.dp) {
                Text("Import Workout CSV", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Text("Supports Hevy, Strong, Lyfta, Liftosaur, JEFIT, StrongLifts, FitNotes, and openGym.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { csvImportPicker.launch(arrayOf("text/*", "application/csv")) },
                    shape = ExpressiveShapes.Pill,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Pick CSV file") }

                preview?.let { p ->
                    Spacer(Modifier.height(10.dp))
                    Text("Detected: ${p.sourceFormat}", style = MaterialTheme.typography.labelLarge, color = colors.accentPrimary)
                    val sLabel = if (p.sessionCount == 1) "session" else "sessions"
                    val eLabel = if (p.exerciseCount == 1) "exercise" else "exercises"
                    val setLabel = if (p.totalSets == 1) "set" else "sets"
                    Text("${p.sessionCount} $sLabel · ${p.exerciseCount} $eLabel · ${p.totalSets} $setLabel", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    p.warnings.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.heartAccent) }
                    if (p.sessions.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                onImportSessions(p.sessions)
                                preview = null
                            },
                            shape = ExpressiveShapes.Pill,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Import ${p.sessionCount} ${if (p.sessionCount == 1) "session" else "sessions"}") }
                    }
                }
            }

            val gpsRoutes = workoutDetails.filter { it.value.routePoints.size >= 2 }
            QoreCard(modifier = Modifier.fillMaxWidth(), containerColor = colors.cardTintedSky, shape = RoundedCornerShape(22.dp), contentPadding = 16.dp) {
                Text("GPX Routes", style = MaterialTheme.typography.titleMedium, color = colors.onCardSky)
                Text("Import outdoor GPS tracks or share your latest saved route.", style = MaterialTheme.typography.bodySmall, color = colors.onCardSky.copy(alpha = 0.8f))
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { gpxImportPicker.launch(arrayOf("application/gpx+xml", "text/xml", "application/xml", "*/*")) },
                        shape = ExpressiveShapes.Pill,
                        modifier = Modifier.weight(1f)
                    ) { Text("Import GPX") }
                    if (gpsRoutes.isNotEmpty()) {
                        Surface(
                            onClick = {
                                val latest = gpsRoutes.entries.first()
                                val gpx = GymBackupAndImport.exportGpx("Qore Route ${latest.key}", latest.value.routePoints)
                                DataExportHelper.shareTextFile(context, "qore_route.gpx", "application/gpx+xml", gpx, "Export GPX Route")
                            },
                            shape = ExpressiveShapes.Pill,
                            color = colors.card,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(modifier = Modifier.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                                Text("Share GPX", style = MaterialTheme.typography.labelLarge, color = colors.onCardSky)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NutritionModal(
    logs: List<NutritionFoodLog>,
    waterMl: Int,
    supplements: List<SupplementDef>,
    fastingStartMs: Long?,
    onAddFood: (String, MealSlot, Int, Double, Double, Double) -> Unit,
    onDeleteFood: (String) -> Unit,
    onAddWater: (Int) -> Unit,
    onSaveSupplement: (SupplementDef) -> Unit,
    onToggleSupplement: (SupplementDef) -> Unit,
    onDeleteSupplement: (String) -> Unit,
    onSetFastingStart: (Long?) -> Unit,
    onParseMealText: (String, MealSlot) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = QoreTheme.colors
    var slot by remember { mutableStateOf(MealSlot.LUNCH) }
    var name by remember { mutableStateOf("") }
    var kcalStr by remember { mutableStateOf("") }
    var protStr by remember { mutableStateOf("") }
    var carbStr by remember { mutableStateOf("") }
    var fatStr by remember { mutableStateOf("") }
    var aiPaste by remember { mutableStateOf("") }
    var suppName by remember { mutableStateOf("") }
    var suppDose by remember { mutableStateOf("") }

    val totKcal = logs.sumOf { it.caloriesKcal }
    val totP = logs.sumOf { it.proteinGrams }.toInt()
    val totC = logs.sumOf { it.carbsGrams }.toInt()
    val totF = logs.sumOf { it.fatGrams }.toInt()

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
            Text("Nutrition (Beta)", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            QoreCard(modifier = Modifier.fillMaxWidth(), containerColor = colors.cardTintedMint, shape = RoundedCornerShape(24.dp), contentPadding = 16.dp) {
                Text("$totKcal kcal", style = MaterialTheme.typography.displaySmall, color = colors.onCardMint)
                Text("P ${totP}g · C ${totC}g · F ${totF}g · Water ${waterMl} mL", style = MaterialTheme.typography.bodySmall, color = colors.onCardMint.copy(alpha = 0.85f))
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(250, 500, -250).forEach { ml ->
                        Surface(onClick = { onAddWater(ml) }, shape = ExpressiveShapes.Pill, color = colors.card) {
                            Text("${if (ml > 0) "+" else ""}$ml mL", style = MaterialTheme.typography.labelSmall, color = colors.onCardMint, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                        }
                    }
                }
            }

            // Fasting timer
            QoreCard(modifier = Modifier.fillMaxWidth(), containerColor = colors.card, shape = RoundedCornerShape(20.dp), contentPadding = 14.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    val hrs = fastingStartMs?.let { ((System.currentTimeMillis() - it) / 3_600_000L).coerceAtLeast(0L) }
                    Column {
                        Text("Fasting timer", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                        Text(if (hrs != null) "${hrs}h elapsed" else "Not fasting", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    }
                    Surface(
                        onClick = { onSetFastingStart(if (fastingStartMs == null) System.currentTimeMillis() else null) },
                        shape = ExpressiveShapes.Pill,
                        color = colors.accentPrimary
                    ) {
                        Text(if (fastingStartMs == null) "Start" else "End", color = colors.onAccentPrimary, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                    }
                }
            }

            // AI-paste offline meal parser
            QoreCard(modifier = Modifier.fillMaxWidth(), containerColor = colors.cardTintedLavender, shape = RoundedCornerShape(20.dp), contentPadding = 14.dp) {
                Text("Paste meal breakdown (offline)", style = MaterialTheme.typography.titleSmall, color = colors.onCardLavender)
                OutlinedTextField(value = aiPaste, onValueChange = { aiPaste = it }, placeholder = { Text("Chicken bowl: 540 kcal, 45g protein, 50g carbs, 16g fat") }, minLines = 2, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Button(onClick = { onParseMealText(aiPaste, slot); aiPaste = "" }, enabled = aiPaste.isNotBlank(), shape = ExpressiveShapes.Pill) { Text("Parse & add") }
            }

            // Manual entry
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MealSlot.entries.forEach { s ->
                    Surface(onClick = { slot = s }, shape = ExpressiveShapes.Pill, color = if (slot == s) colors.accentPrimary else colors.surfaceContainer) {
                        Text(s.displayName, style = MaterialTheme.typography.labelSmall, color = if (slot == s) colors.onAccentPrimary else colors.textPrimary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                }
            }
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Food name") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.weight(1f)) { CalcField("kcal", kcalStr) { kcalStr = it } }
                Box(Modifier.weight(1f)) { CalcField("P(g)", protStr) { protStr = it } }
                Box(Modifier.weight(1f)) { CalcField("C(g)", carbStr) { carbStr = it } }
                Box(Modifier.weight(1f)) { CalcField("F(g)", fatStr) { fatStr = it } }
            }
            Button(
                onClick = {
                    val kc = kcalStr.toIntOrNull() ?: 0
                    if (name.isNotBlank() && kc > 0) {
                        onAddFood(name, slot, kc, protStr.toDoubleOrNull() ?: 0.0, carbStr.toDoubleOrNull() ?: 0.0, fatStr.toDoubleOrNull() ?: 0.0)
                        name = ""; kcalStr = ""; protStr = ""; carbStr = ""; fatStr = ""
                    }
                },
                enabled = name.isNotBlank() && (kcalStr.toIntOrNull() ?: 0) > 0,
                shape = ExpressiveShapes.Pill,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Add to ${slot.displayName}") }

            logs.forEach { f ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${f.slot.displayName}: ${f.name} · ${f.caloriesKcal} kcal", style = MaterialTheme.typography.bodySmall, color = colors.textPrimary, modifier = Modifier.weight(1f))
                    IconButton(onClick = { onDeleteFood(f.id) }) { Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = colors.heartAccent) }
                }
            }

            Text("Supplements", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            supplements.forEach { s ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${s.name} · ${s.doseLabel}", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                        Text("Stock left: ${s.stockCount}", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    }
                    Switch(checked = s.takenToday, onCheckedChange = { onToggleSupplement(s) })
                    IconButton(onClick = { onDeleteSupplement(s.id) }) { Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = colors.heartAccent) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = suppName, onValueChange = { suppName = it }, label = { Text("Supplement") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                OutlinedTextField(value = suppDose, onValueChange = { suppDose = it }, label = { Text("Dose") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(0.7f))
            }
            Button(
                onClick = {
                    if (suppName.isNotBlank()) {
                        onSaveSupplement(SupplementDef("supp-${System.currentTimeMillis()}", suppName, suppDose.ifBlank { "1 serving" }, 30, false))
                        suppName = ""; suppDose = ""
                    }
                },
                enabled = suppName.isNotBlank(),
                shape = ExpressiveShapes.Pill,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Add supplement") }
            Spacer(Modifier.height(14.dp))
        }
    }
}
