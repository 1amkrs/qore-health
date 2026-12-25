package com.qorehealth.android.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.SportsGymnastics
import androidx.compose.material3.Icon
import com.qorehealth.core.domain.model.EquipmentType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.android.workout.ExerciseArtLoader
import com.qorehealth.android.workout.LoadedExerciseArt
import kotlinx.coroutines.delay

/**
 * Renders animated or static CC BY-SA 4.0 monochrome vector exercise demonstrations
 * dynamically fitted to each drawing's true union bounds and tinted for Material 3 Expressive.
 */
@Composable
fun ExerciseArtCanvas(
    exerciseName: String,
    modifier: Modifier = Modifier,
    tint: Color = QoreTheme.colors.accentPrimary,
    containerColor: Color = QoreTheme.colors.surfaceContainer,
    frameDelayMs: Long = 750L,
    animate: Boolean = true,
    cornerRadius: Dp = 22.dp,
    contentPadding: Dp = 10.dp,
    fallbackIcon: ImageVector? = null,
    fallbackTint: Color = tint.copy(alpha = 0.65f),
    showEmptyContainer: Boolean = false
) {
    val context = LocalContext.current
    val hasMapping = remember(exerciseName) { ExerciseArtLoader.hasArt(context, exerciseName) }
    var art by remember(exerciseName) {
        mutableStateOf<LoadedExerciseArt?>(ExerciseArtLoader.getCached(context, exerciseName))
    }
    var frameIndex by remember(exerciseName) { mutableIntStateOf(0) }

    LaunchedEffect(exerciseName, hasMapping) {
        if (hasMapping && art == null) {
            art = ExerciseArtLoader.loadArt(context, exerciseName)
            frameIndex = 0
        }
    }

    val frameCount = art?.frames?.size ?: 0
    LaunchedEffect(animate, frameCount) {
        if (animate && frameCount >= 2) {
            while (true) {
                delay(frameDelayMs)
                frameIndex = (frameIndex + 1) % frameCount
            }
        } else {
            frameIndex = 0
        }
    }

    val currentArt = art
    if (currentArt == null && !showEmptyContainer) return

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(containerColor)
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        if (currentArt != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val activeIndex = if (animate) frameIndex % currentArt.frames.size else 0
                val active = currentArt.frames.getOrNull(activeIndex) ?: return@Canvas
                val b = currentArt.bounds
                val bw = b.width.coerceAtLeast(1f)
                val bh = b.height.coerceAtLeast(1f)
                val s = minOf(size.width / bw, size.height / bh)
                val dx = (size.width - bw * s) / 2f - b.left * s
                val dy = (size.height - bh * s) / 2f - b.top * s
                translate(left = dx, top = dy) {
                    scale(scale = s, pivot = Offset.Zero) {
                        drawPath(path = active, color = tint)
                    }
                }
            }
        } else if (!hasMapping && fallbackIcon != null) {
            Icon(
                imageVector = fallbackIcon,
                contentDescription = null,
                tint = fallbackTint,
                modifier = Modifier.fillMaxSize(0.56f)
            )
        }
    }
}

fun exerciseEquipmentIcon(equipment: EquipmentType): ImageVector = when (equipment) {
    EquipmentType.BODYWEIGHT -> Icons.Rounded.AccessibilityNew
    EquipmentType.CABLE, EquipmentType.BAND -> Icons.Rounded.SportsGymnastics
    EquipmentType.BARBELL,
    EquipmentType.DUMBBELL,
    EquipmentType.KETTLEBELL,
    EquipmentType.MACHINE -> Icons.Rounded.FitnessCenter
}
