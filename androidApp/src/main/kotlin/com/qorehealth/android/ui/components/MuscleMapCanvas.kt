package com.qorehealth.android.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.MuscleGroup

/**
 * Clean-room parametric anatomical muscle map (200 x 440 symmetric coordinate space)
 * using original cubic Bezier muscle polygons with crisp seam contours.
 * Supports front & back tap selection and 4-tier heat intensity for all 11 muscle groups.
 */
@Composable
fun MuscleMapCanvas(
    selectedMuscles: Set<MuscleGroup>,
    onToggleMuscle: (MuscleGroup) -> Unit,
    modifier: Modifier = Modifier,
    heatLoad: Map<MuscleGroup, Int>? = null,
    chartHeight: Dp = 264.dp,
    showCaption: Boolean = true,
    containerColor: Color = QoreTheme.colors.surfaceContainer
) {
    val colors = QoreTheme.colors
    val baseFill = colors.surfaceHighest
    val activeFill = colors.accentPrimary
    val neutralFill = colors.textSecondary.copy(alpha = 0.22f)
    val seamColor = containerColor
    val isHeatMode = heatLoad != null

    val frontParts = remember { buildFrontAnatomy() }
    val backParts = remember { buildBackAnatomy() }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = containerColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "FRONT",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "BACK",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartHeight)
                    .pointerInput(selectedMuscles, isHeatMode) {
                        if (isHeatMode) return@pointerInput
                        detectTapGestures { offset ->
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val halfW = w / 2f
                            val isFront = offset.x < halfW
                            val originX = if (isFront) 0f else halfW
                            val tf = figureTransform(originX, halfW, h)
                            val vx = (offset.x - tf.tx) / tf.s
                            val vy = (offset.y - tf.ty) / tf.s
                            val hit = hitTestAnatomy(vx, vy, isFront)
                            if (hit != null) onToggleMuscle(hit)
                        }
                    }
            ) {
                val halfW = size.width / 2f
                val h = size.height

                drawAnatomyPanel(
                    originX = 0f,
                    panelW = halfW,
                    panelH = h,
                    parts = frontParts,
                    selected = selectedMuscles,
                    heatLoad = heatLoad,
                    baseFill = baseFill,
                    activeFill = activeFill,
                    neutralFill = neutralFill,
                    seamColor = seamColor
                )

                drawAnatomyPanel(
                    originX = halfW,
                    panelW = halfW,
                    panelH = h,
                    parts = backParts,
                    selected = selectedMuscles,
                    heatLoad = heatLoad,
                    baseFill = baseFill,
                    activeFill = activeFill,
                    neutralFill = neutralFill,
                    seamColor = seamColor
                )
            }

            if (isHeatMode) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text("Low", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    listOf(
                        baseFill,
                        lerp(baseFill, activeFill, 0.36f),
                        lerp(baseFill, activeFill, 0.68f),
                        activeFill
                    ).forEach { swatch ->
                        Box(
                            modifier = Modifier
                                .width(18.dp)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(swatch)
                        )
                    }
                    Text("High", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                }
            }

            if (showCaption) {
                Text(
                    text = if (isHeatMode) {
                        "Working set intensity over the last 7 days"
                    } else {
                        "Tap muscles to build your session"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }
    }
}

private const val FIG_W = 200f
private const val FIG_H = 440f
private const val MID_X = 100f

private data class FigTransform(val s: Float, val tx: Float, val ty: Float)

private fun figureTransform(originX: Float, panelW: Float, panelH: Float): FigTransform {
    val s = minOf((panelW * 0.94f) / FIG_W, panelH / FIG_H)
    val tx = originX + (panelW - FIG_W * s) / 2f
    val ty = (panelH - FIG_H * s) / 2f
    return FigTransform(s, tx, ty)
}

private data class MusclePart(
    val muscle: MuscleGroup?,
    val path: Path
)

