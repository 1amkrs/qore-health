package com.qorehealth.android.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.AwardBadge
import com.qorehealth.core.domain.model.AwardCategory
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class MedalTier(
    val label: String,
    val shaderIndex: Float,
    val highlight: Color,
    val mid: Color,
    val shadow: Color,
    val edgeDark: Color,
    val inkOnFace: Color,
    val accentHex: String
) {
    BRONZE(
        label = "BRONZE",
        shaderIndex = 0f,
        highlight = Color(0xFFF6C9A2),
        mid = Color(0xFFBC7446),
        shadow = Color(0xFF6B3A1D),
        edgeDark = Color(0xFF3E1F0D),
        inkOnFace = Color(0xFF2D1406),
        accentHex = "#C97D4C"
    ),
    SILVER(
        label = "SILVER",
        shaderIndex = 1f,
        highlight = Color(0xFFF5F8FD),
        mid = Color(0xFFA7B3C7),
        shadow = Color(0xFF5A6577),
        edgeDark = Color(0xFF323945),
        inkOnFace = Color(0xFF1E242E),
        accentHex = "#B4C0D4"
    ),
    GOLD(
        label = "GOLD",
        shaderIndex = 2f,
        highlight = Color(0xFFFFF0A8),
        mid = Color(0xFFD69A2B),
        shadow = Color(0xFF7D520A),
        edgeDark = Color(0xFF472C02),
        inkOnFace = Color(0xFF352002),
        accentHex = "#E5AE3D"
    ),
    PLATINUM(
        label = "PLATINUM",
        shaderIndex = 3f,
        highlight = Color(0xFFF5EEFF),
        mid = Color(0xFF8C7EE6),
        shadow = Color(0xFF3B356E),
        edgeDark = Color(0xFF1D193A),
        inkOnFace = Color(0xFF171230),
        accentHex = "#9D8CFF"
    )
}

fun medalTierFor(badge: AwardBadge): MedalTier = when (badge.id) {
    "sessions-100", "sets-1000", "vol-100t" -> MedalTier.PLATINUM
    "sessions-50", "sets-500", "vol-50t", "streak-30", "pr-10" -> MedalTier.GOLD
    "sessions-5", "sessions-25", "sets-100", "vol-10t", "streak-7" -> MedalTier.SILVER
    else -> MedalTier.BRONZE
}

fun medalIconFor(badge: AwardBadge): ImageVector = when (badge.id) {
    "first-session" -> Icons.Rounded.PlayArrow
    "sessions-100" -> Icons.Rounded.MilitaryTech
    "vol-10t", "vol-50t", "vol-100t" -> Icons.Rounded.WorkspacePremium
    "body-1" -> Icons.Rounded.MonitorWeight
    "recovery-1" -> Icons.Rounded.SelfImprovement
    "journal-1" -> Icons.Rounded.Book
    else -> when (badge.category) {
        AwardCategory.SESSIONS -> Icons.Rounded.FitnessCenter
        AwardCategory.VOLUME -> Icons.Rounded.Bolt
        AwardCategory.CONSISTENCY -> Icons.Rounded.LocalFireDepartment
        AwardCategory.RECORDS -> Icons.Rounded.EmojiEvents
        AwardCategory.EXPLORE -> Icons.Rounded.AutoAwesome
    }
}

/**
 * Clean-room AGSL shader for Android 13+ brushed radial metal, specular tilt reflection,
 * diagonal sheen sweep, bevel lighting, and subtle prism iridescence on Platinum medals.
 */
private const val MEDAL_AGSL_SRC = """
uniform float2 uSize;
uniform float2 uTilt;
uniform float uTime;
uniform float uTier;
uniform float uLocked;
uniform float4 uHighlight;
uniform float4 uMid;
uniform float4 uShadow;

half4 main(float2 fragCoord) {
    float2 uv = (fragCoord - 0.5 * uSize) / max(min(uSize.x, uSize.y), 1.0);
    float r = length(uv);
    float ang = atan(uv.y, uv.x);

    // Subtle radial lathe brushing + directional micro grain
    float grain = 0.035 * sin(r * 195.0) + 0.02 * sin(ang * 28.0 + r * 24.0);

    // Light vector driven by current 3D tilt angle
    float2 lightPos = float2(-0.28 + uTilt.x * 0.55, -0.32 + uTilt.y * 0.55);
    float dLight = length(uv - lightPos);
    float spec = pow(clamp(1.0 - dLight * 1.18, 0.0, 1.0), 2.3);

    // Sweeping specular gleam ribbon across coin face
    float sweepCoord = uv.x * 0.78 + uv.y * 0.62 - (sin(uTime * 1.15) * 0.62 + uTilt.x * 0.35);
    float gleam = exp(-sweepCoord * sweepCoord * 24.0) * (uLocked > 0.5 ? 0.14 : 0.42);

    // Raised outer lip & inner recessed face shading
    float bevel = smoothstep(0.37, 0.47, r) * 0.32 * (uv.x * lightPos.x + uv.y * lightPos.y < 0.0 ? 1.0 : -0.8);
    float rimShadow = smoothstep(0.42, 0.51, r) * 0.36;

    float baseT = clamp(0.48 + (uv.x * 0.55 + uv.y * 0.55) * 0.55 + grain, 0.0, 1.0);
    float3 metal = mix(uHighlight.rgb, uShadow.rgb, baseT);
    metal = mix(metal, uMid.rgb, 0.35);

    // Subtle holographic prism shimmer for Platinum tier when unlocked
    if (uTier > 2.5 && uLocked < 0.5) {
        float irid = 0.5 + 0.5 * sin(ang * 2.0 + uTilt.x * 4.2 + uTilt.y * 3.1 + uTime * 1.4);
        float3 prism = mix(float3(0.45, 0.85, 0.98), float3(0.95, 0.55, 0.92), irid);
        metal = mix(metal, prism, 0.24 * (0.35 + spec));
    }

    metal += uHighlight.rgb * (spec * (uLocked > 0.5 ? 0.18 : 0.46) + gleam + max(bevel, 0.0));
    metal -= uShadow.rgb * (rimShadow + max(-bevel, 0.0) * 0.5);

    // Soft desaturated slate cast when locked
    if (uLocked > 0.5) {
        float lum = dot(metal, float3(0.299, 0.587, 0.114));
        metal = mix(float3(lum), metal, 0.18) * 0.62;
    }

    return half4(clamp(metal, 0.0, 1.0), 1.0);
}
"""

