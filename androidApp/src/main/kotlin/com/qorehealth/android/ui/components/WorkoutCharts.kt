package com.qorehealth.android.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.ExerciseHistoryPoint
import com.qorehealth.core.domain.model.WeightUnit
import com.qorehealth.core.domain.usecase.GymMath

/**
 * Pure Compose strength progression curve plotting real estimated 1RM across logged sessions.
 */
@Composable
fun StrengthCurveCanvas(
    points: List<ExerciseHistoryPoint>,
    unit: WeightUnit,
    modifier: Modifier = Modifier
) {
    val colors = QoreTheme.colors
    if (points.size < 2) return

    val values = points.map { GymMath.kgToDisplay(it.bestEstimated1RmKg, unit).toFloat() }
    val minV = values.minOrNull() ?: 0f
    val maxV = values.maxOrNull() ?: 1f
    val span = (maxV - minV).coerceAtLeast(1f)
    val lineColor = colors.accentPrimary

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = colors.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Est. 1RM trend", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                Text(
                    "${GymMath.formatWeightWithUnit(points.first().bestEstimated1RmKg, unit)} -> ${GymMath.formatWeightWithUnit(points.last().bestEstimated1RmKg, unit)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = colors.accentPrimary
                )
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
            ) {
                val padX = 14f
                val padY = 14f
                val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
                val path = Path()
                values.forEachIndexed { i, v ->
                    val x = padX + (i.toFloat() / (values.size - 1).toFloat()) * usableW
                    val y = padY + (1f - ((v - minV) / span)) * usableH
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = lineColor,
                    style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                values.forEachIndexed { i, v ->
                    val x = padX + (i.toFloat() / (values.size - 1).toFloat()) * usableW
                    val y = padY + (1f - ((v - minV) / span)) * usableH
                    drawCircle(color = lineColor, radius = if (i == values.lastIndex) 10f else 6f, center = Offset(x, y))
                }
            }
        }
    }
}