private fun DrawScope.drawAnatomyPanel(
    originX: Float,
    panelW: Float,
    panelH: Float,
    parts: List<MusclePart>,
    selected: Set<MuscleGroup>,
    heatLoad: Map<MuscleGroup, Int>?,
    baseFill: Color,
    activeFill: Color,
    neutralFill: Color,
    seamColor: Color
) {
    val tf = figureTransform(originX, panelW, panelH)
    val seamStroke = Stroke(
        width = 2.0f,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round
    )

    fun colorFor(m: MuscleGroup?): Color {
        if (m == null) return neutralFill
        if (heatLoad != null) {
            val sets = heatLoad[m] ?: 0
            return when {
                sets >= 10 -> activeFill
                sets >= 5 -> lerp(baseFill, activeFill, 0.72f)
                sets >= 1 -> lerp(baseFill, activeFill, 0.38f)
                else -> baseFill
            }
        }
        return if (m in selected) activeFill else baseFill
    }

    translate(left = tf.tx, top = tf.ty) {
        scale(scale = tf.s, pivot = Offset.Zero) {
            // Subtle torso silhouette backing keeps joint seams cohesive
            parts.forEach { part ->
                val fill = colorFor(part.muscle)
                drawPath(path = part.path, color = fill)
                drawPath(path = part.path, color = seamColor, style = seamStroke)
            }
        }
    }
}

private fun leftAndRight(
    muscle: MuscleGroup?,
    build: (sign: Float) -> Path
): List<MusclePart> = listOf(
    MusclePart(muscle, build(-1f)),
    MusclePart(muscle, build(1f))
)

private fun mx(side: Float, offsetFromCenter: Float): Float = MID_X + side * offsetFromCenter

private fun symmetricHead(): MusclePart = MusclePart(
    muscle = null,
    path = Path().apply {
        moveTo(MID_X, 14f)
        cubicTo(118f, 14f, 121f, 34f, 118f, 48f)
        cubicTo(115f, 60f, 108f, 68f, MID_X, 69f)
        cubicTo(92f, 68f, 85f, 60f, 82f, 48f)
        cubicTo(79f, 34f, 82f, 14f, MID_X, 14f)
        close()
    }
)

private fun symmetricNeck(): MusclePart = MusclePart(
    muscle = null,
    path = Path().apply {
        moveTo(88f, 63f)
        cubicTo(94f, 67f, 106f, 67f, 112f, 63f)
        lineTo(115f, 82f)
        cubicTo(106f, 89f, 94f, 89f, 85f, 82f)
        close()
    }
)

private fun handsAndFeet(isFront: Boolean): List<MusclePart> = buildList {
    // Hands
    addAll(leftAndRight(null) { s ->
        Path().apply {
            moveTo(mx(s, 72f), 240f)
            lineTo(mx(s, 81f), 242f)
            cubicTo(mx(s, 88f), 250f, mx(s, 91f), 261f, mx(s, 85f), 273f)
            cubicTo(mx(s, 82f), 277f, mx(s, 77f), 275f, mx(s, 75f), 268f)
            cubicTo(mx(s, 73f), 261f, mx(s, 70f), 255f, mx(s, 68f), 259f)
            cubicTo(mx(s, 65f), 261f, mx(s, 63f), 257f, mx(s, 66f), 249f)
            close()
        }
    })
    // Feet
    addAll(leftAndRight(null) { s ->
        Path().apply {
            if (isFront) {
                moveTo(mx(s, 22f), 408f)
                lineTo(mx(s, 36f), 408f)
                cubicTo(mx(s, 40f), 418f, mx(s, 44f), 426f, mx(s, 41f), 432f)
                cubicTo(mx(s, 33f), 434f, mx(s, 22f), 433f, mx(s, 18f), 429f)
                cubicTo(mx(s, 16f), 423f, mx(s, 19f), 416f, mx(s, 22f), 408f)
            } else {
                moveTo(mx(s, 21f), 408f)
                lineTo(mx(s, 36f), 408f)
                cubicTo(mx(s, 40f), 418f, mx(s, 41f), 428f, mx(s, 36f), 432f)
                cubicTo(mx(s, 29f), 433f, mx(s, 21f), 432f, mx(s, 19f), 428f)
                cubicTo(mx(s, 17f), 421f, mx(s, 19f), 415f, mx(s, 21f), 408f)
            }
            close()
        }
    })
}