/**
 * Compact scalloped metallic medallion coin used inside the Awards grid.
 */
@Composable
fun MedalCoinBadge(
    badge: AwardBadge,
    size: Dp = 46.dp,
    modifier: Modifier = Modifier
) {
    val colors = QoreTheme.colors
    val tier = remember(badge.id) { medalTierFor(badge) }
    val icon = remember(badge.id) { medalIconFor(badge) }
    val shape = remember { ScallopCookieShape(lobes = 10, depthFraction = 0.065f) }
    val progress = if (badge.target > 0) (badge.current.toFloat() / badge.target.toFloat()).coerceIn(0f, 1f) else 0f

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        // Extruded drop rim
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer { translationY = 2.dp.toPx() }
                .clip(shape)
                .background(if (badge.unlocked) tier.edgeDark else colors.surfaceHighest)
        )
        // Metallic face
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(
                    if (badge.unlocked) {
                        Brush.linearGradient(
                            colors = listOf(tier.highlight, tier.mid, tier.shadow),
                            start = Offset.Zero,
                            end = Offset(120f, 120f)
                        )
                    } else {
                        Brush.linearGradient(
                            colors = listOf(colors.surfaceContainer, colors.surfaceHighest),
                            start = Offset.Zero,
                            end = Offset(120f, 120f)
                        )
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = this.size.minDimension * 0.36f
                if (badge.unlocked) {
                    drawCircle(
                        color = tier.inkOnFace.copy(alpha = 0.22f),
                        radius = r,
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                    drawArc(
                        color = Color.White.copy(alpha = 0.55f),
                        startAngle = -145f,
                        sweepAngle = 72f,
                        useCenter = false,
                        topLeft = Offset(center.x - r, center.y - r),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                    )
                } else {
                    drawCircle(
                        color = colors.textSecondary.copy(alpha = 0.16f),
                        radius = r,
                        style = Stroke(width = 2.2.dp.toPx())
                    )
                    if (progress > 0f) {
                        drawArc(
                            color = tier.mid.copy(alpha = 0.85f),
                            startAngle = -90f,
                            sweepAngle = progress * 360f,
                            useCenter = false,
                            topLeft = Offset(center.x - r, center.y - r),
                            size = Size(r * 2f, r * 2f),
                            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
            }
            if (badge.unlocked) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.45f),
                    modifier = Modifier
                        .size(size * 0.44f)
                        .graphicsLayer { translationX = -0.6.dp.toPx(); translationY = -0.6.dp.toPx() }
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tier.inkOnFace.copy(alpha = 0.88f),
                    modifier = Modifier.size(size * 0.44f)
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.textSecondary.copy(alpha = 0.65f),
                    modifier = Modifier.size(size * 0.42f)
                )
            }
        }
    }
}

/**
 * Interactive 3D forged coin medal with drag-to-spin, perspective rim extrusion,
 * dual engraved faces, idle breathing tilt, and Android 13+ AGSL metallic shader.
 */
