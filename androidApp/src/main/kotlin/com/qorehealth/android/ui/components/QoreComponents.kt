package com.qorehealth.android.ui.components

import android.app.Activity
import android.view.Window
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.SleepStageSegment
import com.qorehealth.core.domain.model.SleepStageType
import com.qorehealth.core.domain.model.TimeRange
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Signature Material 3 Expressive soft-scalloped "cookie" shape used for hero
 * badges (Sleep Score, trophy badge, connected device halo).
 */
class ScallopCookieShape(
    private val lobes: Int = 9,
    private val depthFraction: Float = 0.09f
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = minOf(cx, cy)
        val path = Path()
        val steps = 120
        for (i in 0..steps) {
            val angle = (i.toFloat() / steps) * (2.0 * PI)
            val r = maxR * (1f - depthFraction + depthFraction * cos(lobes * angle).toFloat())
            val x = cx + r * cos(angle).toFloat()
            val y = cy + r * sin(angle).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

/**
 * Tonal M3 Expressive card with tactile spring press-scale feedback and zero harsh borders.
 */
@Composable
fun QoreCard(
    modifier: Modifier = Modifier,
    containerColor: Color = QoreTheme.colors.card,
    shape: Shape = RoundedCornerShape(26.dp),
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.988f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "cardScale"
    )
    Surface(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick)
                } else Modifier
            ),
        shape = shape,
        color = containerColor,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

enum class ToastTone {
    INFO,
    SUCCESS,
    ERROR
}

data class QoreToastMessage(
    val id: Long = System.nanoTime(),
    val text: String,
    val tone: ToastTone = ToastTone.INFO,
    val durationMs: Long = 2_800L
)

/**
 * Material 3 Expressive floating pill toast.
 * Replaces generic boxy snackbars with a tactile rounded pill, a scalloped
 * tone icon badge, high-contrast colors, and tap-to-dismiss interaction.
 */
/**
 * Material 3 Expressive bottom sheet wrapper that keeps status bar and navigation bar icon
 * polarity synced to Qore's active Light/Dark theme inside the sheet's Dialog Window,
 * fixing white-on-light status bar icons in Light Mode.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QoreModalBottomSheet(
    onDismissRequest: () -> Unit,
    containerColor: Color = QoreTheme.colors.surfaceLow,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = QoreTheme.colors
    val isDark = colors.canvas.red * 0.299f + colors.canvas.green * 0.587f + colors.canvas.blue * 0.114f < 0.5f
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = containerColor,
        modifier = Modifier.statusBarsPadding()
    ) {
        val view = LocalView.current
        SideEffect {
            val window: Window? = (view.parent as? DialogWindowProvider)?.window
                ?: (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
            }
        }
        content()
    }
}

@Composable
fun ExpressiveFloatingToast(
    toast: QoreToastMessage,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = QoreTheme.colors
    val container = when (toast.tone) {
        ToastTone.SUCCESS -> colors.cardTintedMint
        ToastTone.ERROR -> colors.cardTintedRose
        ToastTone.INFO -> colors.heroCardBg
    }
    val content = when (toast.tone) {
        ToastTone.SUCCESS -> colors.onCardMint
        ToastTone.ERROR -> colors.onCardRose
        ToastTone.INFO -> colors.heroCardText
    }
    val badgeBg = when (toast.tone) {
        ToastTone.SUCCESS -> colors.positiveGreen
        ToastTone.ERROR -> colors.heartAccent
        ToastTone.INFO -> colors.accentPrimary
    }
    val badgeIcon = when (toast.tone) {
        ToastTone.SUCCESS -> Icons.Rounded.Check
        ToastTone.ERROR -> Icons.Rounded.ErrorOutline
        ToastTone.INFO -> Icons.Rounded.AutoAwesome
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(ExpressiveShapes.Pill)
            .clickable(onClick = onDismiss),
        shape = ExpressiveShapes.Pill,
        color = container,
        border = BorderStroke(1.dp, content.copy(alpha = 0.08f)),
        shadowElevation = 10.dp
    ) {
        Row(
            modifier = Modifier.padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(ScallopCookieShape(lobes = 8, depthFraction = 0.09f))
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = badgeIcon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = toast.text,
                style = MaterialTheme.typography.labelLarge,
                color = content,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(content.copy(alpha = 0.08f))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss",
                    tint = content.copy(alpha = 0.8f),
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

/**
 * Authentic Material 3 Expressive connected button group:
 * unselected items use crisp tight corners, while the active selection morphs
 * smoothly into a bold full pill with spring physics.
 */
