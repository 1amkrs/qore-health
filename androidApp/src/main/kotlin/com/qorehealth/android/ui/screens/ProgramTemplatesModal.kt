package com.qorehealth.android.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.SportsGymnastics
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qorehealth.android.ui.components.ExerciseArtCanvas
import com.qorehealth.android.ui.components.MuscleMapCanvas
import com.qorehealth.android.ui.components.QoreModalBottomSheet
import com.qorehealth.android.ui.components.ScallopCookieShape
import com.qorehealth.android.ui.components.exerciseEquipmentIcon
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreExtendedColors
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.EquipmentPlace
import com.qorehealth.core.domain.model.ExerciseDef
import com.qorehealth.core.domain.model.MuscleGroup
import com.qorehealth.core.domain.model.ProgramTemplate
import com.qorehealth.core.domain.usecase.BodyCompositionMath
import com.qorehealth.core.domain.usecase.BodyTrainingGoal
import com.qorehealth.core.domain.usecase.GymProgramsCatalog

private enum class ProgramFilter(val label: String) {
    ALL("All"),
    GYM("Gym"),
    BARBELL("Barbell"),
    HOME("Home"),
    BODYWEIGHT("Bodyweight")
}

private data class ProgramPalette(
    val container: Color,
    val content: Color,
    val accent: Color
)

private fun programPaletteFor(tpl: ProgramTemplate, colors: QoreExtendedColors): ProgramPalette =
    when (tpl.focus.lowercase()) {
        "hypertrophy" -> ProgramPalette(colors.cardTintedLavender, colors.onCardLavender, colors.accentPrimary)
        "max strength", "general strength", "strength & size" -> ProgramPalette(colors.cardTintedAmber, colors.onCardAmber, colors.calorieAccent)
        "calisthenics" -> ProgramPalette(colors.cardTintedMint, colors.onCardMint, colors.positiveGreen)
        "lower body" -> ProgramPalette(colors.cardTintedRose, colors.onCardRose, colors.heartAccent)
        else -> ProgramPalette(colors.cardTintedSky, colors.onCardSky, colors.distanceAccent)
    }

private fun equipmentIconFor(label: String): ImageVector = when (label.lowercase()) {
    "home db" -> Icons.Rounded.Home
    "bodyweight" -> Icons.Rounded.AccessibilityNew
    "barbell" -> Icons.Rounded.Bolt
    "gym" -> Icons.Rounded.FitnessCenter
    else -> Icons.Rounded.SportsGymnastics
}

private fun levelBarsFor(level: String): Int = when (level.lowercase()) {
    "beginner" -> 1
    "intermediate" -> 2
    else -> 3
}

private fun shortProgramTitle(raw: String): String = raw
    .replace(" (Classic)", "")
    .replace(" (4d)", "")
    .replace(" (5d)", "")
    .replace(" (2d / week)", "")
    .replace(" 4-Day", "")
    .replace(" Essentials", "")
    .replace(" Foundations", "")
    .replace(" Split", "")
    .replace("Dumbbell Builder", "Dumbbell")
    .replace("Power & Hypertrophy", "Power & Hyper")
    .trim()

private fun matchesFilter(tpl: ProgramTemplate, filter: ProgramFilter): Boolean = when (filter) {
    ProgramFilter.ALL -> true
    ProgramFilter.GYM -> tpl.equipmentLabel.equals("Gym", ignoreCase = true)
    ProgramFilter.BARBELL -> tpl.equipmentLabel.equals("Barbell", ignoreCase = true)
    ProgramFilter.HOME -> tpl.equipmentLabel.equals("Home DB", ignoreCase = true)
    ProgramFilter.BODYWEIGHT -> tpl.equipmentLabel.equals("Bodyweight", ignoreCase = true)
}

private fun prettyExerciseFallback(id: String): String =
    id.removePrefix("ex-")
        .split("-")
        .joinToString(" ") { part ->
            when (part.lowercase()) {
                "db" -> "DB"
                "bb" -> "BB"
                "ohp" -> "OHP"
                "rdl" -> "RDL"
                "kb" -> "KB"
                else -> part.replaceFirstChar { it.uppercase() }
            }
        }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgramTemplatesModal(
    exercises: List<ExerciseDef> = emptyList(),
    initialPlaceFilter: EquipmentPlace = EquipmentPlace.ALL,
    activeGoal: BodyTrainingGoal? = null,
    onImport: (ProgramTemplate) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = QoreTheme.colors
    var selectedFilter by remember(initialPlaceFilter) {
        mutableStateOf(
            when (initialPlaceFilter) {
                EquipmentPlace.COMMERCIAL_GYM -> ProgramFilter.GYM
                EquipmentPlace.HOME_DUMBBELLS -> ProgramFilter.HOME
                EquipmentPlace.BODYWEIGHT -> ProgramFilter.BODYWEIGHT
                EquipmentPlace.ALL -> ProgramFilter.ALL
            }
        )
    }
    var previewTemplate by remember { mutableStateOf<ProgramTemplate?>(null) }
    val exerciseMap = remember(exercises) { exercises.associateBy { it.id } }

    QoreModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceLow
    ) {
        AnimatedContent(
            targetState = previewTemplate,
            transitionSpec = {
                fadeIn(tween(180)) togetherWith fadeOut(tween(140))
            },
            label = "programModalContent"
        ) { activeTpl ->
            if (activeTpl == null) {
                ProgramGridContent(
                    selectedFilter = selectedFilter,
                    exerciseMap = exerciseMap,
                    activeGoal = activeGoal,
                    onSelectFilter = { selectedFilter = it },
                    onPreview = { previewTemplate = it },
                    onQuickAdd = onImport
                )
            } else {
                ProgramDetailContent(
                    template = activeTpl,
                    exerciseMap = exerciseMap,
                    onBack = { previewTemplate = null },
                    onAdd = { onImport(activeTpl) }
                )
            }
        }
    }
}