@Composable
fun Medal3DCanvas(
    badge: AwardBadge,
    modifier: Modifier = Modifier,
    size: Dp = 228.dp,
    playEntranceFlip: Boolean = true
) {
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val tier = remember(badge.id) { medalTierFor(badge) }
    val icon = remember(badge.id) { medalIconFor(badge) }
    val coinShape = remember { ScallopCookieShape(lobes = 12, depthFraction = 0.055f) }

    val inf = rememberInfiniteTransition(label = "medalIdle")
    val timeSec by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI * 4).toFloat(),
        animationSpec = infiniteRepeatable(tween(24_000, easing = LinearEasing), RepeatMode.Restart),
        label = "medalTime"
    )

    val introSpin = remember(badge.id, playEntranceFlip) { Animatable(if (playEntranceFlip && badge.unlocked) 540f else 0f) }
    LaunchedEffect(badge.id, playEntranceFlip) {
        if (playEntranceFlip && badge.unlocked) {
            introSpin.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.68f, stiffness = 95f)
            )
        }
    }

    var isDragging by remember { mutableStateOf(false) }
    val yawAnim = remember { Animatable(0f) }
    val pitchAnim = remember { Animatable(0f) }
    var dragYaw by remember { mutableFloatStateOf(0f) }
    var dragPitch by remember { mutableFloatStateOf(0f) }

    val idleYaw = if (!isDragging && badge.unlocked) sin(timeSec * 0.9f) * 22f else 0f
    val idlePitch = if (!isDragging && badge.unlocked) cos(timeSec * 0.65f) * 11f else 0f

    val totalYaw = introSpin.value + (if (isDragging) dragYaw else yawAnim.value) + idleYaw
    val totalPitch = ((if (isDragging) dragPitch else pitchAnim.value) + idlePitch).coerceIn(-42f, 42f)

    val ryRad = totalYaw * (PI / 180.0).toFloat()
    val rxRad = totalPitch * (PI / 180.0).toFloat()
    val cosY = cos(ryRad)
    val sinY = sin(ryRad)
    val cosX = cos(rxRad)
    val sinX = sin(rxRad)

    // True rotated front normal Z component decides front vs back face accurately across yaw + pitch
    val frontNormalZ = cosX * cosY
    val showBack = frontNormalZ < 0f
    val tiltNormX = sinY.coerceIn(-1f, 1f)
    val tiltNormY = sinX.coerceIn(-1f, 1f)

    val cachedShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(MEDAL_AGSL_SRC) }.getOrNull()
        } else null
    }
    val cachedBrush = remember(cachedShader) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && cachedShader != null) {
            ShaderBrush(cachedShader)
        } else null
    }

    // Match Compose's graphicsLayer cameraDistance formula (camera units * density * 72 px/in)
    val camDistUnits = 12f
    val camZPx = camDistUnits * density * 72f
    val halfThickPx = with(LocalDensity.current) { 10.dp.toPx() }
    val faceZ = if (showBack) -halfThickPx else halfThickPx

    // Screen-space offset & perspective scale of the visible cap center (rotated around coin center z=0)
    val faceCenterZ = cosX * cosY * faceZ
    val faceScale = (camZPx / (camZPx - faceCenterZ)).coerceIn(0.85f, 1.25f)
    val faceCenterX = sinY * faceZ * faceScale
    val faceCenterY = -sinX * cosY * faceZ * faceScale

    // Precompute normalized scalloped unit perimeter matching ScallopCookieShape(lobes=12, depth=0.055f)
    val rimSamples = 96
    val rimAngles = remember {
        FloatArray(rimSamples) { i -> (i.toFloat() / rimSamples) * (2.0 * PI).toFloat() }
    }
    val rimCos = remember { FloatArray(rimSamples) { i -> cos(rimAngles[i]) } }
    val rimSin = remember { FloatArray(rimSamples) { i -> sin(rimAngles[i]) } }
    val rimRad = remember {
        FloatArray(rimSamples) { i -> 1f - 0.055f + 0.055f * cos(12f * rimAngles[i]) }
    }
    // Outward 2D normal angles in local XY plane (numerical tangent perpendicular for scalloped teeth)
    val rimNx = remember {
        FloatArray(rimSamples) { i ->
            val prev = (i - 1 + rimSamples) % rimSamples
            val next = (i + 1) % rimSamples
            val tx = rimRad[next] * rimCos[next] - rimRad[prev] * rimCos[prev]
            val ty = rimRad[next] * rimSin[next] - rimRad[prev] * rimSin[prev]
            val len = kotlin.math.sqrt(tx * tx + ty * ty).coerceAtLeast(1e-5f)
            ty / len
        }
    }
    val rimNy = remember {
        FloatArray(rimSamples) { i ->
            val prev = (i - 1 + rimSamples) % rimSamples
            val next = (i + 1) % rimSamples
            val tx = rimRad[next] * rimCos[next] - rimRad[prev] * rimCos[prev]
            val ty = rimRad[next] * rimSin[next] - rimRad[prev] * rimSin[prev]
            val len = kotlin.math.sqrt(tx * tx + ty * ty).coerceAtLeast(1e-5f)
            -tx / len
        }
    }

    Box(
        modifier = modifier
            .size(size + 44.dp)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = {
                        isDragging = true
                        dragYaw = yawAnim.value
                        dragPitch = pitchAnim.value
                    },
                    onDragEnd = {
                        isDragging = false
                        val nearestSnap = if (abs((((dragYaw % 360f) + 540f) % 360f) - 180f) > 90f) {
                            (Math.round(dragYaw / 180f) * 180f)
                        } else {
                            (Math.round(dragYaw / 360f) * 360f)
                        }
                        scope.launch {
                            yawAnim.snapTo(dragYaw)
                            yawAnim.animateTo(nearestSnap, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = 130f))
                        }
                        scope.launch {
                            pitchAnim.snapTo(dragPitch)
                            pitchAnim.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 170f))
                        }
                    },
                    onDragCancel = {
                        isDragging = false
                        scope.launch {
                            yawAnim.snapTo(dragYaw)
                            yawAnim.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 170f))
                        }
                        scope.launch {
                            pitchAnim.snapTo(dragPitch)
                            pitchAnim.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 170f))
                        }
                    }
                ) { change, dragAmount ->
                    change.consume()
                    dragYaw += dragAmount.x * 0.55f
                    dragPitch = (dragPitch - dragAmount.y * 0.42f).coerceIn(-42f, 42f)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Soft ambient drop shadow shifting against tilt and widening across extruded thickness when edge-on
        Canvas(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    translationY = (size.toPx() * 0.55f)
                    translationX = -tiltNormX * 14.dp.toPx()
                    scaleY = 0.16f
                    scaleX = (0.26f + 0.64f * abs(cosY)).coerceIn(0.26f, 0.92f)
                }
        ) {
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (badge.unlocked) tier.edgeDark else Color.Black).copy(alpha = 0.46f),
                        Color.Transparent
                    )
                )
            )
        }

        // True watertight 3D extruded scalloped cylinder + milled metallic edge quads (always solid even at 90°)
        Canvas(modifier = Modifier.size(size + 44.dp)) {
            val cx = this.size.width * 0.5f
            val cy = this.size.height * 0.5f
            val radius = size.toPx() * 0.5f

            fun projX(lx: Float, ly: Float, lz: Float): Float {
                val x1 = lx * cosY + lz * sinY
                val z1 = -lx * sinY + lz * cosY
                val z2 = ly * sinX + z1 * cosX
                val s = camZPx / (camZPx - z2)
                return cx + x1 * s
            }

            fun projY(lx: Float, ly: Float, lz: Float): Float {
                val z1 = -lx * sinY + lz * cosY
                val y2 = ly * cosX - z1 * sinX
                val z2 = ly * sinX + z1 * cosX
                val s = camZPx / (camZPx - z2)
                return cy + y2 * s
            }

            fun rotZ(lx: Float, ly: Float, lz: Float): Float {
                val z1 = -lx * sinY + lz * cosY
                return ly * sinX + z1 * cosX
            }

            val fx = FloatArray(rimSamples)
            val fy = FloatArray(rimSamples)
            val fz = FloatArray(rimSamples)
            val bx = FloatArray(rimSamples)
            val by = FloatArray(rimSamples)
            val bz = FloatArray(rimSamples)

            for (i in 0 until rimSamples) {
                val lx = radius * rimRad[i] * rimCos[i]
                val ly = radius * rimRad[i] * rimSin[i]
                fx[i] = projX(lx, ly, halfThickPx)
                fy[i] = projY(lx, ly, halfThickPx)
                fz[i] = rotZ(lx, ly, halfThickPx)
                bx[i] = projX(lx, ly, -halfThickPx)
                by[i] = projY(lx, ly, -halfThickPx)
                bz[i] = rotZ(lx, ly, -halfThickPx)
            }

            // Fill far cap behind rim quads so concave edges never reveal background gaps
            val backCapPath = Path()
            val farX = if (showBack) fx else bx
            val farY = if (showBack) fy else by
            for (i in 0 until rimSamples) {
                if (i == 0) backCapPath.moveTo(farX[i], farY[i]) else backCapPath.lineTo(farX[i], farY[i])
            }
            backCapPath.close()
            drawPath(
                path = backCapPath,
                color = if (badge.unlocked) tier.edgeDark else Color(0xFF232630)
            )

            // Key light normalized (-0.42, -0.46, 0.78)
            val lxDir = -0.42f
            val lyDir = -0.46f
            val lzDir = 0.78f

            val baseHi = if (badge.unlocked) tier.highlight else Color(0xFF6B7180)
            val baseMid = if (badge.unlocked) tier.mid else Color(0xFF3E434E)
            val baseDark = if (badge.unlocked) tier.edgeDark else Color(0xFF1E2129)

            // Painter-sort rim quads back-to-front by average rotated depth
            val indices = Array(rimSamples) { it }
            indices.sortBy { i ->
                val next = (i + 1) % rimSamples
                (fz[i] + fz[next] + bz[i] + bz[next]) * 0.25f
            }

            val quadPath = Path()
            for (i in indices) {
                val next = (i + 1) % rimSamples
                val nx0 = 0.5f * (rimNx[i] + rimNx[next])
                val ny0 = 0.5f * (rimNy[i] + rimNy[next])
                val nLen = kotlin.math.sqrt(nx0 * nx0 + ny0 * ny0).coerceAtLeast(1e-5f)
                val lnx = nx0 / nLen
                val lny = ny0 / nLen

                // Rotate outward rim normal (lnx, lny, 0) by Ry then Rx
                val rnx = lnx * cosY
                val rz1 = -lnx * sinY
                val rny = lny * cosX - rz1 * sinX
                val rnz = lny * sinX + rz1 * cosX

                val ndotl = (rnx * lxDir + rny * lyDir + rnz * lzDir).coerceIn(-1f, 1f)
                val diff = (ndotl * 0.5f + 0.5f).coerceIn(0f, 1f)
                val d = ndotl.coerceAtLeast(0f)
                val d2 = d * d
                val spec = d2 * d2 * d
                // Coin edge milling/reeding ridges catching specular light
                val reed = if (i % 2 == 0) 0.08f else -0.07f
                val shade = (diff + reed).coerceIn(0f, 1f)

                val rimColor = if (shade < 0.5f) {
                    androidx.compose.ui.graphics.lerp(baseDark, baseMid, shade * 2f)
                } else {
                    androidx.compose.ui.graphics.lerp(baseMid, baseHi, (shade - 0.5f) * 2f)
                }
                val finalColor = androidx.compose.ui.graphics.lerp(
                    rimColor,
                    Color.White,
                    (spec * if (badge.unlocked) 0.42f else 0.16f).coerceIn(0f, 0.55f)
                )

                quadPath.reset()
                quadPath.moveTo(fx[i], fy[i])
                quadPath.lineTo(fx[next], fy[next])
                quadPath.lineTo(bx[next], by[next])
                quadPath.lineTo(bx[i], by[i])
                quadPath.close()
                drawPath(path = quadPath, color = finalColor)
                // Micro stroke closes subpixel antialiasing seams between adjacent milled ribs
                drawPath(path = quadPath, color = finalColor, style = Stroke(width = 0.8f))
            }

            // Specular chamfer lip tracing the visible cap edge for crisp machined-metal thickness
            val nearX = if (showBack) bx else fx
            val nearY = if (showBack) by else fy
            val bevelLipPath = Path()
            for (i in 0 until rimSamples) {
                if (i == 0) bevelLipPath.moveTo(nearX[i], nearY[i]) else bevelLipPath.lineTo(nearX[i], nearY[i])
            }
            bevelLipPath.close()
            drawPath(
                path = bevelLipPath,
                color = baseHi.copy(alpha = if (badge.unlocked) 0.65f else 0.28f),
                style = Stroke(width = 1.6.dp.toPx())
            )
        }

        // Active coin face positioned strictly flush onto the extruded front or back cap
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    translationX = faceCenterX
                    translationY = faceCenterY
                    scaleX = (if (showBack) -1f else 1f) * faceScale
                    scaleY = faceScale
                    rotationX = totalPitch
                    rotationY = totalYaw
                    cameraDistance = camDistUnits * density
                }
                .clip(coinShape),
            contentAlignment = Alignment.Center
        ) {
            // Metallic AGSL shader (API 33+) or brushed gradient fallback
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (cachedShader != null && cachedBrush != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    cachedShader.setFloatUniform("uSize", this.size.width, this.size.height)
                    cachedShader.setFloatUniform("uTilt", tiltNormX, tiltNormY)
                    cachedShader.setFloatUniform("uTime", timeSec)
                    cachedShader.setFloatUniform("uTier", tier.shaderIndex)
                    cachedShader.setFloatUniform("uLocked", if (badge.unlocked) 0f else 1f)
                    cachedShader.setFloatUniform("uHighlight", tier.highlight.red, tier.highlight.green, tier.highlight.blue, 1f)
                    cachedShader.setFloatUniform("uMid", tier.mid.red, tier.mid.green, tier.mid.blue, 1f)
                    cachedShader.setFloatUniform("uShadow", tier.shadow.red, tier.shadow.green, tier.shadow.blue, 1f)
                    drawRect(brush = cachedBrush)
                } else {
                    drawFallbackMetalFace(tier, badge.unlocked, tiltNormX, tiltNormY)
                }

                // Machined inner recessed step + 24 rim reeding ticks
                val outerR = this.size.minDimension * 0.43f
                val innerR = this.size.minDimension * 0.365f
                val ringInk = if (badge.unlocked) tier.inkOnFace else Color.White
                drawCircle(
                    color = ringInk.copy(alpha = if (badge.unlocked) 0.28f else 0.16f),
                    radius = outerR,
                    style = Stroke(width = 2.4.dp.toPx())
                )
                drawCircle(
                    color = Color.White.copy(alpha = if (badge.unlocked) 0.48f else 0.16f),
                    radius = innerR,
                    style = Stroke(width = 1.8.dp.toPx())
                )
                for (i in 0 until 24) {
                    val a = i * (2.0 * PI / 24.0)
                    val r0 = this.size.minDimension * 0.39f
                    val r1 = this.size.minDimension * 0.415f
                    drawLine(
                        color = ringInk.copy(alpha = if (badge.unlocked) 0.26f else 0.12f),
                        start = Offset(center.x + cos(a).toFloat() * r0, center.y + sin(a).toFloat() * r0),
                        end = Offset(center.x + cos(a).toFloat() * r1, center.y + sin(a).toFloat() * r1),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                // Progress arc on locked medal front face
                if (!showBack && !badge.unlocked && badge.target > 0) {
                    val prog = (badge.current.toFloat() / badge.target.toFloat()).coerceIn(0f, 1f)
                    drawArc(
                        color = tier.highlight.copy(alpha = 0.85f),
                        startAngle = -90f,
                        sweepAngle = prog * 360f,
                        useCenter = false,
                        topLeft = Offset(center.x - innerR, center.y - innerR),
                        size = Size(innerR * 2f, innerR * 2f),
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // Emboss parallax offset lifts emblem/engraving subtly above the recessed metal face
            val embossX = (if (showBack) -1f else 1f) * tiltNormX * 4f
            val embossY = -tiltNormY * 3f

            if (!showBack) {
                // Front engraved emblem with layered cast shadow + raised relief
                Column(
                    modifier = Modifier.graphicsLayer {
                        translationX = embossX.dp.toPx()
                        translationY = embossY.dp.toPx()
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (badge.unlocked) icon else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = (if (badge.unlocked) tier.edgeDark else Color.Black).copy(alpha = 0.36f),
                            modifier = Modifier
                                .size(size * 0.34f)
                                .graphicsLayer {
                                    translationX = (-embossX * 0.45f + 2f).dp.toPx()
                                    translationY = (-embossY * 0.45f + 2.5f).dp.toPx()
                                }
                        )
                        Icon(
                            imageVector = if (badge.unlocked) icon else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = if (badge.unlocked) 0.48f else 0.18f),
                            modifier = Modifier
                                .size(size * 0.34f)
                                .graphicsLayer { translationX = -1.4.dp.toPx(); translationY = -1.4.dp.toPx() }
                        )
                        Icon(
                            imageVector = if (badge.unlocked) icon else Icons.Rounded.Lock,
                            contentDescription = badge.title,
                            tint = if (badge.unlocked) tier.inkOnFace.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(size * 0.34f)
                        )
                    }
                    Text(
                        text = if (badge.unlocked) tier.label else "${badge.current}/${badge.target}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.6.sp
                        ),
                        color = if (badge.unlocked) tier.inkOnFace.copy(alpha = 0.80f) else Color.White.copy(alpha = 0.74f)
                    )
                }
            } else {
                // Engraved back face (kept comfortably inside innerR = 0.365)
                Column(
                    modifier = Modifier
                        .padding(horizontal = 36.dp)
                        .graphicsLayer {
                            translationX = embossX.dp.toPx()
                            translationY = embossY.dp.toPx()
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "QORE HEALTH",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            letterSpacing = 1.4.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = (if (badge.unlocked) tier.inkOnFace else Color.White).copy(alpha = 0.62f)
                    )
                    Text(
                        text = badge.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
                        color = if (badge.unlocked) tier.inkOnFace else Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2
                    )
                    Text(
                        text = badge.description,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 13.sp),
                        color = (if (badge.unlocked) tier.inkOnFace else Color.White).copy(alpha = 0.78f),
                        textAlign = TextAlign.Center,
                        maxLines = 2
                    )
                    Spacer(Modifier.height(2.dp))
                    Surface(
                        shape = ExpressiveShapes.Pill,
                        color = (if (badge.unlocked) tier.inkOnFace else Color.White).copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = if (badge.unlocked) tier.label else "${badge.current}/${badge.target}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                letterSpacing = 1.1.sp,
                                fontWeight = FontWeight.Black
                            ),
                            color = if (badge.unlocked) tier.inkOnFace else Color.White,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFallbackMetalFace(
    tier: MedalTier,
    unlocked: Boolean,
    tiltX: Float,
    tiltY: Float
) {
    val lightCenter = Offset(
        center.x + (-0.25f + tiltX * 0.4f) * size.minDimension,
        center.y + (-0.28f + tiltY * 0.4f) * size.minDimension
    )
    if (unlocked) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(tier.highlight, tier.mid, tier.shadow, tier.edgeDark),
                center = lightCenter,
                radius = size.maxDimension * 0.95f
            )
        )
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.28f), Color.Transparent),
                start = Offset(0f, size.height * (0.15f + tiltX * 0.25f)),
                end = Offset(size.width, size.height * (0.85f - tiltY * 0.25f))
            )
        )
    } else {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF5D6270), Color(0xFF3E424D), Color(0xFF282B33)),
                center = lightCenter,
                radius = size.maxDimension
            )
        )
    }
}

