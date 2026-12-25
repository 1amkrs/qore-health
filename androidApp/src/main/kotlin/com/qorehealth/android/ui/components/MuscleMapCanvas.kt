package com.qorehealth.android.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.MuscleGroup

/**
 * Original minimalist geometric Material 3 Expressive body silhouette selector.
 * Supports front and back tapping for all 11 muscle groups with zero external artwork.
 */
@Composable
fun MuscleMapCanvas(
    selectedMuscles: Set<MuscleGroup>,
    onToggleMuscle: (MuscleGroup) -> Unit,
    modifier: Modifier = Modifier,
    heatLoad: Map<MuscleGroup, Int>? = null
) {
    val colors = QoreTheme.colors
    val baseFill = colors.surfaceHighest
    val activeFill = colors.accentPrimary
    val headFill = colors.textSecondary.copy(alpha = 0.25f)
    val isHeatMode = heatLoad != null

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = colors.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Text("FRONT", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                Text("BACK", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(248.dp)
                    .pointerInput(selectedMuscles, isHeatMode) {
                        if (isHeatMode) return@pointerInput
                        detectTapGestures { offset ->
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val isFront = offset.x < w / 2f
                            val localX = if (isFront) offset.x else offset.x - w / 2f
                            val halfW = w / 2f
                            val hit = hitTestZone(
                                nx = localX / halfW,
                                ny = offset.y / h,
                                isFront = isFront
                            )
                            if (hit != null) onToggleMuscle(hit)
                        }
                    }
            ) {
                val halfW = size.width / 2f
                val h = size.height

                // Front figure (left half)
                drawFigure(
                    originX = 0f,
                    panelW = halfW,
                    h = h,
                    isFront = true,
                    selected = selectedMuscles,
                    baseFill = baseFill,
                    activeFill = activeFill,
                    headFill = headFill,
                    heatLoad = heatLoad
                )

                // Back figure (right half)
                drawFigure(
                    originX = halfW,
                    panelW = halfW,
                    h = h,
                    isFront = false,
                    selected = selectedMuscles,
                    baseFill = baseFill,
                    activeFill = activeFill,
                    headFill = headFill,
                    heatLoad = heatLoad
                )
            }

            Text(
                text = if (isHeatMode) {
                    "Intensity reflects completed working sets from the last 7 days"
                } else {
                    "Tap any muscle group to build a balanced session"
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFigure(
    originX: Float,
    panelW: Float,
    h: Float,
    isFront: Boolean,
    selected: Set<MuscleGroup>,
    baseFill: Color,
    activeFill: Color,
    headFill: Color,
    heatLoad: Map<MuscleGroup, Int>?
) {
    fun colorFor(m: MuscleGroup): Color {
        if (heatLoad != null) {
            val sets = heatLoad[m] ?: 0
            return when {
                sets >= 10 -> activeFill
                sets >= 5 -> activeFill.copy(alpha = 0.65f)
                sets >= 1 -> activeFill.copy(alpha = 0.34f)
                else -> baseFill
            }
        }
        return if (m in selected) activeFill else baseFill
    }

    fun zoneRect(
        nx: Float,
        ny: Float,
        nw: Float,
        nh: Float,
        color: Color,
        radiusFrac: Float = 0.35f
    ) {
        val x = originX + nx * panelW
        val y = ny * h
        val w = nw * panelW
        val rh = nh * h
        val r = minOf(w, rh) * radiusFrac
        drawRoundRect(
            color = color,
            topLeft = Offset(x, y),
            size = Size(w, rh),
            cornerRadius = CornerRadius(r, r)
        )
    }

    val cx = originX + panelW * 0.5f
    // Head
    drawCircle(
        color = headFill,
        radius = h * 0.068f,
        center = Offset(cx, h * 0.095f)
    )
    // Neck
    zoneRect(0.45f, 0.155f, 0.10f, 0.045f, headFill, 0.4f)

    // Shoulders (both sides, visible front & back)
    val shoulderColor = colorFor(MuscleGroup.SHOULDERS)
    zoneRect(0.24f, 0.205f, 0.13f, 0.085f, shoulderColor, 0.45f)
    zoneRect(0.63f, 0.205f, 0.13f, 0.085f, shoulderColor, 0.45f)

    if (isFront) {
        // Chest
        zoneRect(0.365f, 0.205f, 0.125f, 0.115f, colorFor(MuscleGroup.CHEST), 0.32f)
        zoneRect(0.510f, 0.205f, 0.125f, 0.115f, colorFor(MuscleGroup.CHEST), 0.32f)
        // Core
        zoneRect(0.385f, 0.335f, 0.23f, 0.185f, colorFor(MuscleGroup.CORE), 0.25f)
        // Biceps
        zoneRect(0.215f, 0.30f, 0.115f, 0.14f, colorFor(MuscleGroup.BICEPS), 0.45f)
        zoneRect(0.670f, 0.30f, 0.115f, 0.14f, colorFor(MuscleGroup.BICEPS), 0.45f)
        // Forearms
        zoneRect(0.185f, 0.455f, 0.10f, 0.145f, colorFor(MuscleGroup.FOREARMS), 0.45f)
        zoneRect(0.715f, 0.455f, 0.10f, 0.145f, colorFor(MuscleGroup.FOREARMS), 0.45f)
        // Quads
        zoneRect(0.35f, 0.54f, 0.135f, 0.235f, colorFor(MuscleGroup.QUADS), 0.38f)
        zoneRect(0.515f, 0.54f, 0.135f, 0.235f, colorFor(MuscleGroup.QUADS), 0.38f)
        // Lower legs (non-selected neutral on front)
        zoneRect(0.365f, 0.79f, 0.105f, 0.18f, baseFill.copy(alpha = 0.7f), 0.4f)
        zoneRect(0.530f, 0.79f, 0.105f, 0.18f, baseFill.copy(alpha = 0.7f), 0.4f)
    } else {
        // Back (upper + lats)
        zoneRect(0.365f, 0.205f, 0.27f, 0.21f, colorFor(MuscleGroup.BACK), 0.26f)
        // Triceps
        zoneRect(0.215f, 0.30f, 0.115f, 0.14f, colorFor(MuscleGroup.TRICEPS), 0.45f)
        zoneRect(0.670f, 0.30f, 0.115f, 0.14f, colorFor(MuscleGroup.TRICEPS), 0.45f)
        // Forearms
        zoneRect(0.185f, 0.455f, 0.10f, 0.145f, colorFor(MuscleGroup.FOREARMS), 0.45f)
        zoneRect(0.715f, 0.455f, 0.10f, 0.145f, colorFor(MuscleGroup.FOREARMS), 0.45f)
        // Glutes
        zoneRect(0.355f, 0.43f, 0.29f, 0.115f, colorFor(MuscleGroup.GLUTES), 0.36f)
        // Hamstrings
        zoneRect(0.35f, 0.56f, 0.135f, 0.215f, colorFor(MuscleGroup.HAMSTRINGS), 0.38f)
        zoneRect(0.515f, 0.56f, 0.135f, 0.215f, colorFor(MuscleGroup.HAMSTRINGS), 0.38f)
        // Calves
        zoneRect(0.36f, 0.79f, 0.115f, 0.18f, colorFor(MuscleGroup.CALVES), 0.42f)
        zoneRect(0.525f, 0.79f, 0.115f, 0.18f, colorFor(MuscleGroup.CALVES), 0.42f)
    }
}

private fun hitTestZone(nx: Float, ny: Float, isFront: Boolean): MuscleGroup? = when {
    // Shoulders
    ny in 0.19f..0.30f && (nx in 0.20f..0.37f || nx in 0.63f..0.80f) -> MuscleGroup.SHOULDERS
    // Arms upper
    ny in 0.29f..0.45f && (nx in 0.17f..0.34f || nx in 0.66f..0.83f) ->
        if (isFront) MuscleGroup.BICEPS else MuscleGroup.TRICEPS
    // Forearms
    ny in 0.45f..0.62f && (nx in 0.14f..0.31f || nx in 0.69f..0.86f) -> MuscleGroup.FOREARMS
    // Torso upper
    ny in 0.19f..0.33f && nx in 0.35f..0.65f ->
        if (isFront) MuscleGroup.CHEST else MuscleGroup.BACK
    // Torso mid
    ny in 0.33f..0.53f && nx in 0.35f..0.65f ->
        if (isFront) MuscleGroup.CORE else if (ny >= 0.42f) MuscleGroup.GLUTES else MuscleGroup.BACK
    // Upper legs
    ny in 0.53f..0.78f && nx in 0.32f..0.68f ->
        if (isFront) MuscleGroup.QUADS else MuscleGroup.HAMSTRINGS
    // Lower legs (back only)
    !isFront && ny in 0.78f..0.98f && nx in 0.32f..0.68f -> MuscleGroup.CALVES
    else -> null
}