@Composable
private fun ProgramGridContent(
    selectedFilter: ProgramFilter,
    exerciseMap: Map<String, ExerciseDef>,
    activeGoal: BodyTrainingGoal?,
    onSelectFilter: (ProgramFilter) -> Unit,
    onPreview: (ProgramTemplate) -> Unit,
    onQuickAdd: (ProgramTemplate) -> Unit
) {
    val colors = QoreTheme.colors
    val filtered = remember(selectedFilter, exerciseMap, activeGoal) {
        val placeMatches = GymProgramsCatalog.templates.filter { tpl ->
            when (selectedFilter) {
                ProgramFilter.HOME -> BodyCompositionMath.isProgramDoable(tpl, exerciseMap, EquipmentPlace.HOME_DUMBBELLS)
                ProgramFilter.BODYWEIGHT -> BodyCompositionMath.isProgramDoable(tpl, exerciseMap, EquipmentPlace.BODYWEIGHT)
                else -> matchesFilter(tpl, selectedFilter)
            }
        }
        val goalMatches = if (activeGoal == null) placeMatches else placeMatches.filter {
            BodyCompositionMath.programFitsGoal(it, activeGoal)
        }
        goalMatches.ifEmpty { placeMatches }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Programs",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary
            )
            Surface(shape = ExpressiveShapes.Pill, color = colors.surfaceHigh) {
                Text(
                    text = "${filtered.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(ProgramFilter.entries) { filter ->
                val isSelected = selectedFilter == filter
                val bg by animateColorAsState(
                    targetValue = if (isSelected) colors.accentPrimary else colors.surfaceHigh,
                    animationSpec = tween(180),
                    label = "progFilterBg"
                )
                val fg by animateColorAsState(
                    targetValue = if (isSelected) colors.onAccentPrimary else colors.textPrimary,
                    animationSpec = tween(180),
                    label = "progFilterFg"
                )
                Surface(
                    onClick = { onSelectFilter(filter) },
                    shape = ExpressiveShapes.Pill,
                    color = bg
                ) {
                    Text(
                        text = filter.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = fg,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                    )
                }
            }
        }

        filtered.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { tpl ->
                    ProgramBentoCard(
                        template = tpl,
                        modifier = Modifier.weight(1f),
                        onClick = { onPreview(tpl) },
                        onQuickAdd = { onQuickAdd(tpl) }
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun ProgramBentoCard(
    template: ProgramTemplate,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onQuickAdd: () -> Unit
) {
    val colors = QoreTheme.colors
    val palette = programPaletteFor(template, colors)
    val bars = levelBarsFor(template.level)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(26.dp),
        color = palette.container,
        modifier = modifier.height(164.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top visual row: oversized days/week + equipment badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "${template.daysPerWeek}",
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontSize = 34.sp,
                            lineHeight = 34.sp
                        ),
                        color = palette.content
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "d/wk",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.content.copy(alpha = 0.68f),
                        modifier = Modifier.padding(bottom = 5.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(ScallopCookieShape(lobes = 8, depthFraction = 0.08f))
                        .background(palette.content.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = equipmentIconFor(template.equipmentLabel),
                        contentDescription = template.equipmentLabel,
                        tint = palette.content,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            // Short punchy title only
            Text(
                text = shortProgramTitle(template.name),
                style = MaterialTheme.typography.titleMedium.copy(lineHeight = 20.sp),
                color = palette.content,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Bottom visual bar: 7-day cadence + level bars + quick add icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    WeekCadenceStrip(
                        activeDays = template.daysPerWeek,
                        activeColor = palette.accent,
                        inactiveColor = palette.content.copy(alpha = 0.18f)
                    )
                    DifficultyBars(
                        filled = bars,
                        activeColor = palette.content,
                        inactiveColor = palette.content.copy(alpha = 0.22f)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(palette.content)
                        .clickable(onClick = onQuickAdd),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add ${template.name}",
                        tint = palette.container,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekCadenceStrip(
    activeDays: Int,
    activeColor: Color,
    inactiveColor: Color
) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(7) { idx ->
            val on = idx < activeDays.coerceIn(0, 7)
            Box(
                modifier = Modifier
                    .width(if (on) 9.dp else 5.dp)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(if (on) activeColor else inactiveColor)
            )
        }
    }
}

@Composable
private fun DifficultyBars(
    filled: Int,
    activeColor: Color,
    inactiveColor: Color
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        listOf(7.dp, 10.dp, 13.dp).forEachIndexed { idx, h ->
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(h)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (idx < filled) activeColor else inactiveColor)
            )
        }
    }
}

@Composable
private fun ProgramDetailContent(
    template: ProgramTemplate,
    exerciseMap: Map<String, ExerciseDef>,
    onBack: () -> Unit,
    onAdd: () -> Unit
) {
    val colors = QoreTheme.colors
    val palette = programPaletteFor(template, colors)
    var selectedDayIdx by remember(template.id) { mutableIntStateOf(0) }
    val activeDay = template.days.getOrNull(selectedDayIdx) ?: template.days.first()

    val heatLoad = remember(template.id, exerciseMap) {
        val counts = mutableMapOf<MuscleGroup, Int>()
        template.days.forEach { day ->
            day.exercises.forEach { plan ->
                val ex = exerciseMap[plan.exerciseId] ?: return@forEach
                counts[ex.primaryMuscle] = (counts[ex.primaryMuscle] ?: 0) + plan.sets
                ex.secondaryMuscles.forEach { sec ->
                    counts[sec] = (counts[sec] ?: 0) + (plan.sets / 2).coerceAtLeast(1)
                }
            }
        }
        counts
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.textPrimary
                )
            }
            Text(
                text = shortProgramTitle(template.name),
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        // Visual stat strip card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.container,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "${template.daysPerWeek}",
                            style = MaterialTheme.typography.displaySmall,
                            color = palette.content
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "days / week",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.content.copy(alpha = 0.72f),
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }
                    WeekCadenceStrip(
                        activeDays = template.daysPerWeek,
                        activeColor = palette.accent,
                        inactiveColor = palette.content.copy(alpha = 0.2f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = ExpressiveShapes.Pill, color = palette.content.copy(alpha = 0.12f)) {
                        Text(
                            text = template.level,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.content,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Surface(shape = ExpressiveShapes.Pill, color = palette.content.copy(alpha = 0.12f)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = equipmentIconFor(template.equipmentLabel),
                                contentDescription = null,
                                tint = palette.content,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = template.equipmentLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.content
                            )
                        }
                    }
                }
            }
        }

        if (heatLoad.isNotEmpty()) {
            MuscleMapCanvas(
                selectedMuscles = emptySet(),
                onToggleMuscle = {},
                heatLoad = heatLoad,
                chartHeight = 114.dp,
                showCaption = false,
                containerColor = colors.surfaceHigh
            )
        }

        // Day switcher pills
        if (template.days.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(template.days.indices.toList()) { idx ->
                    val on = idx == selectedDayIdx
                    Surface(
                        onClick = { selectedDayIdx = idx },
                        shape = ExpressiveShapes.Pill,
                        color = if (on) palette.content else colors.surfaceHigh
                    ) {
                        Text(
                            text = template.days[idx].name,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (on) palette.container else colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        // Exercise list in connected M3 Expressive group rows
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            activeDay.exercises.forEachIndexed { idx, plan ->
                val ex = exerciseMap[plan.exerciseId]
                val shape = when {
                    activeDay.exercises.size == 1 -> ExpressiveShapes.GroupSingle
                    idx == 0 -> ExpressiveShapes.GroupTop
                    idx == activeDay.exercises.lastIndex -> ExpressiveShapes.GroupBottom
                    else -> ExpressiveShapes.GroupMiddle
                }
                Surface(shape = shape, color = colors.surfaceHigh, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            val exName = ex?.name ?: prettyExerciseFallback(plan.exerciseId)
                            ExerciseArtCanvas(
                                exerciseName = exName,
                                animate = false,
                                tint = palette.content,
                                containerColor = palette.container,
                                cornerRadius = 10.dp,
                                contentPadding = 3.dp,
                                showEmptyContainer = true,
                                fallbackIcon = ex?.let { exerciseEquipmentIcon(it.equipment) },
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = exName,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(shape = ExpressiveShapes.Pill, color = palette.container) {
                            Text(
                                text = "${plan.sets}×${plan.reps}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.content,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        Button(
            onClick = onAdd,
            shape = ExpressiveShapes.Pill,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.accentPrimary,
                contentColor = colors.onAccentPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (template.days.size == 1) "Add routine" else "Add ${template.days.size} routines",
                style = MaterialTheme.typography.labelLarge
            )
        }
        Spacer(Modifier.height(10.dp))
    }
}