/**
 * Full-screen Material 3 Expressive 3D Medal Celebration & Inspector Dialog.
 * Used both automatically when an achievement unlocks and interactively when tapping
 * any medal inside the Awards grid.
 */
@Composable
fun MedalCelebrationDialog(
    badge: AwardBadge,
    isNewUnlock: Boolean,
    onDismiss: () -> Unit
) {
    val colors = QoreTheme.colors
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val tier = remember(badge.id) { medalTierFor(badge) }

    val burstAnim = remember(badge.id) { Animatable(0f) }
    LaunchedEffect(badge.id, isNewUnlock) {
        if (isNewUnlock) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            runCatching {
                val vib: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getSystemService(VibratorManager::class.java)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Vibrator::class.java)
                }
                vib?.vibrate(VibrationEffect.createWaveform(longArrayOf(0L, 45L, 70L, 75L), intArrayOf(0, 140, 0, 220), -1))
            }
        }
        burstAnim.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = 110f))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xD80D0B18))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            // Calm radial celebration rays behind newly unlocked or unlocked medals
            if (badge.unlocked) {
                Canvas(
                    modifier = Modifier
                        .size(480.dp)
                        .graphicsLayer {
                            alpha = burstAnim.value * 0.52f
                            scaleX = 0.7f + burstAnim.value * 0.4f
                            scaleY = 0.7f + burstAnim.value * 0.4f
                        }
                ) {
                    val rays = 12
                    for (i in 0 until rays) {
                        val a0 = i * (2.0 * PI / rays) - 0.11
                        val a1 = a0 + 0.22
                        val r = size.minDimension * 0.5f
                        val p = Path().apply {
                            moveTo(center.x, center.y)
                            lineTo(center.x + cos(a0).toFloat() * r, center.y + sin(a0).toFloat() * r)
                            lineTo(center.x + cos(a1).toFloat() * r, center.y + sin(a1).toFloat() * r)
                            close()
                        }
                        drawPath(
                            path = p,
                            brush = Brush.radialGradient(
                                colors = listOf(tier.highlight.copy(alpha = 0.65f), Color.Transparent),
                                center = center,
                                radius = r
                            )
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(34.dp),
                color = colors.surfaceLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .clickable(enabled = false) {}
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = ExpressiveShapes.Pill,
                        color = if (badge.unlocked) tier.mid.copy(alpha = 0.22f) else colors.surfaceContainer
                    ) {
                        Text(
                            text = when {
                                isNewUnlock -> "ACHIEVEMENT UNLOCKED · ${tier.label}"
                                badge.unlocked -> "UNLOCKED · ${tier.label}"
                                else -> "LOCKED · ${tier.label}"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.2.sp
                            ),
                            color = if (badge.unlocked) tier.mid else colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }

                    Medal3DCanvas(
                        badge = badge,
                        size = 212.dp,
                        playEntranceFlip = isNewUnlock || badge.unlocked
                    )

                    Text(
                        text = "Drag to spin 360°",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )

                    Text(
                        text = badge.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = badge.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )

                    if (!badge.unlocked) {
                        Text(
                            text = "Progress: ${badge.current} / ${badge.target}",
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = colors.accentPrimary
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (badge.unlocked) {
                            Surface(
                                onClick = { shareMedalCardPng(context, badge, tier) },
                                shape = ExpressiveShapes.Pill,
                                color = colors.surfaceContainer,
                                modifier = Modifier.weight(1f).height(50.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Share", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                                }
                            }
                        }
                        Button(
                            onClick = onDismiss,
                            shape = ExpressiveShapes.Pill,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary),
                            modifier = Modifier.weight(if (badge.unlocked) 1.3f else 1f).height(50.dp)
                        ) {
                            Text(if (isNewUnlock) "Awesome" else "Close")
                        }
                    }
                }
            }
        }
    }
}

