package com.qorehealth.android.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Calm, refined Material 3 motion tokens:
 * - Spatial springs stay nearly critically damped for minimal, composed movement.
 * - Effects specs stay quick and smooth without bounce.
 */
object QoreMotion {
    fun <T> spatialDefault() = spring<T>(
        dampingRatio = 0.92f,
        stiffness = 460f
    )

    fun <T> spatialFast() = spring<T>(
        dampingRatio = 0.95f,
        stiffness = 650f
    )

    fun <T> spatialSlow() = spring<T>(
        dampingRatio = 0.94f,
        stiffness = 300f
    )

    fun <T> effectsDefault(durationMs: Int = 180) = tween<T>(
        durationMillis = durationMs,
        easing = FastOutSlowInEasing
    )

    fun <T> effectsEnter() = tween<T>(
        durationMillis = 190,
        easing = LinearOutSlowInEasing
    )

    val cardEnterTransition = fadeIn(effectsEnter()) + expandVertically(spatialDefault())
    val cardExitTransition = fadeOut(tween(140)) + shrinkVertically(spatialFast())
}

/**
 * Subtle GPU-accelerated entrance for cards.
 */
fun Modifier.expressiveEnter(
    index: Int = 0,
    delayStepMs: Int = 22,
    offsetDp: Float = 8f
): Modifier = composed {
    val alpha = remember { Animatable(0.86f) }
    val progress = remember { Animatable(0f) }
    val cappedDelay = (index.coerceAtMost(5) * delayStepMs).toLong()

    LaunchedEffect(Unit) {
        if (cappedDelay > 0L) delay(cappedDelay)
        launch { alpha.animateTo(1f, QoreMotion.effectsEnter()) }
        progress.animateTo(1f, QoreMotion.spatialDefault())
    }

    this.graphicsLayer {
        this.alpha = alpha.value
        translationY = offsetDp.dp.toPx() * (1f - progress.value)
    }
}

/**
 * Gentle heartbeat scale pulse for the Heart Health emblem.
 */
fun Modifier.expressiveHeartbeatPulse(enabled: Boolean = true): Modifier = composed {
    if (!enabled) return@composed this
    val inf = rememberInfiniteTransition(label = "heartbeat")
    val scale by inf.animateFloat(
        initialValue = 1f,
        targetValue = 1.028f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Animated smooth reveal wrapper for transient banners/cards.
 */
@Composable
fun ExpressiveBannerVisibility(
    visible: Boolean,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = QoreMotion.cardEnterTransition,
        exit = QoreMotion.cardExitTransition
    ) {
        content()
    }
}

/**
 * Smoothly animated integer counter with zero bounce.
 */
@Composable
fun rememberAnimatedInt(target: Int): Int {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(target) {
        anim.animateTo(
            targetValue = target.toFloat(),
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = 260f
            )
        )
    }
    return anim.value.toInt()
}

/**
 * Smoothly animated float counter with zero bounce.
 */
@Composable
fun rememberAnimatedFloat(target: Float): Float {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(target) {
        anim.animateTo(
            targetValue = target,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = 260f
            )
        )
    }
    return anim.value
}