private fun buildFrontAnatomy(): List<MusclePart> = buildList {
    add(symmetricHead())
    add(symmetricNeck())

    // Upper trapezius slope (subtle neck-to-shoulder bridge)
    addAll(leftAndRight(MuscleGroup.SHOULDERS) { s ->
        Path().apply {
            moveTo(mx(s, 13f), 78f)
            cubicTo(mx(s, 24f), 83f, mx(s, 35f), 88f, mx(s, 43f), 93f)
            lineTo(mx(s, 32f), 96f)
            cubicTo(mx(s, 22f), 95f, mx(s, 14f), 92f, mx(s, 10f), 86f)
            close()
        }
    })

    // Clavicular & anterior deltoids
    addAll(leftAndRight(MuscleGroup.SHOULDERS) { s ->
        Path().apply {
            moveTo(mx(s, 34f), 94f)
            cubicTo(mx(s, 47f), 88f, mx(s, 58f), 98f, mx(s, 60f), 116f)
            cubicTo(mx(s, 59f), 129f, mx(s, 51f), 137f, mx(s, 42f), 133f)
            cubicTo(mx(s, 36f), 123f, mx(s, 33f), 110f, mx(s, 34f), 94f)
            close()
        }
    })

    // Pectoralis major (sculpted twin plates with rounded lower fold)
    addAll(leftAndRight(MuscleGroup.CHEST) { s ->
        Path().apply {
            moveTo(mx(s, 2.5f), 96f)
            cubicTo(mx(s, 16f), 95f, mx(s, 29f), 95f, mx(s, 36f), 101f)
            cubicTo(mx(s, 40f), 112f, mx(s, 38f), 128f, mx(s, 32f), 138f)
            cubicTo(mx(s, 21f), 144f, mx(s, 9f), 143f, mx(s, 2.5f), 138f)
            close()
        }
    })

    // Biceps brachii
    addAll(leftAndRight(MuscleGroup.BICEPS) { s ->
        Path().apply {
            moveTo(mx(s, 42f), 133f)
            cubicTo(mx(s, 51f), 135f, mx(s, 59f), 131f, mx(s, 61f), 140f)
            cubicTo(mx(s, 64f), 158f, mx(s, 66f), 175f, mx(s, 60f), 189f)
            cubicTo(mx(s, 54f), 192f, mx(s, 48f), 186f, mx(s, 46f), 174f)
            cubicTo(mx(s, 44f), 160f, mx(s, 42f), 146f, mx(s, 42f), 133f)
            close()
        }
    })

    // Forearms (anterior flexors + brachioradialis)
    addAll(leftAndRight(MuscleGroup.FOREARMS) { s ->
        Path().apply {
            moveTo(mx(s, 51f), 186f)
            cubicTo(mx(s, 58f), 184f, mx(s, 67f), 188f, mx(s, 72f), 201f)
            cubicTo(mx(s, 77f), 216f, mx(s, 80f), 230f, mx(s, 81f), 242f)
            lineTo(mx(s, 72f), 241f)
            cubicTo(mx(s, 65f), 227f, mx(s, 57f), 212f, mx(s, 51f), 186f)
            close()
        }
    })

    // Sculpted rectus abdominis (3 paired segments) + obliques
    listOf(
        142f to 164f,
        165f to 187f,
        188f to 217f
    ).forEachIndexed { idx, (y0, y1) ->
        val wTop = when (idx) {
            0 -> 14.5f
            1 -> 13.5f
            else -> 12f
        }
        val wBot = when (idx) {
            0 -> 13.5f
            1 -> 12.5f
            else -> 7f
        }
        addAll(leftAndRight(MuscleGroup.CORE) { s ->
            Path().apply {
                moveTo(mx(s, 2.2f), y0)
                lineTo(mx(s, wTop), y0 + 2f)
                cubicTo(mx(s, wTop + 1f), (y0 + y1) / 2f, mx(s, wBot + 1f), y1 - 3f, mx(s, wBot), y1)
                lineTo(mx(s, 2.2f), y1 + if (idx == 2) 4f else 0f)
                close()
            }
        })
    }
    // External obliques
    addAll(leftAndRight(MuscleGroup.CORE) { s ->
        Path().apply {
            moveTo(mx(s, 17f), 144f)
            cubicTo(mx(s, 26f), 143f, mx(s, 33f), 139f, mx(s, 35f), 146f)
            cubicTo(mx(s, 32f), 165f, mx(s, 31f), 183f, mx(s, 35f), 203f)
            cubicTo(mx(s, 29f), 213f, mx(s, 21f), 219f, mx(s, 14f), 220f)
            cubicTo(mx(s, 15f), 196f, mx(s, 16f), 170f, mx(s, 17f), 144f)
            close()
        }
    })

    // Hip / pelvis core wedge
    add(MusclePart(MuscleGroup.CORE, Path().apply {
        moveTo(86f, 219f)
        cubicTo(94f, 224f, 106f, 224f, 114f, 219f)
        lineTo(106f, 236f)
        cubicTo(102f, 240f, 98f, 240f, 94f, 236f)
        close()
    }))

    // Quads: Vastus lateralis (outer sweep)
    addAll(leftAndRight(MuscleGroup.QUADS) { s ->
        Path().apply {
            moveTo(mx(s, 34f), 210f)
            cubicTo(mx(s, 44f), 232f, mx(s, 46f), 266f, mx(s, 39f), 300f)
            cubicTo(mx(s, 36f), 313f, mx(s, 33f), 322f, mx(s, 29f), 325f)
            cubicTo(mx(s, 29f), 296f, mx(s, 28f), 262f, mx(s, 24f), 232f)
            close()
        }
    })
    // Quads: Rectus femoris (center teardrop)
    addAll(leftAndRight(MuscleGroup.QUADS) { s ->
        Path().apply {
            moveTo(mx(s, 16f), 224f)
            lineTo(mx(s, 25f), 226f)
            cubicTo(mx(s, 29f), 258f, mx(s, 29f), 292f, mx(s, 25f), 323f)
            cubicTo(mx(s, 21f), 326f, mx(s, 17f), 325f, mx(s, 15f), 318f)
            cubicTo(mx(s, 12f), 288f, mx(s, 12f), 252f, mx(s, 16f), 224f)
            close()
        }
    })
    // Quads: Vastus medialis & adductors (inner teardrop)
    addAll(leftAndRight(MuscleGroup.QUADS) { s ->
        Path().apply {
            moveTo(mx(s, 4f), 236f)
            lineTo(mx(s, 13f), 227f)
            cubicTo(mx(s, 14f), 260f, mx(s, 15f), 294f, mx(s, 16f), 321f)
            cubicTo(mx(s, 11f), 320f, mx(s, 8f), 306f, mx(s, 6f), 288f)
            cubicTo(mx(s, 4f), 268f, mx(s, 3f), 250f, mx(s, 4f), 236f)
            close()
        }
    })

    // Subtle knee cap joints (neutral)
    addAll(leftAndRight(null) { s ->
        Path().apply {
            moveTo(mx(s, 17f), 326f)
            cubicTo(mx(s, 24f), 324f, mx(s, 31f), 327f, mx(s, 32f), 336f)
            cubicTo(mx(s, 30f), 344f, mx(s, 21f), 345f, mx(s, 16f), 341f)
            cubicTo(mx(s, 14f), 336f, mx(s, 15f), 330f, mx(s, 17f), 326f)
            close()
        }
    })

    // Front shins / tibialis (neutral on front)
    addAll(leftAndRight(null) { s ->
        Path().apply {
            moveTo(mx(s, 17f), 343f)
            cubicTo(mx(s, 25f), 345f, mx(s, 33f), 343f, mx(s, 37f), 353f)
            cubicTo(mx(s, 42f), 368f, mx(s, 39f), 390f, mx(s, 34f), 408f)
            lineTo(mx(s, 21f), 408f)
            cubicTo(mx(s, 15f), 388f, mx(s, 13f), 366f, mx(s, 17f), 343f)
            close()
        }
    })

    addAll(handsAndFeet(isFront = true))
}