private fun shareMedalCardPng(context: Context, badge: AwardBadge, tier: MedalTier) {
    runCatching {
        val w = 1080
        val h = 1080
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = AndroidCanvas(bmp)
        c.drawColor(android.graphics.Color.parseColor("#110E22"))

        val cx = w / 2f
        val cy = 432f
        val r = 224f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Subtle celebratory glow rays behind the coin
        val rays = 12
        for (i in 0 until rays) {
            val a0 = i * (2.0 * PI / rays) - 0.11
            val a1 = a0 + 0.22
            val rayR = 520f
            val rayPath = android.graphics.Path().apply {
                moveTo(cx, cy)
                lineTo(cx + cos(a0).toFloat() * rayR, cy + sin(a0).toFloat() * rayR)
                lineTo(cx + cos(a1).toFloat() * rayR, cy + sin(a1).toFloat() * rayR)
                close()
            }
            p.shader = RadialGradient(
                cx, cy, rayR,
                intArrayOf(
                    android.graphics.Color.argb(65, android.graphics.Color.red(tier.highlight.toArgb()), android.graphics.Color.green(tier.highlight.toArgb()), android.graphics.Color.blue(tier.highlight.toArgb())),
                    android.graphics.Color.TRANSPARENT
                ),
                null,
                Shader.TileMode.CLAMP
            )
            c.drawPath(rayPath, p)
        }
        p.shader = null

        fun scallopPath(centerX: Float, centerY: Float, radius: Float): android.graphics.Path {
            val path = android.graphics.Path()
            val steps = 160
            for (i in 0..steps) {
                val a = (i.toFloat() / steps) * (2.0 * PI)
                val rad = radius * (1f - 0.055f + 0.055f * cos(12 * a).toFloat())
                val x = centerX + rad * cos(a).toFloat()
                val y = centerY + rad * sin(a).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            return path
        }

        // Ground shadow oval
        p.shader = RadialGradient(cx, cy + 265f, 190f, intArrayOf(android.graphics.Color.argb(120, 0, 0, 0), android.graphics.Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
        c.save()
        c.scale(1f, 0.22f, cx, cy + 265f)
        c.drawCircle(cx, cy + 265f, 190f, p)
        c.restore()
        p.shader = null

        // Extruded dark metallic 3D thickness layers offset slightly down-right
        for (layer in 14 downTo 1) {
            val shade = if (layer % 2 == 0) tier.edgeDark.toArgb() else tier.shadow.toArgb()
            p.color = shade
            p.style = Paint.Style.FILL
            c.drawPath(scallopPath(cx + layer * 1.4f, cy + layer * 1.8f, r), p)
        }

        // Main brushed metallic coin face
        val facePath = scallopPath(cx, cy, r)
        p.shader = RadialGradient(
            cx - 78f, cy - 86f, r * 1.55f,
            intArrayOf(tier.highlight.toArgb(), tier.mid.toArgb(), tier.shadow.toArgb(), tier.edgeDark.toArgb()),
            floatArrayOf(0f, 0.40f, 0.80f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawPath(facePath, p)
        p.shader = null

        // Diagonal specular sheen sweep clipped to face
        c.save()
        c.clipPath(facePath)
        p.shader = android.graphics.LinearGradient(
            cx - r, cy - r * 0.65f, cx + r, cy + r * 0.65f,
            intArrayOf(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.argb(95, 255, 255, 255),
                android.graphics.Color.TRANSPARENT
            ),
            floatArrayOf(0.28f, 0.50f, 0.72f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(cx - r, cy - r, cx + r, cy + r, p)
        p.shader = null
        // Subtle radial lathe grooves
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.5f
        p.color = android.graphics.Color.argb(24, 255, 255, 255)
        for (gr in listOf(0.50f, 0.58f, 0.66f, 0.74f)) {
            c.drawCircle(cx, cy, r * gr, p)
        }
        c.restore()

        // Outer machined bevel lip + recessed inner ring + 24 reeding ticks
        p.style = Paint.Style.STROKE
        p.strokeWidth = 5f
        p.color = android.graphics.Color.argb(170, 255, 255, 255)
        c.drawPath(facePath, p)

        p.strokeWidth = 6f
        p.color = tier.inkOnFace.toArgb()
        p.alpha = 72
        c.drawCircle(cx, cy, r * 0.84f, p)

        p.strokeWidth = 4f
        p.color = android.graphics.Color.argb(120, 255, 255, 255)
        c.drawCircle(cx, cy, r * 0.72f, p)

        p.strokeWidth = 4f
        p.strokeCap = Paint.Cap.ROUND
        p.color = tier.inkOnFace.toArgb()
        p.alpha = 72
        for (i in 0 until 24) {
            val a = i * (2.0 * PI / 24.0)
            c.drawLine(
                cx + cos(a).toFloat() * r * 0.76f,
                cy + sin(a).toFloat() * r * 0.76f,
                cx + cos(a).toFloat() * r * 0.81f,
                cy + sin(a).toFloat() * r * 0.81f,
                p
            )
        }

        // Embossed geometric emblem inside the coin face matching badge category
        p.style = Paint.Style.FILL
        p.alpha = 255
        val emblemCy = cy - 22f
        val emblemPath = android.graphics.Path()
        when (badge.category) {
            AwardCategory.RECORDS, AwardCategory.EXPLORE -> {
                // Crisp 5-point star emblem
                for (i in 0 until 10) {
                    val a = -PI / 2.0 + i * (PI / 5.0)
                    val rr = if (i % 2 == 0) 68f else 28f
                    val px = cx + cos(a).toFloat() * rr
                    val py = emblemCy + sin(a).toFloat() * rr
                    if (i == 0) emblemPath.moveTo(px, py) else emblemPath.lineTo(px, py)
                }
                emblemPath.close()
            }
            AwardCategory.VOLUME -> {
                // Lightning bolt emblem
                emblemPath.moveTo(cx + 14f, emblemCy - 66f)
                emblemPath.lineTo(cx - 38f, emblemCy + 6f)
                emblemPath.lineTo(cx - 2f, emblemCy + 6f)
                emblemPath.lineTo(cx - 18f, emblemCy + 68f)
                emblemPath.lineTo(cx + 40f, emblemCy - 10f)
                emblemPath.lineTo(cx + 4f, emblemCy - 10f)
                emblemPath.close()
            }
            AwardCategory.CONSISTENCY -> {
                // Flame teardrop emblem
                emblemPath.moveTo(cx, emblemCy - 68f)
                emblemPath.cubicTo(cx + 56f, emblemCy - 14f, cx + 52f, emblemCy + 58f, cx, emblemCy + 64f)
                emblemPath.cubicTo(cx - 52f, emblemCy + 58f, cx - 56f, emblemCy - 14f, cx, emblemCy - 68f)
                emblemPath.close()
            }
            AwardCategory.SESSIONS -> {
                // Barbell emblem
                emblemPath.addRoundRect(cx - 64f, emblemCy - 9f, cx + 64f, emblemCy + 9f, 6f, 6f, android.graphics.Path.Direction.CW)
                emblemPath.addRoundRect(cx - 56f, emblemCy - 36f, cx - 34f, emblemCy + 36f, 8f, 8f, android.graphics.Path.Direction.CW)
                emblemPath.addRoundRect(cx + 34f, emblemCy - 36f, cx + 56f, emblemCy + 36f, 8f, 8f, android.graphics.Path.Direction.CW)
                emblemPath.addRoundRect(cx - 72f, emblemCy - 24f, cx - 58f, emblemCy + 24f, 6f, 6f, android.graphics.Path.Direction.CW)
                emblemPath.addRoundRect(cx + 58f, emblemCy - 24f, cx + 72f, emblemCy + 24f, 6f, 6f, android.graphics.Path.Direction.CW)
            }
        }
        // Raised specular highlight + dark stamped ink face
        c.save()
        c.translate(-3f, -3f)
        p.color = android.graphics.Color.argb(120, 255, 255, 255)
        c.drawPath(emblemPath, p)
        c.restore()
        p.color = tier.inkOnFace.toArgb()
        p.alpha = 225
        c.drawPath(emblemPath, p)

        // Embossed tier label under emblem
        p.textAlign = Paint.Align.CENTER
        p.isFakeBoldText = true
        p.textSize = 34f
        p.letterSpacing = 0.14f
        p.color = tier.inkOnFace.toArgb()
        p.alpha = 210
        c.drawText(tier.label, cx, cy + 92f, p)
        p.letterSpacing = 0f

        p.alpha = 255
        p.color = android.graphics.Color.parseColor(tier.accentHex)
        p.textSize = 36f
        p.letterSpacing = 0.10f
        c.drawText("QORE HEALTH · ACHIEVEMENT", cx, 118f, p)
        p.letterSpacing = 0f

        p.color = android.graphics.Color.WHITE
        p.textSize = 78f
        c.drawText(badge.title, cx, 772f, p)

        p.color = android.graphics.Color.parseColor("#B9AEE0")
        p.isFakeBoldText = false
        p.textSize = 40f
        c.drawText(badge.description.take(48), cx, 846f, p)

        p.color = android.graphics.Color.parseColor("#8D83B8")
        p.textSize = 34f
        c.drawText("Track. Understand. Improve.", cx, 982f, p)

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val f = File(dir, "qore_medal_${badge.id}.png")
        FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Medal").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
