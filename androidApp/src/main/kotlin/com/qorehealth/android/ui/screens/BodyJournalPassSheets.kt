package com.qorehealth.android.ui.screens

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.qorehealth.android.data.BackupZipHelper
import com.qorehealth.android.ui.FormatUtils
import com.qorehealth.android.ui.components.ExpressiveWavyLinearProgress
import com.qorehealth.android.ui.components.MedalCelebrationDialog
import com.qorehealth.android.ui.components.MedalCoinBadge
import com.qorehealth.android.ui.components.QoreCard
import com.qorehealth.android.ui.components.QoreModalBottomSheet
import com.qorehealth.android.ui.components.ScallopCookieShape
import com.qorehealth.android.ui.components.medalTierFor
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.AwardBadge
import com.qorehealth.core.domain.model.BodyMeasureEntry
import com.qorehealth.core.domain.model.BodyMeasureKey
import com.qorehealth.core.domain.model.ExerciseDef
import com.qorehealth.core.domain.model.GymPassEntry
import com.qorehealth.core.domain.model.GymSessionRecord
import com.qorehealth.core.domain.model.JournalEntry
import com.qorehealth.core.domain.model.PassFormat
import com.qorehealth.core.domain.model.ProgressPhotoEntry
import com.qorehealth.core.domain.model.WeightUnit
import com.qorehealth.core.domain.usecase.BarcodeEncoder
import com.qorehealth.core.domain.usecase.GymAwardsEngine
import com.qorehealth.core.domain.usecase.GymMath
import kotlinx.coroutines.launch
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BodyMeasuresModal(
    entries: List<BodyMeasureEntry>,
    onSave: (BodyMeasureEntry) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = QoreTheme.colors
    var selectedKey by remember { mutableStateOf(BodyMeasureKey.WEIGHT) }
    var valText by remember { mutableStateOf("") }
    var leftText by remember { mutableStateOf("") }
    var rightText by remember { mutableStateOf("") }
    var diasText by remember { mutableStateOf("") }
    var pulseText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }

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
            Text("Body Measurements", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(BodyMeasureKey.entries) { key ->
                    val on = selectedKey == key
                    Surface(
                        onClick = { selectedKey = key },
                        shape = ExpressiveShapes.Pill,
                        color = if (on) colors.accentPrimary else colors.surfaceContainer
                    ) {
                        Text(key.displayName, style = MaterialTheme.typography.labelMedium, color = if (on) colors.onAccentPrimary else colors.textPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                    }
                }
            }
            if (selectedKey.supportsSides) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { CalcField("Left (${selectedKey.unit})", leftText) { leftText = it } }
                    Box(Modifier.weight(1f)) { CalcField("Right (${selectedKey.unit})", rightText) { rightText = it } }
                }
            } else if (selectedKey == BodyMeasureKey.BLOOD_PRESSURE) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { CalcField("Systolic", valText) { valText = it } }
                    Box(Modifier.weight(1f)) { CalcField("Diastolic", diasText) { diasText = it } }
                    Box(Modifier.weight(1f)) { CalcField("Pulse", pulseText) { pulseText = it } }
                }
            } else {
                CalcField("${selectedKey.displayName} (${selectedKey.unit})", valText) { valText = it }
            }
            OutlinedTextField(value = noteText, onValueChange = { noteText = it }, label = { Text("Note (optional)") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
            Button(
                onClick = {
                    val primaryVal = if (selectedKey.supportsSides) {
                        listOfNotNull(leftText.toDoubleOrNull(), rightText.toDoubleOrNull()).average().takeIf { it.isFinite() }
                    } else valText.toDoubleOrNull()
                    if (primaryVal != null && primaryVal > 0.0) {
                        onSave(
                            BodyMeasureEntry(
                                id = "bm-${System.currentTimeMillis()}",
                                dateEpochMs = System.currentTimeMillis(),
                                key = selectedKey,
                                value = primaryVal,
                                leftValue = leftText.toDoubleOrNull(),
                                rightValue = rightText.toDoubleOrNull(),
                                diastolicMmHg = diasText.toDoubleOrNull(),
                                pulseBpm = pulseText.toIntOrNull(),
                                note = noteText
                            )
                        )
                        valText = ""; leftText = ""; rightText = ""; diasText = ""; pulseText = ""; noteText = ""
                    }
                },
                shape = ExpressiveShapes.Pill,
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text("Log ${selectedKey.displayName}") }

            if (entries.isNotEmpty()) {
                Text("Recent logs", style = MaterialTheme.typography.titleSmall, color = colors.textSecondary)
                entries.take(15).forEach { e ->
                    val d = Instant.fromEpochMilliseconds(e.dateEpochMs).toLocalDateTime(TimeZone.currentSystemDefault()).date
                    val valueLabel = when {
                        e.key == BodyMeasureKey.BLOOD_PRESSURE -> "${e.value.toInt()}/${(e.diastolicMmHg ?: 0.0).toInt()} mmHg" + (e.pulseBpm?.let { " · $it bpm" } ?: "")
                        e.leftValue != null && e.rightValue != null -> "L ${GymMath.formatWeight(e.leftValue!!)} / R ${GymMath.formatWeight(e.rightValue!!)} ${e.key.unit}"
                        else -> "${GymMath.formatWeight(e.value)} ${e.key.unit}"
                    }
                    Surface(shape = RoundedCornerShape(18.dp), color = colors.card, modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${e.key.displayName} · $valueLabel", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                Text(FormatUtils.shortDate(d) + if (e.note.isNotBlank()) " · ${e.note}" else "", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            }
                            IconButton(onClick = { onDelete(e.id) }) { Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = colors.heartAccent) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressPhotosModal(
    photos: List<ProgressPhotoEntry>,
    onSave: (ProgressPhotoEntry) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = QoreTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pose by remember { mutableStateOf("Front") }
    var compareMode by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val path = BackupZipHelper.copyMediaToAppStorage(context, uri, "progress")
                if (path != null) {
                    onSave(ProgressPhotoEntry("pp-${System.currentTimeMillis()}", System.currentTimeMillis(), path, pose))
                }
            }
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
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Progress Photos", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                if (photos.size >= 2) {
                    Surface(onClick = { compareMode = !compareMode }, shape = ExpressiveShapes.Pill, color = if (compareMode) colors.accentPrimary else colors.surfaceContainer) {
                        Text(if (compareMode) "Grid" else "Compare", style = MaterialTheme.typography.labelMedium, color = if (compareMode) colors.onAccentPrimary else colors.textPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Front", "Side", "Back").forEach { lbl ->
                    Surface(onClick = { pose = lbl }, shape = ExpressiveShapes.Pill, color = if (pose == lbl) colors.cardTintedLavender else colors.surfaceContainer) {
                        Text(lbl, style = MaterialTheme.typography.labelMedium, color = if (pose == lbl) colors.onCardLavender else colors.textPrimary, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
                    }
                }
            }
            Button(
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                shape = ExpressiveShapes.Pill,
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text("Add local photo ($pose)")
            }

            if (compareMode && photos.size >= 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(photos.last(), photos.first()).forEach { ph ->
                        LocalPhotoCard(ph, null, Modifier.weight(1f))
                    }
                }
            } else {
                photos.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { ph -> LocalPhotoCard(ph, { onDelete(ph.id) }, Modifier.weight(1f)) }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            if (photos.isEmpty()) Text("Photos stay stored privately on your phone.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun LocalPhotoCard(photo: ProgressPhotoEntry, onDelete: (() -> Unit)?, modifier: Modifier = Modifier) {
    val colors = QoreTheme.colors
    val bmp = remember(photo.filePath) { runCatching { BitmapFactory.decodeFile(photo.filePath)?.asImageBitmap() }.getOrNull() }
    val d = Instant.fromEpochMilliseconds(photo.epochMs).toLocalDateTime(TimeZone.currentSystemDefault()).date
    Surface(modifier = modifier, shape = RoundedCornerShape(18.dp), color = colors.card) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(0.8f).background(colors.surfaceContainer)) {
                if (bmp != null) {
                    Image(bitmap = bmp, contentDescription = photo.poseLabel, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete, modifier = Modifier.align(Alignment.TopEnd)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = Color.White)
                    }
                }
            }
            Text("${photo.poseLabel} · ${FormatUtils.shortDate(d)}", style = MaterialTheme.typography.labelSmall, color = colors.textPrimary, modifier = Modifier.padding(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalModal(
    entries: List<JournalEntry>,
    onSave: (JournalEntry) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = QoreTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var tagsText by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var photoPath by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { photoPath = BackupZipHelper.copyMediaToAppStorage(context, uri, "journal") }
    }

    val filtered = remember(entries, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) entries else entries.filter {
            it.title.lowercase().contains(q) || it.body.lowercase().contains(q) || it.tags.any { t -> t.lowercase().contains(q) }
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
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Training Journal", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Headline") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("How did training feel?") }, minLines = 2, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = tagsText, onValueChange = { tagsText = it }, label = { Text("Tags (comma separated)") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, shape = ExpressiveShapes.Pill, color = colors.surfaceContainer) {
                    Text(if (photoPath == null) "Attach photo" else "Photo attached", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary, modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp))
                }
                Button(
                    onClick = {
                        if (title.isNotBlank() || body.isNotBlank()) {
                            onSave(
                                JournalEntry(
                                    id = "jr-${System.currentTimeMillis()}",
                                    epochMs = System.currentTimeMillis(),
                                    title = title.ifBlank { "Training note" },
                                    body = body,
                                    tags = tagsText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                                    photoPath = photoPath
                                )
                            )
                            title = ""; body = ""; tagsText = ""; photoPath = null
                        }
                    },
                    shape = ExpressiveShapes.Pill,
                    modifier = Modifier.weight(1f).height(46.dp)
                ) { Text("Save note") }
            }
            if (entries.size >= 2) {
                OutlinedTextField(value = search, onValueChange = { search = it }, placeholder = { Text("Search notes & tags") }, singleLine = true, shape = ExpressiveShapes.Pill, modifier = Modifier.fillMaxWidth())
            }
            filtered.forEach { e ->
                val d = Instant.fromEpochMilliseconds(e.epochMs).toLocalDateTime(TimeZone.currentSystemDefault()).date
                QoreCard(containerColor = colors.card, shape = RoundedCornerShape(20.dp), contentPadding = 14.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(e.title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            Text(FormatUtils.shortDate(d), style = MaterialTheme.typography.labelSmall, color = colors.accentPrimary)
                            if (e.body.isNotBlank()) Text(e.body, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, modifier = Modifier.padding(top = 4.dp))
                            if (e.tags.isNotEmpty()) Text(e.tags.joinToString(" · ") { "#$it" }, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary, modifier = Modifier.padding(top = 4.dp))
                        }
                        IconButton(onClick = { onDelete(e.id) }) { Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = colors.heartAccent) }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GymPassModal(
    passes: List<GymPassEntry>,
    onSave: (GymPassEntry) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = QoreTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var member by remember { mutableStateOf("") }
    var fmt by remember { mutableStateOf(PassFormat.QR) }
    var fullscreenPass by remember { mutableStateOf<GymPassEntry?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && name.isNotBlank()) {
            scope.launch {
                val p = BackupZipHelper.copyMediaToAppStorage(context, uri, "passes")
                if (p != null) {
                    onSave(GymPassEntry("pass-${System.currentTimeMillis()}", name.trim(), "", PassFormat.PHOTO, member.trim(), p))
                    name = ""; member = ""
                }
            }
        }
    }

    fullscreenPass?.let { pass ->
        val act = context as? Activity
        DisposableEffect(Unit) {
            val lp = act?.window?.attributes
            val prev = lp?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            if (lp != null) { lp.screenBrightness = 1f; act.window.attributes = lp }
            onDispose {
                if (lp != null) { lp.screenBrightness = prev; act.window.attributes = lp }
            }
        }
        QoreModalBottomSheet(onDismissRequest = { fullscreenPass = null }, containerColor = Color.White) {
            Column(modifier = Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(pass.name, style = MaterialTheme.typography.headlineSmall, color = Color.Black)
                BarcodeCanvasView(pass, Modifier.fillMaxWidth().height(220.dp))
                if (pass.code.isNotBlank()) Text(pass.code, style = MaterialTheme.typography.titleMedium, color = Color.Black)
                if (pass.memberNumber.isNotBlank()) Text("Member: ${pass.memberNumber}", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                Button(onClick = { fullscreenPass = null }, shape = ExpressiveShapes.Pill) { Text("Done") }
            }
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
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Gym Pass Wallet", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            passes.forEach { p ->
                Surface(onClick = { fullscreenPass = p }, shape = RoundedCornerShape(20.dp), color = colors.cardTintedLavender, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.titleMedium, color = colors.onCardLavender)
                            Text("${p.format.displayName}" + (if (p.memberNumber.isNotBlank()) " · #${p.memberNumber}" else ""), style = MaterialTheme.typography.bodySmall, color = colors.onCardLavender.copy(alpha = 0.78f))
                        }
                        IconButton(onClick = { onDelete(p.id) }) { Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = colors.heartAccent) }
                    }
                }
            }
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Gym name") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PassFormat.entries.forEach { f ->
                    val chipLabel = when (f) {
                        PassFormat.QR -> "QR"
                        PassFormat.CODE128 -> "Code 128"
                        PassFormat.CODE39 -> "Code 39"
                        PassFormat.PHOTO -> "Photo"
                    }
                    Surface(onClick = { fmt = f }, shape = ExpressiveShapes.Pill, color = if (fmt == f) colors.accentPrimary else colors.surfaceContainer) {
                        Text(chipLabel, style = MaterialTheme.typography.labelSmall, color = if (fmt == f) colors.onAccentPrimary else colors.textPrimary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                    }
                }
            }
            if (fmt != PassFormat.PHOTO) {
                OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Barcode / QR value") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
            }
            OutlinedTextField(value = member, onValueChange = { member = it }, label = { Text("Member number (optional)") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
            Button(
                onClick = {
                    if (fmt == PassFormat.PHOTO) {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    } else if (name.isNotBlank() && code.isNotBlank()) {
                        onSave(GymPassEntry("pass-${System.currentTimeMillis()}", name.trim(), code.trim(), fmt, member.trim()))
                        name = ""; code = ""; member = ""
                    }
                },
                enabled = name.isNotBlank() && (fmt == PassFormat.PHOTO || code.isNotBlank()),
                shape = ExpressiveShapes.Pill,
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text(if (fmt == PassFormat.PHOTO) "Pick pass photo" else "Save pass") }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun BarcodeCanvasView(pass: GymPassEntry, modifier: Modifier = Modifier) {
    if (pass.format == PassFormat.PHOTO && pass.photoPath != null) {
        val bmp = remember(pass.photoPath) { runCatching { BitmapFactory.decodeFile(pass.photoPath)?.asImageBitmap() }.getOrNull() }
        if (bmp != null) Image(bitmap = bmp, contentDescription = pass.name, contentScale = ContentScale.Fit, modifier = modifier)
        return
    }
    if (pass.format == PassFormat.QR) {
        val matrix = remember(pass.code) { BarcodeEncoder.encodeQrMatrix(pass.code) }
        if (matrix != null) {
            Canvas(modifier = modifier.aspectRatio(1f).background(Color.White).padding(12.dp)) {
                val n = matrix.size
                val cell = minOf(size.width, size.height) / n
                for (r in 0 until n) for (c in 0 until n) {
                    if (matrix[r][c]) drawRect(Color.Black, Offset(c * cell, r * cell), Size(cell + 0.5f, cell + 0.5f))
                }
            }
            return
        }
    }
    val modules = remember(pass.code, pass.format) {
        if (pass.format == PassFormat.CODE39) BarcodeEncoder.encodeCode39(pass.code)
        else BarcodeEncoder.encodeCode128B(pass.code)
    }
    Canvas(modifier = modifier.background(Color.White).padding(horizontal = 16.dp, vertical = 24.dp)) {
        val mw = size.width / modules.size.coerceAtLeast(1)
        modules.forEachIndexed { idx, isBar ->
            if (isBar) drawRect(Color.Black, Offset(idx * mw, 0f), Size(mw + 0.4f, size.height))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AwardsRecapModal(
    todayDate: LocalDate,
    unit: WeightUnit,
    gymSessions: List<GymSessionRecord>,
    exercises: List<ExerciseDef>,
    streakDays: Int,
    bodyCount: Int,
    recoveryCount: Int,
    journalCount: Int,
    onDismiss: () -> Unit
) {
    val colors = QoreTheme.colors
    val context = LocalContext.current
    val level = remember(gymSessions, streakDays) {
        GymAwardsEngine.computeLevel(gymSessions.size, gymSessions.sumOf { it.totalSets }, gymSessions.sumOf { it.prCount }, streakDays)
    }
    val awards = remember(gymSessions, streakDays, bodyCount, recoveryCount, journalCount) {
        GymAwardsEngine.computeAwards(gymSessions, streakDays, bodyCount, recoveryCount, journalCount)
    }
    val recap = remember(gymSessions, todayDate) { GymAwardsEngine.computeMonthlyRecap(gymSessions, todayDate) }
    val cmp = remember(gymSessions) { GymAwardsEngine.compareLatestTwoSessions(gymSessions) }
    val topEx = remember(gymSessions, exercises) {
        val counts = mutableMapOf<String, Int>()
        gymSessions.forEach { s -> s.entries.forEach { e -> counts[e.exerciseId] = (counts[e.exerciseId] ?: 0) + 1 } }
        val topId = counts.maxByOrNull { it.value }?.key
        exercises.firstOrNull { it.id == topId }
    }
    val repPrs = remember(topEx?.id, gymSessions) {
        topEx?.let { GymAwardsEngine.computeRepRangePrs(it.id, gymSessions) }.orEmpty()
    }
    var inspectedMedal by remember { mutableStateOf<AwardBadge?>(null) }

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
            Text("Awards & Monthly Recap", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            QoreCard(containerColor = colors.heroCardBg, shape = RoundedCornerShape(26.dp), contentPadding = 18.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("LEVEL ${level.level}", style = MaterialTheme.typography.labelSmall, color = colors.heroCardSubtle)
                        Text("${level.totalXp} XP", style = MaterialTheme.typography.headlineMedium, color = colors.heroCardText)
                    }
                    Box(modifier = Modifier.size(52.dp).clip(ScallopCookieShape(lobes = 9, depthFraction = 0.09f)).background(colors.accentPrimary), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = colors.onAccentPrimary)
                    }
                }
                Spacer(Modifier.height(10.dp))
                ExpressiveWavyLinearProgress(progress = level.xpIntoLevel.toFloat() / level.xpForNextLevel.toFloat())
                Text("${level.xpIntoLevel} / ${level.xpForNextLevel} XP to Level ${level.level + 1}", style = MaterialTheme.typography.labelSmall, color = colors.heroCardSubtle, modifier = Modifier.padding(top = 4.dp))
            }

            QoreCard(containerColor = colors.cardTintedMint, shape = RoundedCornerShape(24.dp), contentPadding = 16.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(recap.monthLabel.uppercase(), style = MaterialTheme.typography.labelSmall, color = colors.onCardMint.copy(alpha = 0.72f))
                        val sLabel = if (recap.sessions == 1) "session" else "sessions"
                        val setLabel = if (recap.totalSets == 1) "set" else "sets"
                        val prLabel = if (recap.prCount == 1) "PR" else "PRs"
                        Text("${recap.sessions} $sLabel · ${GymMath.formatVolumeShort(recap.totalVolumeKg, unit)}", style = MaterialTheme.typography.titleMedium, color = colors.onCardMint)
                        Text("${recap.totalSets} $setLabel · ${recap.prCount} $prLabel · Best ${recap.longestStreakDays}d streak", style = MaterialTheme.typography.bodySmall, color = colors.onCardMint.copy(alpha = 0.8f))
                    }
                    IconButton(onClick = { shareRecapCardPng(context, recap.monthLabel, recap.sessions, GymMath.formatVolumeShort(recap.totalVolumeKg, unit), recap.totalSets, recap.prCount) }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share recap card", tint = colors.onCardMint)
                    }
                }
            }

            cmp?.let { c ->
                QoreCard(containerColor = colors.card, shape = RoundedCornerShape(22.dp), contentPadding = 14.dp) {
                    Text("Latest vs previous session", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                    Text("${c.currentTitle} vs ${c.previousTitle}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    Text(
                        "Volume ${if (c.volumeDeltaKg >= 0) "+" else ""}${GymMath.formatVolumeShort(c.volumeDeltaKg, unit)} · Sets ${if (c.setsDelta >= 0) "+" else ""}${c.setsDelta}",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (c.volumeDeltaKg >= 0) colors.positiveGreen else colors.heartAccent
                    )
                }
            }

            if (topEx != null && repPrs.isNotEmpty()) {
                QoreCard(containerColor = colors.card, shape = RoundedCornerShape(22.dp), contentPadding = 14.dp) {
                    Text("Rep-range PRs · ${topEx.name}", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        repPrs.forEach { pr ->
                            Surface(shape = ExpressiveShapes.Pill, color = colors.cardTintedLavender) {
                                Text("${pr.label}: ${GymMath.formatWeightWithUnit(pr.weightKg, unit)}", style = MaterialTheme.typography.labelSmall, color = colors.onCardLavender, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    }
                }
            }

            Text("Medals (${awards.count { it.unlocked }} / ${awards.size})", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Text("Tap any medal to inspect in 3D", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                awards.chunked(3).forEach { rowBadges ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowBadges.forEach { badge ->
                            val tier = remember(badge.id) { medalTierFor(badge) }
                            Surface(
                                onClick = { inspectedMedal = badge },
                                shape = RoundedCornerShape(20.dp),
                                color = if (badge.unlocked) tier.mid.copy(alpha = 0.16f) else colors.surfaceContainer,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    MedalCoinBadge(badge = badge, size = 48.dp)
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        badge.title,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (badge.unlocked) colors.textPrimary else colors.textSecondary,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2
                                    )
                                    Text(
                                        if (badge.unlocked) tier.label else "${badge.current}/${badge.target}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (badge.unlocked) tier.mid else colors.textSecondary
                                    )
                                }
                            }
                        }
                        repeat(3 - rowBadges.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }

    inspectedMedal?.let { medal ->
        MedalCelebrationDialog(
            badge = medal,
            isNewUnlock = false,
            onDismiss = { inspectedMedal = null }
        )
    }
}

private fun shareRecapCardPng(context: android.content.Context, month: String, sessions: Int, volText: String, sets: Int, prs: Int) {
    runCatching {
        val w = 1080; val h = 1080
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = AndroidCanvas(bmp)
        c.drawColor(android.graphics.Color.parseColor("#141028"))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = android.graphics.Color.parseColor("#B49CFF")
        p.textSize = 52f
        c.drawText("QORE HEALTH", 90f, 160f, p)
        p.color = android.graphics.Color.WHITE
        p.textSize = 96f
        p.isFakeBoldText = true
        c.drawText(month, 90f, 300f, p)
        p.textSize = 72f
        c.drawText("$sessions sessions", 90f, 470f, p)
        c.drawText("$volText lifted", 90f, 590f, p)
        c.drawText("$sets working sets", 90f, 710f, p)
        c.drawText("$prs personal records", 90f, 830f, p)
        p.color = android.graphics.Color.parseColor("#B9AEE0")
        p.textSize = 40f
        p.isFakeBoldText = false
        c.drawText("Track. Understand. Improve.", 90f, 960f, p)

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val f = File(dir, "qore_monthly_recap.png")
        FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Recap Card").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
