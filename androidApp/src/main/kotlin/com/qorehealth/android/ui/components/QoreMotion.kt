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
 * Material 3 Expressive motion tokens:
 * - Spatial springs carry controlled overshoot for physical, tactile feel.
 * - Effects specs stay critically damped (no bounce on alpha/colour).
 */
object QoreMotion {
    fun <T> spatialDefault() = spring<T>(
        dampingRatio = 0.72f,
        stiffness = 380f
    )

    fun <T> spatialFast() = spring<T>(
        dampingRatio = 0.78f,
        stiffness = 650f
    )

    fun <T> spatialSlow() = spring<T>(
        dampingRatio = 0.80f,
        stiffness = 220f
    )

    fun <T> effectsDefault(durationMs: Int = 240) = tween<T>(
        durationMillis = durationMs,
        easing = FastOutSlowInEasing
    )

    fun <T> effectsEnter() = tween<T>(
        durationMillis = 280,
        easing = LinearOutSlowInEasing
    )

    val cardEnterTransition = fadeIn(effectsEnter()) + expandVertically(spatialDefault())
    val cardExitTransition = fadeOut(tween(180)) + shrinkVertically(spatialFast())
}

/**
 * Lightweight, GPU-accelerated staggered entrance for M3 Expressive cards.
 * Uses only graphicsLayer transforms so layout passes stay zero-cost.
 */
fun Modifier.expressiveEnter(
    index: Int = 0,
    delayStepMs: Int = 45,
    offsetDp: Float = 20f
): Modifier = composed {
    val alpha = remember { Animatable(0f) }
    val progress = remember { Animatable(0f) }
    val cappedDelay = (index.coerceAtMost(7) * delayStepMs).toLong()

    LaunchedEffect(Unit) {
        if (cappedDelay > 0L) delay(cappedDelay)
        launch { alpha.animateTo(1f, QoreMotion.effectsEnter()) }
        progress.animateTo(1f, QoreMotion.spatialDefault())
    }

    this.graphicsLayer {
        this.alpha = alpha.value
        val offsetPx = offsetDp.dp.toPx() * (1f - progress.value)
        translationY = offsetPx
        val s = 0.965f + (0.035f * progress.value)
        scaleX = s
        scaleY = s
    }
}

/**
 * Subtle organic heartbeat pulse for the Heart Health hero emblem.
 */
fun Modifier.expressiveHeartbeatPulse(enabled: Boolean = true): Modifier = composed {
    if (!enabled) return@composed this
    val inf = rememberInfiniteTransition(label = "heartbeat")
    val scale by inf.animateFloat(
        initialValue = 1f,
        targetValue = 1.075f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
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
 * Animated smooth reveal wrapper for transient banners/cards (Demo banner, errors, lists).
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
 * Smoothly animated integer counter using M3 Expressive spatial slow spring.
 */
@Composable
fun rememberAnimatedInt(target: Int): Int {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(target) {
        anim.animateTo(
            targetValue = target.toFloat(),
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = 140f
            )
        )
    }
    return anim.value.toInt()
}

/**
 * Smoothly animated float counter using M3 Expressive spring.
 */
@Composable
fun rememberAnimatedFloat(target: Float): Float {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(target) {
        anim.animateTo(
            targetValue = target,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = 140f
            )
        )
    }
    return anim.value
}