private fun buildBackAnatomy(): List<MusclePart> = buildList {
    add(symmetricHead())
    add(symmetricNeck())

    // Trapezius & upper rhomboids (full upper-back hood curving cleanly to neck & spine)
    add(MusclePart(MuscleGroup.BACK, Path().apply {
        moveTo(86f, 78f)
        cubicTo(94f, 82f, 106f, 82f, 114f, 78f)
        lineTo(139f, 94f)
        cubicTo(133f, 115f, 121f, 134f, MID_X, 148f)
        cubicTo(79f, 134f, 67f, 115f, 61f, 94f)
        close()
    }))

    // Posterior deltoids (rounded cap sitting flush on traps & upper arm)
    addAll(leftAndRight(MuscleGroup.SHOULDERS) { s ->
        Path().apply {
            moveTo(mx(s, 37f), 94f)
            cubicTo(mx(s, 49f), 89f, mx(s, 59f), 99f, mx(s, 61f), 117f)
            cubicTo(mx(s, 60f), 130f, mx(s, 51f), 136f, mx(s, 41f), 133f)
            cubicTo(mx(s, 35f), 122f, mx(s, 34f), 108f, mx(s, 37f), 94f)
            close()
        }
    })

    // Teres major / infraspinatus & scapular plates filling the trap-to-lat junction cleanly
    addAll(leftAndRight(MuscleGroup.BACK) { s ->
        Path().apply {
            moveTo(mx(s, 14f), 122f)
            lineTo(mx(s, 36f), 96f)
            cubicTo(mx(s, 42f), 109f, mx(s, 43f), 124f, mx(s, 39f), 135f)
            cubicTo(mx(s, 27f), 140f, mx(s, 13f), 146f, mx(s, 2.5f), 150f)
            cubicTo(mx(s, 5f), 139f, mx(s, 9f), 130f, mx(s, 14f), 122f)
            close()
        }
    })

    // Latissimus dorsi (seamless V-taper wings hugging spine & iliac crest)
    addAll(leftAndRight(MuscleGroup.BACK) { s ->
        Path().apply {
            moveTo(mx(s, 39f), 134f)
            cubicTo(mx(s, 44f), 147f, mx(s, 41f), 167f, mx(s, 35f), 184f)
            cubicTo(mx(s, 31f), 196f, mx(s, 26f), 205f, mx(s, 19f), 206f)
            cubicTo(mx(s, 15f), 192f, mx(s, 11f), 174f, mx(s, 4f), 152f)
            cubicTo(mx(s, 15f), 146f, mx(s, 28f), 140f, mx(s, 39f), 134f)
            close()
        }
    })

    // Lower back / erector spinae pillars along spine into sacrum
    addAll(leftAndRight(MuscleGroup.BACK) { s ->
        Path().apply {
            moveTo(mx(s, 2f), 151f)
            cubicTo(mx(s, 9f), 168f, mx(s, 15f), 188f, mx(s, 19f), 206f)
            cubicTo(mx(s, 13f), 209f, mx(s, 7f), 210f, mx(s, 2f), 210f)
            close()
        }
    })

    // Triceps (sculpted lateral & long heads)
    addAll(leftAndRight(MuscleGroup.TRICEPS) { s ->
        Path().apply {
            moveTo(mx(s, 42f), 134f)
            cubicTo(mx(s, 52f), 134f, mx(s, 59f), 133f, mx(s, 61f), 142f)
            cubicTo(mx(s, 64f), 159f, mx(s, 66f), 176f, mx(s, 61f), 190f)
            cubicTo(mx(s, 55f), 193f, mx(s, 48f), 186f, mx(s, 45f), 174f)
            cubicTo(mx(s, 42f), 160f, mx(s, 40f), 147f, mx(s, 42f), 134f)
            close()
        }
    })

    // Forearms (posterior extensors)
    addAll(leftAndRight(MuscleGroup.FOREARMS) { s ->
        Path().apply {
            moveTo(mx(s, 51f), 186f)
            cubicTo(mx(s, 58f), 184f, mx(s, 67f), 189f, mx(s, 72f), 201f)
            cubicTo(mx(s, 77f), 216f, mx(s, 80f), 230f, mx(s, 81f), 242f)
            lineTo(mx(s, 72f), 241f)
            cubicTo(mx(s, 65f), 227f, mx(s, 57f), 212f, mx(s, 51f), 186f)
            close()
        }
    })

    // Glutes (paired sculpted gluteus maximus)
    addAll(leftAndRight(MuscleGroup.GLUTES) { s ->
        Path().apply {
            moveTo(mx(s, 2.2f), 210f)
            cubicTo(mx(s, 13f), 205f, mx(s, 26f), 202f, mx(s, 33f), 210f)
            cubicTo(mx(s, 41f), 224f, mx(s, 41f), 244f, mx(s, 33f), 255f)
            cubicTo(mx(s, 22f), 261f, mx(s, 10f), 259f, mx(s, 2.2f), 248f)
            close()
        }
    })

    // Hamstrings (outer biceps femoris + inner semitendinosus)
    addAll(leftAndRight(MuscleGroup.HAMSTRINGS) { s ->
        Path().apply {
            moveTo(mx(s, 21f), 258f)
            cubicTo(mx(s, 29f), 255f, mx(s, 37f), 252f, mx(s, 41f), 259f)
            cubicTo(mx(s, 43f), 282f, mx(s, 40f), 308f, mx(s, 33f), 328f)
            cubicTo(mx(s, 27f), 329f, mx(s, 23f), 327f, mx(s, 21f), 321f)
            cubicTo(mx(s, 20f), 298f, mx(s, 20f), 278f, mx(s, 21f), 258f)
            close()
        }
    })
    addAll(leftAndRight(MuscleGroup.HAMSTRINGS) { s ->
        Path().apply {
            moveTo(mx(s, 4f), 252f)
            cubicTo(mx(s, 11f), 257f, mx(s, 17f), 259f, mx(s, 20f), 259f)
            cubicTo(mx(s, 20f), 280f, mx(s, 20f), 302f, mx(s, 18f), 324f)
            cubicTo(mx(s, 12f), 324f, mx(s, 8f), 312f, mx(s, 6f), 292f)
            cubicTo(mx(s, 4f), 276f, mx(s, 3f), 262f, mx(s, 4f), 252f)
            close()
        }
    })

    // Back of knee crease (neutral)
    addAll(leftAndRight(null) { s ->
        Path().apply {
            moveTo(mx(s, 16f), 327f)
            lineTo(mx(s, 33f), 329f)
            lineTo(mx(s, 34f), 341f)
            lineTo(mx(s, 16f), 341f)
            close()
        }
    })

    // Calves (sculpted twin gastrocnemius heads + Achilles taper)
    addAll(leftAndRight(MuscleGroup.CALVES) { s ->
        Path().apply {
            moveTo(mx(s, 25f), 342f)
            cubicTo(mx(s, 32f), 343f, mx(s, 39f), 348f, mx(s, 41f), 362f)
            cubicTo(mx(s, 42f), 379f, mx(s, 37f), 395f, mx(s, 34f), 408f)
            lineTo(mx(s, 26f), 408f)
            cubicTo(mx(s, 26f), 386f, mx(s, 26f), 364f, mx(s, 25f), 342f)
            close()
        }
    })
    addAll(leftAndRight(MuscleGroup.CALVES) { s ->
        Path().apply {
            moveTo(mx(s, 15f), 344f)
            lineTo(mx(s, 24f), 342f)
            cubicTo(mx(s, 25f), 364f, mx(s, 25f), 386f, mx(s, 25f), 408f)
            lineTo(mx(s, 20f), 408f)
            cubicTo(mx(s, 15f), 392f, mx(s, 12f), 373f, mx(s, 15f), 344f)
            close()
        }
    })

    addAll(handsAndFeet(isFront = false))
}

