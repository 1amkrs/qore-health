package com.qorehealth.android.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.qorehealth.android.ui.components.ExerciseArtCanvas
import com.qorehealth.android.ui.components.LiveWorkoutHeartRateCard
import com.qorehealth.android.ui.components.exerciseEquipmentIcon
import com.qorehealth.android.ui.components.ExpressiveWavyLinearProgress
import com.qorehealth.android.ui.components.QoreModalBottomSheet
import com.qorehealth.android.ui.components.QoreMotion
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.EffortScale
import com.qorehealth.core.domain.model.EquipmentType
import com.qorehealth.core.domain.model.ExerciseDef
import com.qorehealth.core.domain.model.ExerciseNoteMedia
import com.qorehealth.core.domain.model.GymSessionRecord
import com.qorehealth.core.domain.model.LiveGymSessionState
import com.qorehealth.core.domain.model.SetType
import com.qorehealth.core.domain.model.WeightUnit
import com.qorehealth.core.domain.model.WorkoutLiveHeartRate
import com.qorehealth.core.domain.model.WorkoutSetLog
import com.qorehealth.core.domain.usecase.GymCalculators
import com.qorehealth.core.domain.usecase.GymMath
import com.qorehealth.core.domain.usecase.HealthMath

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GymSessionScreen(
    state: LiveGymSessionState,
    weightUnit: WeightUnit,
    liveHr: WorkoutLiveHeartRate = WorkoutLiveHeartRate(),
    userAgeYears: Int = 28,
    effortScale: EffortScale = EffortScale.RPE,
    noteMediaMap: Map<String, ExerciseNoteMedia> = emptyMap(),
    allExercises: List<ExerciseDef>,
    history: List<GymSessionRecord>,
    onMinimize: () -> Unit,
    onTogglePause: () -> Unit,
    onRetryHr: () -> Unit = {},
    onConnectDevice: () -> Unit = {},
    onSelectExercise: (Int) -> Unit,
    onAddExercise: (ExerciseDef) -> Unit,
    onSwapExercise: (Int, ExerciseDef) -> Unit,
    onRemoveExercise: (Int) -> Unit,
    onToggleSuperset: (Int) -> Unit,
    onAddSet: (Int) -> Unit,
    onRemoveSet: (Int, Int) -> Unit,
    onUpdateSet: (exerciseIdx: Int, setIdx: Int, reps: Int?, weightKg: Double?, type: SetType?, rpe: Float?, clearRpe: Boolean) -> Unit,
    onToggleSetComplete: (exerciseIdx: Int, setIdx: Int, priorBest1RmKg: Double?) -> Unit,
    onAdjustRest: (Int) -> Unit,
    onSetRestPreset: (Int) -> Unit,
    onSkipRest: () -> Unit,
    onFinish: (notes: String) -> Unit,
    onDiscard: () -> Unit
) {
    val colors = QoreTheme.colors
    var showAddExerciseSheet by remember { mutableStateOf(false) }
    var swapTargetIndex by remember { mutableStateOf<Int?>(null) }
    var pendingRemoveExerciseIdx by remember { mutableStateOf<Int?>(null) }
    var showPlateCalcForKg by remember { mutableStateOf<Double?>(null) }
    var editNumericTarget by remember { mutableStateOf<Triple<Int, Int, Boolean>?>(null) } // exIdx, setIdx, isWeight
    var showFinishDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }

    val sessionVolume = remember(state.entries) { GymMath.sessionVolumeKg(state.entries) }
    val completedSets = remember(state.entries) { GymMath.completedWorkingSets(state.entries) }
    val anyCompletedSet = remember(state.entries) { state.entries.any { e -> e.sets.any { it.completed } } }
    val activeEntry = state.entries.getOrNull(state.activeExerciseIndex)
    val activeEquipment = remember(activeEntry?.exerciseId, allExercises) {
        activeEntry?.let { entry -> allExercises.firstOrNull { it.id == entry.exerciseId }?.equipment }
    }
    val supportsPlateCalc = activeEquipment == EquipmentType.BARBELL || activeEquipment == EquipmentType.MACHINE
    val activeStats = remember(activeEntry?.exerciseId, history, weightUnit) {
        activeEntry?.let { GymMath.computeExerciseStats(it.exerciseId, history, weightUnit) }
    }
    val progression = remember(activeEntry?.exerciseId, history, weightUnit) {
        activeEntry?.let { GymMath.suggestNextProgression(it.exerciseId, history, weightUnit) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .navigationBarsPadding()
    ) {
        // Top live header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = onMinimize) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Minimize session", tint = colors.textPrimary)
                }
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (state.isPaused) colors.cautionAmber else colors.positiveGreen)
                        )
                        Text(
                            text = if (state.isPaused) "PAUSED" else state.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = "${HealthMath.formatTimer(state.elapsedMs)} · ${GymMath.formatVolumeShort(sessionVolume, weightUnit)} · ${GymMath.formatSetCount(completedSets)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.textSecondary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    onClick = onTogglePause,
                    shape = CircleShape,
                    color = colors.surfaceContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (state.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = if (state.isPaused) "Resume" else "Pause",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Surface(
                    onClick = { showFinishDialog = true },
                    shape = ExpressiveShapes.Pill,
                    color = colors.accentPrimary
                ) {
                    Text(
                        "Finish",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onAccentPrimary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                    )
                }
            }
        }

        // Exercise strip (with superset badges)
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(state.entries) { idx, entry ->
                val selected = idx == state.activeExerciseIndex
                val done = entry.sets.isNotEmpty() && entry.sets.all { it.completed }
                Surface(
                    onClick = { onSelectExercise(idx) },
                    shape = ExpressiveShapes.Pill,
                    color = when {
                        selected -> colors.accentPrimary
                        done -> colors.cardTintedMint
                        else -> colors.surfaceContainer
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (entry.supersetGroupId != null) {
                            Text(
                                text = "SS${entry.supersetGroupId}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) colors.onAccentPrimary else colors.accentPrimary
                            )
                        } else if (done && !selected) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.onCardMint, modifier = Modifier.size(14.dp))
                        }
                        Text(
                            text = "${idx + 1}. ${entry.exerciseName.split(" ").take(2).joinToString(" ")}",
                            style = MaterialTheme.typography.labelMedium,
                            color = when {
                                selected -> colors.onAccentPrimary
                                done -> colors.onCardMint
                                else -> colors.textPrimary
                            },
                            maxLines = 1
                        )
                    }
                }
            }
            item {
                Surface(
                    onClick = { showAddExerciseSheet = true },
                    shape = ExpressiveShapes.Pill,
                    color = colors.cardTintedLavender
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.onCardLavender, modifier = Modifier.size(15.dp))
                        Text("Exercise", style = MaterialTheme.typography.labelMedium, color = colors.onCardLavender)
                    }
                }
            }
        }

        // Compact live heart rate strip (always visible during strength training)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            LiveWorkoutHeartRateCard(
                liveHr = liveHr,
                isRunning = !state.isPaused,
                userAgeYears = userAgeYears,
                onRetryHr = onRetryHr,
                onConnectDevice = onConnectDevice,
                compact = true
            )
        }

        // Rest timer card (background-alarm backed, accurate after lock/unlock)
        AnimatedVisibility(visible = state.restRunning) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(26.dp),
                color = colors.heroCardBg
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Timer, contentDescription = null, tint = colors.accentPrimary, modifier = Modifier.size(20.dp))
                            Text("REST", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = colors.heroCardSubtle)
                        }
                        Text(
                            text = HealthMath.formatTimer(state.restRemainingSeconds * 1000L),
                            style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                            color = colors.heroCardText
                        )
                        TextButton(onClick = onSkipRest) {
                            Text("Skip", color = colors.accentPrimary)
                        }
                    }

                    val prog = if (state.restTotalSeconds > 0) {
                        state.restRemainingSeconds.toFloat() / state.restTotalSeconds.toFloat()
                    } else 0f
                    ExpressiveWavyLinearProgress(
                        progress = prog,
                        height = 12.dp,
                        trackColor = colors.accentPrimary.copy(alpha = 0.16f),
                        progressColor = colors.accentPrimary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = { onAdjustRest(-15) },
                            shape = ExpressiveShapes.Pill,
                            color = colors.card.copy(alpha = 0.65f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(modifier = Modifier.padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                                Text("-15s", style = MaterialTheme.typography.labelMedium, color = colors.heroCardText)
                            }
                        }
                        Surface(
                            onClick = { onAdjustRest(15) },
                            shape = ExpressiveShapes.Pill,
                            color = colors.card.copy(alpha = 0.65f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(modifier = Modifier.padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                                Text("+15s", style = MaterialTheme.typography.labelMedium, color = colors.heroCardText)
                            }
                        }
                        listOf(60, 90, 120, 180).forEach { preset ->
                            Surface(
                                onClick = { onSetRestPreset(preset) },
                                shape = ExpressiveShapes.Pill,
                                color = colors.card.copy(alpha = 0.45f)
                            ) {
                                Text(
                                    "${preset}s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.heroCardText,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (activeEntry == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("No exercises yet", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                    Text("Add your first exercise to start logging sets.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                    Button(
                        onClick = { showAddExerciseSheet = true },
                        shape = ExpressiveShapes.Pill,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add exercise")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Active exercise header card
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp),
                        color = colors.card
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Surface(shape = ExpressiveShapes.Pill, color = colors.cardTintedLavender) {
                                            Text(
                                                text = activeEntry.primaryMuscle.displayName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.onCardLavender,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                        if (state.activeExerciseIndex > 0) {
                                            val linked = activeEntry.supersetGroupId != null &&
                                                activeEntry.supersetGroupId == state.entries.getOrNull(state.activeExerciseIndex - 1)?.supersetGroupId
                                            Surface(
                                                onClick = { onToggleSuperset(state.activeExerciseIndex) },
                                                shape = ExpressiveShapes.Pill,
                                                color = if (linked) colors.accentPrimary else colors.surfaceContainer
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.Link,
                                                        contentDescription = null,
                                                        tint = if (linked) colors.onAccentPrimary else colors.textSecondary,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                    Text(
                                                        if (linked) "Superset" else "Pair",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (linked) colors.onAccentPrimary else colors.textPrimary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = activeEntry.exerciseName,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = colors.textPrimary
                                    )
                                }
                                Row {
                                    if (supportsPlateCalc) {
                                        IconButton(onClick = {
                                            val refKg = activeEntry.sets.firstOrNull { !it.completed }?.weightKg
                                                ?: activeEntry.sets.lastOrNull()?.weightKg ?: 60.0
                                            showPlateCalcForKg = refKg
                                        }) {
                                            Icon(Icons.Rounded.Calculate, contentDescription = "Plate calculator", tint = colors.accentPrimary)
                                        }
                                    }
                                    IconButton(onClick = { swapTargetIndex = state.activeExerciseIndex }) {
                                        Icon(Icons.Rounded.SwapHoriz, contentDescription = "Swap exercise", tint = colors.accentPrimary)
                                    }
                                    IconButton(onClick = {
                                        val hasCompleted = activeEntry.sets.any { it.completed }
                                        if (hasCompleted) {
                                            pendingRemoveExerciseIdx = state.activeExerciseIndex
                                        } else {
                                            onRemoveExercise(state.activeExerciseIndex)
                                        }
                                    }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove exercise", tint = colors.textSecondary)
                                    }
                                }
                            }

                            val lastText = activeStats?.lastPerformedSummary
                            if (lastText != null) {
                                Text(
                                    text = "Last: $lastText",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = colors.textSecondary
                                )
                            }
                            noteMediaMap[activeEntry.exerciseId]?.note?.takeIf { it.isNotBlank() }?.let { note ->
                                Text(
                                    text = note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.accentPrimary
                                )
                            }
                            noteMediaMap[activeEntry.exerciseId]?.takeIf { !it.mediaPath.isNullOrBlank() }?.let { media ->
                                AttachedFormMediaPreview(noteMedia = media)
                            }
                            ExerciseArtCanvas(
                                exerciseName = activeEntry.exerciseName,
                                contentPadding = 12.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(156.dp)
                            )
                            progression?.let { hint ->
                                Surface(shape = RoundedCornerShape(14.dp), color = colors.cardTintedMint) {
                                    Text(
                                        text = "Next target: ${hint.headline}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.onCardMint,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Set rows
                itemsIndexed(activeEntry.sets) { setIdx, setLog ->
                    SetLoggerRow(
                        setLog = setLog,
                        unit = weightUnit,
                        effortScale = effortScale,
                        canRemove = activeEntry.sets.size > 1,
                        onCycleType = {
                            val types = SetType.entries
                            val next = types[(types.indexOf(setLog.type) + 1) % types.size]
                            onUpdateSet(state.activeExerciseIndex, setIdx, null, null, next, null, false)
                        },
                        onCycleRpe = {
                            val options = listOf<Float?>(null, 6f, 7f, 7.5f, 8f, 8.5f, 9f, 9.5f, 10f)
                            val nextIdx = (options.indexOf(setLog.rpe) + 1) % options.size
                            val nextRpe = options[nextIdx]
                            onUpdateSet(state.activeExerciseIndex, setIdx, null, null, null, nextRpe, nextRpe == null)
                        },
                        onAdjustReps = { delta ->
                            onUpdateSet(state.activeExerciseIndex, setIdx, (setLog.reps + delta).coerceAtLeast(0), null, null, null, false)
                        },
                        onAdjustWeightDisplay = { deltaDisplay ->
                            val curDisplay = GymMath.kgToDisplay(setLog.weightKg, weightUnit)
                            val nextDisplay = (curDisplay + deltaDisplay).coerceAtLeast(0.0)
                            val nextKg = GymMath.displayToKg(nextDisplay, weightUnit)
                            onUpdateSet(state.activeExerciseIndex, setIdx, null, nextKg, null, null, false)
                        },
                        onTapReps = { editNumericTarget = Triple(state.activeExerciseIndex, setIdx, false) },
                        onTapWeight = { editNumericTarget = Triple(state.activeExerciseIndex, setIdx, true) },
                        onToggleComplete = {
                            onToggleSetComplete(state.activeExerciseIndex, setIdx, activeStats?.bestEstimated1RmKg)
                        },
                        onRemove = { onRemoveSet(state.activeExerciseIndex, setIdx) }
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            onClick = { onAddSet(state.activeExerciseIndex) },
                            shape = ExpressiveShapes.Pill,
                            color = colors.surfaceContainer,
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 13.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add set", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                            }
                        }
                        TextButton(onClick = { showDiscardDialog = true }) {
                            Text("Discard", color = colors.heartAccent)
                        }
                    }
                }
            }
        }
    }

    // Tap-to-type numeric dialog (direct weight or reps entry!)
    editNumericTarget?.let { (exIdx, setIdx, isWeight) ->
        val setLog = state.entries.getOrNull(exIdx)?.sets?.getOrNull(setIdx)
        if (setLog != null) {
            var input by remember(exIdx, setIdx, isWeight) {
                mutableStateOf(
                    if (isWeight) {
                        GymMath.formatWeightValueForUnit(setLog.weightKg, weightUnit)
                    } else {
                        setLog.reps.toString()
                    }
                )
            }
            AlertDialog(
                onDismissRequest = { editNumericTarget = null },
                containerColor = colors.surfaceLow,
                title = {
                    Text(if (isWeight) "Weight (${weightUnit.label})" else "Reps", color = colors.textPrimary)
                },
                text = {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it.filter { c -> c.isDigit() || (isWeight && c == '.') } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (isWeight) KeyboardType.Decimal else KeyboardType.Number
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            if (isWeight) {
                                val parsed = input.toDoubleOrNull()
                                if (parsed != null && parsed >= 0.0) {
                                    onUpdateSet(exIdx, setIdx, null, GymMath.displayToKg(parsed, weightUnit), null, null, false)
                                }
                            } else {
                                val parsed = input.toIntOrNull()
                                if (parsed != null && parsed >= 0) {
                                    onUpdateSet(exIdx, setIdx, parsed, null, null, null, false)
                                }
                            }
                            editNumericTarget = null
                        }
                    ) { Text("Set", color = colors.accentPrimary) }
                },
                dismissButton = {
                    TextButton(onClick = { editNumericTarget = null }) { Text("Cancel", color = colors.textPrimary) }
                }
            )
        }
    }

    // Visual Barbell Plate Calculator sheet
    showPlateCalcForKg?.let { startKg ->
        PlateCalculatorModal(
            initialWeightKg = startKg,
            unit = weightUnit,
            onDismiss = { showPlateCalcForKg = null }
        )
    }

    if (showAddExerciseSheet) {
        ExercisePickerModal(
            title = "Add exercise",
            exercises = allExercises,
            onPick = {
                onAddExercise(it)
                showAddExerciseSheet = false
            },
            onDismiss = { showAddExerciseSheet = false }
        )
    }

    swapTargetIndex?.let { idx ->
        val targetMuscle = state.entries.getOrNull(idx)?.primaryMuscle
        val prioritized = remember(targetMuscle, allExercises) {
            if (targetMuscle == null) allExercises
            else allExercises.sortedByDescending { it.primaryMuscle == targetMuscle }
        }
        ExercisePickerModal(
            title = if (targetMuscle != null) "Swap (${targetMuscle.displayName})" else "Swap exercise",
            exercises = prioritized,
            onPick = {
                onSwapExercise(idx, it)
                swapTargetIndex = null
            },
            onDismiss = { swapTargetIndex = null }
        )
    }

    if (showFinishDialog) {
        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
            containerColor = colors.surfaceLow,
            title = { Text(if (anyCompletedSet) "Finish session?" else "No completed sets yet", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (anyCompletedSet) {
                            "${GymMath.formatWorkingSetCount(completedSets)} · ${GymMath.formatVolumeShort(sessionVolume, weightUnit)} total volume"
                        } else {
                            "Check off at least one set before saving, or discard this session."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    if (anyCompletedSet) {
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Session notes (optional)") },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                if (anyCompletedSet) {
                    TextButton(
                        onClick = {
                            if (!submitted) {
                                submitted = true
                                showFinishDialog = false
                                onFinish(notes)
                            }
                        },
                        enabled = !submitted
                    ) {
                        Text("Save session", color = colors.accentPrimary)
                    }
                } else {
                    TextButton(
                        onClick = {
                            showFinishDialog = false
                            onDiscard()
                        }
                    ) {
                        Text("Discard", color = colors.heartAccent)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showFinishDialog = false }) {
                    Text("Keep training", color = colors.textPrimary)
                }
            }
        )
    }

    pendingRemoveExerciseIdx?.let { idx ->
        val exName = state.entries.getOrNull(idx)?.exerciseName ?: "this exercise"
        AlertDialog(
            onDismissRequest = { pendingRemoveExerciseIdx = null },
            containerColor = colors.surfaceLow,
            title = { Text("Remove exercise?", color = colors.textPrimary) },
            text = { Text("Removes \"$exName\" and its completed sets from this session.", color = colors.textSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemoveExercise(idx)
                        pendingRemoveExerciseIdx = null
                    }
                ) { Text("Remove", color = colors.heartAccent) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoveExerciseIdx = null }) { Text("Cancel", color = colors.textPrimary) }
            }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = colors.surfaceLow,
            title = { Text("Discard session?", color = colors.textPrimary) },
            text = { Text("Logged sets in this session will not be saved.", color = colors.textSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onDiscard()
                    }
                ) {
                    Text("Discard", color = colors.heartAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Keep", color = colors.textPrimary)
                }
            }
        )
    }
}

@Composable
private fun SetLoggerRow(
    setLog: WorkoutSetLog,
    unit: WeightUnit,
    effortScale: EffortScale = EffortScale.RPE,
    canRemove: Boolean,
    onCycleType: () -> Unit,
    onCycleRpe: () -> Unit,
    onAdjustReps: (Int) -> Unit,
    onAdjustWeightDisplay: (Double) -> Unit,
    onTapReps: () -> Unit,
    onTapWeight: () -> Unit,
    onToggleComplete: () -> Unit,
    onRemove: () -> Unit
) {
    val colors = QoreTheme.colors
    val rowBg by animateColorAsState(
        targetValue = if (setLog.completed) colors.cardTintedMint else colors.card,
        animationSpec = QoreMotion.effectsDefault(180),
        label = "setRowBg"
    )
    val fg = if (setLog.completed) colors.onCardMint else colors.textPrimary

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = rowBg
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "#${setLog.setNumber}",
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        color = fg
                    )
                    val (typeBg, typeFg) = when (setLog.type) {
                        SetType.WARMUP -> colors.cardTintedAmber to colors.onCardAmber
                        SetType.DROP -> colors.cardTintedSky to colors.onCardSky
                        SetType.FAILURE -> colors.cardTintedRose to colors.onCardRose
                        SetType.REST_PAUSE, SetType.CLUSTER -> colors.cardTintedLavender to colors.onCardLavender
                        SetType.WORKING -> colors.surfaceContainer to colors.textPrimary
                    }
                    Surface(
                        onClick = onCycleType,
                        shape = ExpressiveShapes.Pill,
                        color = typeBg
                    ) {
                        Text(
                            text = setLog.type.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = typeFg,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        onClick = onCycleRpe,
                        shape = ExpressiveShapes.Pill,
                        color = if (setLog.rpe != null) colors.cardTintedSky else colors.surfaceContainer.copy(alpha = 0.6f)
                    ) {
                        Text(
                            text = setLog.rpe?.let { rpe ->
                                if (effortScale == EffortScale.RIR) {
                                    val rir = GymCalculators.rpeToRir(rpe)
                                    "RIR ${if (rir % 1f == 0f) rir.toInt() else rir}"
                                } else {
                                    "RPE ${if (rpe % 1f == 0f) rpe.toInt() else rpe}"
                                }
                            } ?: effortScale.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (setLog.rpe != null) colors.onCardSky else colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (setLog.isPr && setLog.completed) {
                        Surface(shape = ExpressiveShapes.Pill, color = colors.accentPrimary) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = colors.onAccentPrimary, modifier = Modifier.size(12.dp))
                                Text("PR", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = colors.onAccentPrimary)
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (canRemove && !setLog.completed) {
                        IconButton(onClick = onRemove, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove set", tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                    Surface(
                        onClick = onToggleComplete,
                        shape = CircleShape,
                        color = if (setLog.completed) colors.positiveGreen else colors.surfaceContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = if (setLog.completed) "Mark incomplete" else "Mark complete",
                                tint = if (setLog.completed) Color.White else colors.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StepperControl(
                    label = "Reps",
                    valueText = setLog.reps.toString(),
                    onMinus = { onAdjustReps(-1) },
                    onPlus = { onAdjustReps(1) },
                    onTapValue = onTapReps,
                    modifier = Modifier.weight(1f)
                )
                StepperControl(
                    label = "Weight (${unit.label})",
                    valueText = GymMath.formatWeightValueForUnit(setLog.weightKg, unit),
                    onMinus = { onAdjustWeightDisplay(-unit.step) },
                    onPlus = { onAdjustWeightDisplay(unit.step) },
                    onTapValue = onTapWeight,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun StepperControl(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onTapValue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = QoreTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceContainer.copy(alpha = 0.72f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onMinus, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease $label", tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                }
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.Bold),
                    color = colors.accentPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onTapValue)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
                IconButton(onClick = onPlus, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = "Increase $label", tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PlateCalculatorModal(
    initialWeightKg: Double,
    unit: WeightUnit,
    onDismiss: () -> Unit
) {
    val colors = QoreTheme.colors
    var targetText by remember { mutableStateOf(GymMath.formatWeight(GymMath.kgToDisplay(initialWeightKg, unit))) }
    var barWeight by remember { mutableStateOf(unit.barDefault) }
    val target = targetText.toDoubleOrNull() ?: 0.0
    val plates = remember(target, barWeight, unit) {
        GymMath.computePlatesPerSide(target, barWeight, unit)
    }

    QoreModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 22.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Plate calculator", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            OutlinedTextField(
                value = targetText,
                onValueChange = { targetText = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text("Target total (${unit.label})") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            val barChoices = if (unit == WeightUnit.KG) listOf(20.0, 15.0, 10.0) else listOf(45.0, 35.0, 15.0)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                barChoices.forEach { b ->
                    Surface(
                        onClick = { barWeight = b },
                        shape = ExpressiveShapes.Pill,
                        color = if (barWeight == b) colors.accentPrimary else colors.surfaceContainer
                    ) {
                        Text(
                            "Bar ${GymMath.formatWeight(b)} ${unit.label}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (barWeight == b) colors.onAccentPrimary else colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
            Text("Each side of the bar:", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            if (plates.isEmpty()) {
                Text("Just the bar (or enter a weight above bar weight).", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    plates.forEach { p ->
                        val bg = when {
                            p >= 20.0 -> colors.cardTintedRose
                            p >= 15.0 -> colors.cardTintedAmber
                            p >= 10.0 -> colors.cardTintedSky
                            else -> colors.cardTintedMint
                        }
                        val fg = when {
                            p >= 20.0 -> colors.onCardRose
                            p >= 15.0 -> colors.onCardAmber
                            p >= 10.0 -> colors.onCardSky
                            else -> colors.onCardMint
                        }
                        Surface(shape = ExpressiveShapes.Pill, color = bg) {
                            Text(
                                "${GymMath.formatWeight(p)} ${unit.label}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = fg,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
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
fun ExercisePickerModal(
    title: String,
    exercises: List<ExerciseDef>,
    onPick: (ExerciseDef) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = QoreTheme.colors
    var query by remember { mutableStateOf("") }
    var visibleLimit by remember(query) { mutableStateOf(120) }
    val allMatches = remember(query, exercises) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) exercises else exercises.filter {
            it.name.lowercase().contains(q) ||
                it.primaryMuscle.displayName.lowercase().contains(q) ||
                it.equipment.displayName.lowercase().contains(q)
        }
    }
    val filtered = remember(allMatches, visibleLimit) { allMatches.take(visibleLimit) }

    QoreModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search ${exercises.size} exercises") },
                singleLine = true,
                shape = ExpressiveShapes.Pill,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "Showing ${filtered.size} of ${allMatches.size} exercises",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(filtered) { _, ex ->
                    Surface(
                        onClick = { onPick(ex) },
                        shape = RoundedCornerShape(18.dp),
                        color = colors.card,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ExerciseArtCanvas(
                                exerciseName = ex.name,
                                animate = false,
                                cornerRadius = 12.dp,
                                contentPadding = 4.dp,
                                showEmptyContainer = true,
                                fallbackIcon = exerciseEquipmentIcon(ex.equipment),
                                modifier = Modifier.size(44.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ex.name, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                Text(
                                    "${ex.primaryMuscle.displayName} · ${ex.equipment.displayName}" +
                                        if (ex.level.isNotBlank()) " · ${ex.level}" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                            Icon(Icons.Rounded.Add, contentDescription = "Pick", tint = colors.accentPrimary, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                if (allMatches.size > visibleLimit) {
                    item {
                        Surface(
                            onClick = { visibleLimit += 120 },
                            shape = ExpressiveShapes.Pill,
                            color = colors.cardTintedLavender,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Box(modifier = Modifier.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    "Show more (${allMatches.size - visibleLimit} left)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.onCardLavender
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}
