package com.qorehealth.android.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.KeyboardArrowDown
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
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qorehealth.android.ui.components.ExpressiveWavyLinearProgress
import com.qorehealth.android.ui.components.QoreMotion
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.ExerciseDef
import com.qorehealth.core.domain.model.ExerciseLogEntry
import com.qorehealth.core.domain.model.GymSessionRecord
import com.qorehealth.core.domain.model.LiveGymSessionState
import com.qorehealth.core.domain.model.SetType
import com.qorehealth.core.domain.model.WorkoutSetLog
import com.qorehealth.core.domain.usecase.GymMath
import com.qorehealth.core.domain.usecase.HealthMath

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GymSessionScreen(
    state: LiveGymSessionState,
    allExercises: List<ExerciseDef>,
    history: List<GymSessionRecord>,
    onMinimize: () -> Unit,
    onTogglePause: () -> Unit,
    onSelectExercise: (Int) -> Unit,
    onAddExercise: (ExerciseDef) -> Unit,
    onSwapExercise: (Int, ExerciseDef) -> Unit,
    onRemoveExercise: (Int) -> Unit,
    onAddSet: (Int) -> Unit,
    onRemoveSet: (Int, Int) -> Unit,
    onUpdateSet: (exerciseIdx: Int, setIdx: Int, reps: Int?, weightKg: Double?, type: SetType?) -> Unit,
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
    var showFinishDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }

    val sessionVolume = remember(state.entries) { GymMath.sessionVolumeKg(state.entries) }
    val completedSets = remember(state.entries) { GymMath.completedWorkingSets(state.entries) }
    val activeEntry = state.entries.getOrNull(state.activeExerciseIndex)
    val activeStats = remember(activeEntry?.exerciseId, history) {
        activeEntry?.let { GymMath.computeExerciseStats(it.exerciseId, history) }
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
                        text = "${HealthMath.formatTimer(state.elapsedMs)} · ${GymMath.formatVolumeShort(sessionVolume)} · $completedSets sets",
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

        // Exercise strip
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
                        if (done && !selected) {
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

        // Rest timer card (auto-revealed whenever a set is ticked complete!)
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
                        listOf(60, 90, 120).forEach { preset ->
                            Surface(
                                onClick = { onSetRestPreset(preset) },
                                shape = ExpressiveShapes.Pill,
                                color = colors.card.copy(alpha = 0.45f)
                            ) {
                                Text(
                                    "${preset}s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.heroCardText,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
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
                                    Surface(
                                        shape = ExpressiveShapes.Pill,
                                        color = colors.cardTintedLavender
                                    ) {
                                        Text(
                                            text = activeEntry.primaryMuscle.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.onCardLavender,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = activeEntry.exerciseName,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = colors.textPrimary
                                    )
                                }
                                Row {
                                    IconButton(onClick = { swapTargetIndex = state.activeExerciseIndex }) {
                                        Icon(Icons.Rounded.SwapHoriz, contentDescription = "Swap exercise", tint = colors.accentPrimary)
                                    }
                                    IconButton(onClick = { onRemoveExercise(state.activeExerciseIndex) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove exercise", tint = colors.textSecondary)
                                    }
                                }
                            }

                            val lastText = activeStats?.lastPerformedSummary
                            if (lastText != null) {
                                Text(
                                    text = "Last: $lastText",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = colors.accentPrimary
                                )
                            } else {
                                Text(
                                    text = "First time logging this exercise",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }

                // Set rows
                itemsIndexed(activeEntry.sets) { setIdx, setLog ->
                    SetLoggerRow(
                        setLog = setLog,
                        canRemove = activeEntry.sets.size > 1,
                        onCycleType = {
                            val types = SetType.entries
                            val next = types[(types.indexOf(setLog.type) + 1) % types.size]
                            onUpdateSet(state.activeExerciseIndex, setIdx, null, null, next)
                        },
                        onAdjustReps = { delta ->
                            onUpdateSet(state.activeExerciseIndex, setIdx, (setLog.reps + delta).coerceAtLeast(0), null, null)
                        },
                        onAdjustWeight = { delta ->
                            val nextW = ((setLog.weightKg + delta).coerceAtLeast(0.0) * 10.0).toInt() / 10.0
                            onUpdateSet(state.activeExerciseIndex, setIdx, null, nextW, null)
                        },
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
                        TextButton(
                            onClick = { showDiscardDialog = true }
                        ) {
                            Text("Discard", color = colors.heartAccent)
                        }
                    }
                }
            }
        }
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
            title = { Text("Finish session?", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "$completedSets working sets · ${GymMath.formatVolumeShort(sessionVolume)} total volume",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Session notes (optional)") },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.card,
                            unfocusedContainerColor = colors.card,
                            focusedBorderColor = colors.accentPrimary,
                            unfocusedBorderColor = colors.surfaceHigh
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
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
            },
            dismissButton = {
                TextButton(onClick = { showFinishDialog = false }) {
                    Text("Keep training", color = colors.textPrimary)
                }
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
    canRemove: Boolean,
    onCycleType: () -> Unit,
    onAdjustReps: (Int) -> Unit,
    onAdjustWeight: (Double) -> Unit,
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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "#${setLog.setNumber}",
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        color = fg
                    )
                    Surface(
                        onClick = onCycleType,
                        shape = ExpressiveShapes.Pill,
                        color = if (setLog.type == SetType.WARMUP) colors.cardTintedAmber else colors.surfaceContainer
                    ) {
                        Text(
                            text = setLog.type.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (setLog.type == SetType.WARMUP) colors.onCardAmber else colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (setLog.isPr && setLog.completed) {
                        Surface(
                            shape = ExpressiveShapes.Pill,
                            color = colors.accentPrimary
                        ) {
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

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                    modifier = Modifier.weight(1f)
                )
                StepperControl(
                    label = "Weight (kg)",
                    valueText = GymMath.formatWeight(setLog.weightKg),
                    onMinus = { onAdjustWeight(-2.5) },
                    onPlus = { onAdjustWeight(2.5) },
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
                    color = colors.textPrimary
                )
                IconButton(onClick = onPlus, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = "Increase $label", tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                }
            }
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
    val filtered = remember(query, exercises) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) exercises else exercises.filter {
            it.name.lowercase().contains(q) || it.primaryMuscle.displayName.lowercase().contains(q)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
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
                placeholder = { Text("Search exercises") },
                singleLine = true,
                shape = ExpressiveShapes.Pill,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.card,
                    unfocusedContainerColor = colors.card,
                    focusedBorderColor = colors.accentPrimary,
                    unfocusedBorderColor = colors.surfaceHigh
                ),
                modifier = Modifier.fillMaxWidth()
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
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ex.name, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                Text(
                                    "${ex.primaryMuscle.displayName} · ${ex.equipment.displayName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                            Icon(Icons.Rounded.Add, contentDescription = "Pick", tint = colors.accentPrimary, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}