@Composable
fun ExpressiveConnectedButtonGroup(
    selected: TimeRange,
    onSelect: (TimeRange) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = QoreTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        TimeRange.entries.forEachIndexed { idx, range ->
            val isSelected = range == selected
            val label = when (range) {
                TimeRange.DAY -> "Day"
                TimeRange.WEEK -> "Week"
                TimeRange.MONTH -> "Month"
            }
            val innerRadius by animateDpAsState(
                targetValue = if (isSelected) 24.dp else 8.dp,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "segInnerRadius"
            )
            val startRadius = if (idx == 0) 24.dp else innerRadius
            val endRadius = if (idx == TimeRange.entries.lastIndex) 24.dp else innerRadius
            val shape = RoundedCornerShape(
                topStart = startRadius,
                bottomStart = startRadius,
                topEnd = endRadius,
                bottomEnd = endRadius
            )
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) colors.accentPrimary else colors.surfaceContainer,
                animationSpec = tween(220),
                label = "segBg"
            )
            val fgColor by animateColorAsState(
                targetValue = if (isSelected) colors.onAccentPrimary else colors.textPrimary,
                animationSpec = tween(220),
                label = "segFg"
            )

            Box(
                modifier = Modifier
                    .weight(if (isSelected) 1.22f else 1f)
                    .height(46.dp)
                    .clip(shape)
                    .background(bgColor)
                    .clickable { onSelect(range) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = fgColor
                )
            }
        }
    }
}

/**
 * Signature Material 3 Expressive wavy circular progress indicator with animated
 * sine waveform along the active progress arc and clean track gap separation.
 */
@Composable
fun ExpressiveWavyCircularProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 200.dp,
    strokeWidth: Dp = 14.dp,
    waveAmplitude: Dp = 4.dp,
    waveCount: Int = 10,
    trackColor: Color = QoreTheme.colors.accentSoft,
    progressColor: Color = QoreTheme.colors.accentPrimary,
    centerContent: @Composable () -> Unit
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "wavyRingProgress"
    )
    val inf = rememberInfiniteTransition(label = "wavyPhase")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "phase"
    )

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val ampPx = if (animatedProgress > 0.01f) waveAmplitude.toPx() else 0f
            val baseRadius = (this.size.minDimension / 2f) - strokePx - ampPx
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val gapDeg = 14f

            // Remaining track arc
            val activeSweep = animatedProgress * 360f
            val trackStart = -90f + activeSweep + if (activeSweep in 1f..355f) gapDeg else 0f
            val trackSweep = (360f - activeSweep - if (activeSweep in 1f..355f) gapDeg * 2f else 0f).coerceAtLeast(0f)
            if (trackSweep > 1f) {
                drawArc(
                    color = trackColor,
                    startAngle = trackStart,
                    sweepAngle = trackSweep,
                    useCenter = false,
                    topLeft = Offset(cx - baseRadius, cy - baseRadius),
                    size = Size(baseRadius * 2f, baseRadius * 2f),
                    style = Stroke(width = strokePx * 0.78f, cap = StrokeCap.Round)
                )
            }

            // Active wavy progress arc
            if (activeSweep > 0.5f) {
                val path = Path()
                val samples = (activeSweep * 1.4f).toInt().coerceAtLeast(16)
                for (i in 0..samples) {
                    val t = i.toFloat() / samples
                    val deg = -90.0 + activeSweep * t
                    val rad = deg * PI / 180.0
                    val wave = sin(waveCount * rad + phase).toFloat() * ampPx
                    val r = baseRadius + wave
                    val x = cx + r * cos(rad).toFloat()
                    val y = cy + r * sin(rad).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = progressColor,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        centerContent()
    }
}

