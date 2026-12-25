package com.qorehealth.android.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.android.workout.ExerciseArtLoader
import kotlinx.coroutines.delay

/**
 * Renders animated CC BY-SA 4.0 monochrome vector exercise demonstrations
 * dynamically tinted to match Material 3 Expressive light/dark surfaces.
 */
@Composable
fun ExerciseArtCanvas(
    exerciseName: String,
    modifier: Modifier = Modifier,
    tint: Color = QoreTheme.colors.accentPrimary,
    containerColor: Color = QoreTheme.colors.surfaceContainer,
    frameDelayMs: Long = 750L
) {
    val context = LocalContext.current
    var frames by remember(exerciseName) { mutableStateOf<List<Path>>(emptyList()) }
    var frameIndex by remember(exerciseName) { mutableIntStateOf(0) }

    LaunchedEffect(exerciseName) {
        frames = ExerciseArtLoader.loadFrames(context, exerciseName)
        frameIndex = 0
    }

    LaunchedEffect(frames.size) {
        if (frames.size >= 2) {
            while (true) {
                delay(frameDelayMs)
                frameIndex = (frameIndex + 1) % frames.size
            }
        }
    }

    if (frames.isEmpty()) return

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(containerColor)
            .padding(10.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val active = frames.getOrNull(frameIndex % frames.size) ?: return@Canvas
            val minDim = minOf(size.width, size.height)
            val s = minDim / 512f
            val dx = (size.width - 512f * s) / 2f
            val dy = (size.height - 512f * s) / 2f
            translate(left = dx, top = dy) {
                scale(scale = s, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                    drawPath(path = active, color = tint)
                }
            }
        }
    }
}