private fun hitTestAnatomy(vx: Float, vy: Float, isFront: Boolean): MuscleGroup? {
    val dx = kotlin.math.abs(vx - MID_X)
    return when {
        // Shoulders & upper traps
        vy in 76f..136f && dx in 33f..64f -> MuscleGroup.SHOULDERS
        !isFront && vy in 76f..120f && dx <= 36f -> MuscleGroup.BACK
        // Upper arms
        vy in 132f..192f && dx in 40f..68f ->
            if (isFront) MuscleGroup.BICEPS else MuscleGroup.TRICEPS
        // Forearms
        vy in 186f..246f && dx in 50f..85f -> MuscleGroup.FOREARMS
        // Chest vs upper back
        vy in 92f..145f && dx <= 36f ->
            if (isFront) MuscleGroup.CHEST else MuscleGroup.BACK
        // Core vs lower back
        vy in 143f..208f && dx <= 36f ->
            if (isFront) MuscleGroup.CORE else MuscleGroup.BACK
        // Pelvis / glutes
        vy in 204f..258f && dx <= 42f ->
            if (isFront) MuscleGroup.CORE else MuscleGroup.GLUTES
        // Quads / hamstrings
        vy in 226f..332f && dx in 2f..48f ->
            if (isFront) MuscleGroup.QUADS else MuscleGroup.HAMSTRINGS
        // Calves (back selectable)
        !isFront && vy in 340f..412f && dx in 10f..45f -> MuscleGroup.CALVES
        else -> null
    }
}