/**
 * Signature Material 3 Expressive wavy horizontal progress bar.
 */
@Composable
fun ExpressiveWavyLinearProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 18.dp,
    trackColor: Color = QoreTheme.colors.accentSoft,
    progressColor: Color = QoreTheme.colors.accentPrimary
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "linearWavy"
    )
    val inf = rememberInfiniteTransition(label = "linPhase")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "lphase"
    )
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val midY = size.height / 2f
        val strokePx = 6.dp.toPx()
        val amp = 3.5.dp.toPx()
        val activeEnd = size.width * animated
        val gap = 10.dp.toPx()

        if (activeEnd > strokePx) {
            val path = Path()
            val samples = (activeEnd / 4f).toInt().coerceAtLeast(10)
            for (i in 0..samples) {
                val x = (i.toFloat() / samples) * activeEnd
                val y = midY + sin((x / 24.dp.toPx()) * 2.0 * PI + phase).toFloat() * amp
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = progressColor, style = Stroke(width = strokePx, cap = StrokeCap.Round))
        }
        val trackStart = (activeEnd + gap).coerceAtLeast(0f)
        if (size.width - trackStart > strokePx) {
            drawLine(
                color = trackColor,
                start = Offset(trackStart, midY),
                end = Offset(size.width, midY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
        }
    }
}

data class BarDatum(
    val label: String,
    val value: Float,
    val highlight: Boolean = false,
    val detailLabel: String = label,
    val valueText: String? = null
)

@Composable
fun ExpressiveBarChart(
    data: List<BarDatum>,
    modifier: Modifier = Modifier,
    barColor: Color = QoreTheme.colors.accentPrimary.copy(alpha = 0.40f),
    highlightColor: Color = QoreTheme.colors.accentPrimary,
    trackColor: Color = QoreTheme.colors.surfaceHigh.copy(alpha = 0.65f),
    height: Dp = 140.dp,
    formatValue: (Float) -> String = { it.roundToInt().toString() }
) {
    val maxVal = (data.maxOfOrNull { it.value } ?: 1f).coerceAtLeast(1f)
    val haptics = LocalHapticFeedback.current
    var selectedIdx by remember(data) { mutableStateOf<Int?>(null) }

    fun indexForX(x: Float, widthPx: Float): Int? {
        if (data.isEmpty() || widthPx <= 0f) return null
        return ((x / widthPx) * data.size).toInt().coerceIn(0, data.lastIndex)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        selectedIdx?.let { idx ->
            val d = data.getOrNull(idx)
            if (d != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = ExpressiveShapes.Pill,
                        color = highlightColor.copy(alpha = 0.14f)
                    ) {
                        val lbl = d.detailLabel.ifBlank { d.label }
                        val valStr = d.valueText ?: formatValue(d.value)
                        Text(
                            text = if (lbl.isNotBlank()) "$lbl · $valStr" else valStr,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = highlightColor,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .pointerInput(data) {
                    detectTapGestures { offset ->
                        val hit = indexForX(offset.x, size.width.toFloat())
                        selectedIdx = if (hit == selectedIdx) null else hit
                        if (hit != null) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
                .pointerInput(data) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            val hit = indexForX(offset.x, size.width.toFloat())
                            if (hit != null && hit != selectedIdx) {
                                selectedIdx = hit
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onHorizontalDrag = { change, _ ->
                            val hit = indexForX(change.position.x, size.width.toFloat())
                            if (hit != null && hit != selectedIdx) {
                                selectedIdx = hit
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    )
                }
        ) {
            if (data.isEmpty()) return@Canvas
            val count = data.size
            val slot = size.width / count
            val barWidth = (slot * 0.56f).coerceAtLeast(8f).coerceAtMost(36f)
            val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

            data.forEachIndexed { idx, datum ->
                val isSelected = selectedIdx == idx
                val x = idx * slot + (slot - barWidth) / 2f
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = corner
                )
                val barHeight = (datum.value / maxVal) * size.height
                if (barHeight > 0f) {
                    val drawColor = when {
                        isSelected -> highlightColor
                        selectedIdx != null -> barColor.copy(alpha = 0.35f)
                        datum.highlight -> highlightColor
                        else -> barColor
                    }
                    drawRoundRect(
                        color = drawColor,
                        topLeft = Offset(x, size.height - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = corner
                    )
                    if ((datum.highlight || isSelected) && barHeight > 22f) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.92f),
                            radius = (barWidth * 0.17f).coerceAtLeast(3f),
                            center = Offset(x + barWidth / 2f, size.height - barHeight + barWidth * 0.45f)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            data.forEachIndexed { idx, datum ->
                val active = selectedIdx == idx || (selectedIdx == null && datum.highlight)
                Text(
                    text = datum.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold
                    ),
                    color = if (active) highlightColor else QoreTheme.colors.textSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun ExpressiveHeartCurveChart(
    values: List<Float>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    lineColor: Color = QoreTheme.colors.heartAccent,
    height: Dp = 166.dp,
    pointLabels: List<String> = emptyList(),
    formatValue: (Float) -> String = { "${it.roundToInt()} bpm" }
) {
    val haptics = LocalHapticFeedback.current
    var scrubbedIdx by remember(values) { mutableStateOf<Int?>(null) }

    fun indexForX(x: Float, widthPx: Float): Int? {
        if (values.size < 2 || widthPx <= 0f) return null
        val frac = (x / widthPx).coerceIn(0f, 1f)
        return (frac * values.lastIndex).roundToInt().coerceIn(0, values.lastIndex)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        scrubbedIdx?.let { idx ->
            val v = values.getOrNull(idx)
            if (v != null) {
                val pLabel = pointLabels.getOrNull(idx).orEmpty()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = ExpressiveShapes.Pill,
                        color = lineColor.copy(alpha = 0.14f)
                    ) {
                        val text = if (pLabel.isNotBlank()) "$pLabel · ${formatValue(v)}" else formatValue(v)
                        Text(
                            text = text,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = lineColor,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .pointerInput(values) {
                    detectTapGestures { offset ->
                        val hit = indexForX(offset.x, size.width.toFloat())
                        scrubbedIdx = if (hit == scrubbedIdx) null else hit
                        if (hit != null) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
                .pointerInput(values) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            val hit = indexForX(offset.x, size.width.toFloat())
                            if (hit != null && hit != scrubbedIdx) {
                                scrubbedIdx = hit
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onHorizontalDrag = { change, _ ->
                            val hit = indexForX(change.position.x, size.width.toFloat())
                            if (hit != null && hit != scrubbedIdx) {
                                scrubbedIdx = hit
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    )
                }
        ) {
            if (values.size < 2) return@Canvas
            val minRaw = values.minOrNull() ?: 40f
            val maxRaw = values.maxOrNull() ?: 120f
            val pad = ((maxRaw - minRaw) * 0.18f).coerceAtLeast(3f)
            val minV = minRaw - pad
            val maxV = maxRaw + pad
            val span = (maxV - minV).coerceAtLeast(1f)
            val stepX = size.width / (values.size - 1)

            val points = values.mapIndexed { idx, v ->
                Offset(idx * stepX, size.height - ((v - minV) / span) * size.height)
            }

            // Soft tonal guide lines
            for (i in 0..2) {
                val y = size.height * (i / 2f)
                drawLine(
                    color = lineColor.copy(alpha = 0.16f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val linePath = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 0 until points.lastIndex) {
                    val p0 = points[i]
                    val p1 = points[i + 1]
                    val midX = (p0.x + p1.x) / 2f
                    cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                }
            }
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(points.last().x, size.height)
                lineTo(points.first().x, size.height)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.0f))
                )
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
            )

            // Active scrubbed point vertical guide or peak callout ring
            val focusIdx = scrubbedIdx ?: (values.indices.maxByOrNull { values[it] } ?: points.lastIndex)
            val focus = points[focusIdx]
            if (scrubbedIdx != null) {
                drawLine(
                    color = lineColor.copy(alpha = 0.40f),
                    start = Offset(focus.x, 0f),
                    end = Offset(focus.x, size.height),
                    strokeWidth = 1.5.dp.toPx()
                )
            }
            drawCircle(color = lineColor.copy(alpha = 0.24f), radius = 12.dp.toPx(), center = focus)
            drawCircle(color = Color.White, radius = 6.5.dp.toPx(), center = focus)
            drawCircle(color = lineColor, radius = 4.dp.toPx(), center = focus)
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            labels.forEach { label ->
                Text(label, style = MaterialTheme.typography.labelSmall, color = QoreTheme.colors.textSecondary)
            }
        }
    }
}

@Composable
fun ExpressiveSparkline(
    values: List<Float>,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val minV = values.minOrNull() ?: 0f
        val maxV = values.maxOrNull() ?: 1f
        val span = (maxV - minV).coerceAtLeast(1f)
        val dotR = 4.dp.toPx()
        val padY = 6.dp.toPx()
        val usableW = (size.width - dotR * 2f).coerceAtLeast(1f)
        val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
        val stepX = usableW / (values.size - 1)
        val points = values.mapIndexed { idx, v ->
            Offset(
                x = dotR + idx * stepX,
                y = size.height - padY - ((v - minV) / span) * usableH
            )
        }
        val linePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 0 until points.lastIndex) {
                val p0 = points[i]
                val p1 = points[i + 1]
                val midX = (p0.x + p1.x) / 2f
                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
            }
        }
        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(points.last().x, size.height)
            lineTo(points.first().x, size.height)
            close()
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(color.copy(alpha = 0.24f), color.copy(alpha = 0f))
            )
        )
        drawPath(
            path = linePath,
            color = color,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )
        val last = points.last()
        drawCircle(color = color.copy(alpha = 0.24f), radius = 7.dp.toPx(), center = last)
        drawCircle(color = color, radius = dotR, center = last)
    }
}

@Composable
fun ExpressiveHypnogram(
    segments: List<SleepStageSegment>,
    startLabel: String,
    endLabel: String,
    modifier: Modifier = Modifier
) {
    val colors = QoreTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surfaceContainer.copy(alpha = 0.7f))
        ) {
            if (segments.isEmpty()) return@Canvas
            val minT = segments.minOf { it.startEpochMs }
            val maxT = segments.maxOf { it.endEpochMs }
            val span = (maxT - minT).coerceAtLeast(1L).toFloat()

            segments.forEach { seg ->
                val x0 = ((seg.startEpochMs - minT).toFloat() / span) * size.width
                val x1 = ((seg.endEpochMs - minT).toFloat() / span) * size.width
                val w = (x1 - x0).coerceAtLeast(4f)
                val (color, topFrac, heightFrac) = when (seg.stage) {
                    SleepStageType.AWAKE -> Triple(colors.sleepAwake, 0.08f, 0.22f)
                    SleepStageType.REM -> Triple(colors.sleepRem, 0.24f, 0.30f)
                    SleepStageType.LIGHT -> Triple(colors.sleepLight, 0.44f, 0.36f)
                    SleepStageType.DEEP -> Triple(colors.sleepDeep, 0.62f, 0.38f)
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x0, size.height * topFrac),
                    size = Size(w, size.height * heightFrac),
                    cornerRadius = CornerRadius(10f, 10f)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(startLabel, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Text(endLabel, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
        }
    }
}

/**
 * Connected Material 3 Expressive list row — outer rows get 26.dp corners,
 * inner rows get 6.dp corners, separated by a crisp 2.dp tonal canvas gap.
 */
@Composable
fun ExpressiveGroupRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    trailingText: String? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    index: Int,
    totalCount: Int,
    iconBgColor: Color = QoreTheme.colors.cardTintedLavender,
    iconTint: Color = QoreTheme.colors.accentPrimary,
    titleColor: Color = QoreTheme.colors.textPrimary,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    val colors = QoreTheme.colors
    val shape = when {
        totalCount == 1 -> ExpressiveShapes.GroupSingle
        index == 0 -> ExpressiveShapes.GroupTop
        index == totalCount - 1 -> ExpressiveShapes.GroupBottom
        else -> ExpressiveShapes.GroupMiddle
    }
    val contentAlpha = if (enabled) 1f else 0.46f

    Surface(
        shape = shape,
        color = colors.card,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (enabled && onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(iconBgColor.copy(alpha = iconBgColor.alpha * contentAlpha)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint.copy(alpha = contentAlpha),
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                    color = titleColor.copy(alpha = contentAlpha)
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary.copy(alpha = contentAlpha)
                    )
                }
            }
            when {
                trailingContent != null -> trailingContent()
                trailingText != null -> Text(
                    text = trailingText,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary.copy(alpha = contentAlpha)
                )
                enabled && onClick != null -> Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = colors.textSecondary
                )
            }
        }
    }
}

/**
 * Screenless wearable visual inside a slowly drifting Material 3 scalloped halo.
 */
@Composable
fun ScreenlessBandHero(
    isConnected: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = QoreTheme.colors
    val inf = rememberInfiniteTransition(label = "haloRotate")
    val angle by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(60000, easing = LinearEasing), RepeatMode.Restart),
        label = "rot"
    )
    val haloColor = if (isConnected) colors.cardTintedMint else colors.cardTintedLavender
    val ledColor = if (isConnected) colors.positiveGreen else Color(0xFF7D7898)

    Canvas(modifier = modifier.size(168.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = minOf(cx, cy) * 0.94f

        // Rotating scalloped M3 Expressive halo
        rotate(degrees = angle, pivot = Offset(cx, cy)) {
            val path = Path()
            val lobes = 10
            val steps = 120
            for (i in 0..steps) {
                val a = (i.toFloat() / steps) * 2.0 * PI
                val r = maxR * (0.91f + 0.08f * cos(lobes * a).toFloat())
                val x = cx + r * cos(a).toFloat()
                val y = cy + r * sin(a).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, color = haloColor)
        }

        // Nylon velcro strap loop
        drawRoundRect(
            color = Color(0xFF34304C),
            topLeft = Offset(cx - 28.dp.toPx(), cy - 60.dp.toPx()),
            size = Size(56.dp.toPx(), 120.dp.toPx()),
            cornerRadius = CornerRadius(28.dp.toPx(), 28.dp.toPx())
        )
        drawRoundRect(
            color = Color(0xFF151226),
            topLeft = Offset(cx - 14.dp.toPx(), cy - 46.dp.toPx()),
            size = Size(28.dp.toPx(), 92.dp.toPx()),
            cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
        )
        // Polycarbonate screenless tracker pod
        drawRoundRect(
            color = Color(0xFF201D33),
            topLeft = Offset(cx - 24.dp.toPx(), cy - 33.dp.toPx()),
            size = Size(48.dp.toPx(), 66.dp.toPx()),
            cornerRadius = CornerRadius(15.dp.toPx(), 15.dp.toPx())
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.09f),
            topLeft = Offset(cx - 17.dp.toPx(), cy - 23.dp.toPx()),
            size = Size(34.dp.toPx(), 46.dp.toPx()),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
        )
        // Status LED
        drawCircle(color = ledColor.copy(alpha = 0.35f), radius = 7.dp.toPx(), center = Offset(cx, cy + 19.dp.toPx()))
        drawCircle(color = ledColor, radius = 3.5.dp.toPx(), center = Offset(cx, cy + 19.dp.toPx()))
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = QoreTheme.colors
    QoreCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = colors.card,
        shape = RoundedCornerShape(30.dp),
        contentPadding = 22.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(ScallopCookieShape(lobes = 8, depthFraction = 0.09f))
                    .background(colors.cardTintedLavender),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.accentPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onAction,
                    shape = ExpressiveShapes.Pill,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary)
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
            color = QoreTheme.colors.textPrimary
        )
        if (actionLabel != null && onAction != null) {
            Surface(
                shape = ExpressiveShapes.Pill,
                color = QoreTheme.colors.cardTintedLavender,
                modifier = Modifier
                    .clip(ExpressiveShapes.Pill)
                    .clickable(onClick = onAction)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = QoreTheme.colors.onCardLavender,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}
