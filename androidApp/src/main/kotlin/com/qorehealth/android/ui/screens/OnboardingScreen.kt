package com.qorehealth.android.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.math.absoluteValue
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qorehealth.android.ui.FormatUtils
import com.qorehealth.android.ui.components.ExpressiveWavyLinearProgress
import com.qorehealth.android.ui.components.QoreCard
import com.qorehealth.android.ui.components.ScallopCookieShape
import com.qorehealth.android.ui.components.ScreenlessBandHero
import com.qorehealth.android.ui.theme.ExpressiveShapes
import com.qorehealth.android.ui.theme.QoreTheme
import com.qorehealth.core.domain.model.UserGoals
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val PAGE_COUNT = 4

@Composable
fun OnboardingScreen(
    initialGoals: UserGoals,
    onFinishPairBand: (UserGoals) -> Unit,
    onFinishSampleData: (UserGoals) -> Unit,
    onFinishEmpty: (UserGoals) -> Unit
) {
    val colors = QoreTheme.colors
    val pagerState = rememberPagerState(pageCount = { PAGE_COUNT })
    val scope = rememberCoroutineScope()

    var displayName by remember { mutableStateOf(if (initialGoals.userName == "Friend") "" else initialGoals.userName) }
    var stepGoal by remember { mutableFloatStateOf(initialGoals.dailySteps.toFloat().coerceIn(3_000f, 20_000f)) }
    var sleepHours by remember { mutableIntStateOf((initialGoals.dailySleepMinutes / 60).coerceIn(6, 9)) }

    fun currentGoals(): UserGoals = initialGoals.copy(
        userName = displayName.trim().ifBlank { "Friend" },
        dailySteps = (stepGoal / 500f).roundToInt() * 500,
        dailySleepMinutes = sleepHours * 60
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top row: Back (after page 0) + Skip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (pagerState.currentPage > 0) {
                FilledTonalIconButton(
                    onClick = {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                    },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = colors.surfaceContainer,
                        contentColor = colors.textPrimary
                    )
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            } else {
                Spacer(Modifier.size(48.dp))
            }

            if (pagerState.currentPage < PAGE_COUNT - 1) {
                TextButton(
                    onClick = { scope.launch { pagerState.animateScrollToPage(PAGE_COUNT - 1) } }
                ) {
                    Text("Skip", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
                }
            } else {
                Spacer(Modifier.size(48.dp))
            }
        }

        // Expressive wavy progress strip across top
        Box(modifier = Modifier.padding(horizontal = 24.dp)) {
            ExpressiveWavyLinearProgress(
                progress = (pagerState.currentPage + 1).toFloat() / PAGE_COUNT.toFloat(),
                height = 14.dp,
                trackColor = colors.surfaceHigh,
                progressColor = colors.accentPrimary
            )
        }

        // Pages with real-time expressive scroll parallax & scale morphing
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { page ->
            val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val scale = 0.90f + (1f - pageOffset) * 0.10f
                        scaleX = scale
                        scaleY = scale
                        alpha = 0.45f + (1f - pageOffset) * 0.55f
                        translationY = pageOffset * 28.dp.toPx()
                    }
            ) {
                when (page) {
                    0 -> WelcomePage()
                    1 -> PrivacyPage()
                    2 -> GoalsPage(
                        name = displayName,
                        onNameChange = { displayName = it },
                        stepGoal = stepGoal,
                        onStepGoalChange = { stepGoal = it },
                        sleepHours = sleepHours,
                        onSleepHoursChange = { sleepHours = it }
                    )
                    else -> ReadyPage(
                        onPairBand = { onFinishPairBand(currentGoals()) },
                        onExploreSample = { onFinishSampleData(currentGoals()) },
                        onStartEmpty = { onFinishEmpty(currentGoals()) }
                    )
                }
            }
        }

        // Bottom morphing indicator + Next button (pages 0..2)
        if (pagerState.currentPage < PAGE_COUNT - 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MorphingPageDots(
                    total = PAGE_COUNT,
                    current = pagerState.currentPage
                )
                Button(
                    onClick = {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    },
                    shape = ExpressiveShapes.Pill,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary),
                    modifier = Modifier.height(54.dp)
                ) {
                    Text(
                        text = if (pagerState.currentPage == 0) "Get started" else "Next",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                MorphingPageDots(total = PAGE_COUNT, current = pagerState.currentPage)
            }
        }
    }
}

@Composable
private fun WelcomePage() {
    val colors = QoreTheme.colors
    val inf = rememberInfiniteTransition(label = "welcomeHero")
    val angle by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(28000, easing = LinearEasing), RepeatMode.Restart),
        label = "spinAngle"
    )
    val bob by inf.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bobOffset"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Subtle editorial brand pill
        Surface(
            shape = ExpressiveShapes.Pill,
            color = colors.surfaceContainer
        ) {
            Row(
                modifier = Modifier.padding(start = 6.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(ScallopCookieShape(lobes = 8, depthFraction = 0.08f))
                        .background(colors.accentPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Q",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onAccentPrimary
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Qore Health",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textPrimary
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // Dimensional M3 Expressive shape collage hero
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(296.dp),
            contentAlignment = Alignment.Center
        ) {
            // Soft outer ring offset for asymmetrical depth
            Box(
                modifier = Modifier
                    .size(252.dp)
                    .graphicsLayer {
                        translationX = (-14).dp.toPx()
                        translationY = 10.dp.toPx()
                    }
                    .clip(RoundedCornerShape(topStart = 96.dp, topEnd = 40.dp, bottomStart = 40.dp, bottomEnd = 96.dp))
                    .background(colors.cardTintedLavender.copy(alpha = 0.72f))
            )

            // Rotating scalloped focal badge
            Canvas(modifier = Modifier.size(214.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val maxR = minOf(cx, cy) * 0.96f
                rotate(degrees = angle, pivot = Offset(cx, cy)) {
                    val path = Path()
                    val lobes = 10
                    val steps = 120
                    for (i in 0..steps) {
                        val a = (i.toFloat() / steps) * 2.0 * PI
                        val r = maxR * (0.90f + 0.09f * cos(lobes * a).toFloat())
                        val x = cx + r * cos(a).toFloat()
                        val y = cy + r * sin(a).toFloat()
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    path.close()
                    drawPath(path, color = colors.accentPrimary)
                }
            }

            // Crisp custom vector pulse-wave inside hero badge
            Canvas(modifier = Modifier.size(92.dp)) {
                val w = size.width
                val h = size.height
                val pulse = Path().apply {
                    moveTo(0f, h * 0.56f)
                    lineTo(w * 0.22f, h * 0.56f)
                    lineTo(w * 0.34f, h * 0.24f)
                    lineTo(w * 0.50f, h * 0.78f)
                    lineTo(w * 0.64f, h * 0.36f)
                    lineTo(w * 0.76f, h * 0.56f)
                    lineTo(w, h * 0.56f)
                }
                drawPath(
                    path = pulse,
                    color = colors.onAccentPrimary,
                    style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Floating iconic badges (staggered bobbing, zero fake numbers)
            FloatingIconBadge(
                icon = Icons.Rounded.Favorite,
                bg = colors.cardTintedRose,
                fg = colors.heartAccent,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 18.dp, top = 16.dp)
                    .graphicsLayer { translationY = bob.dp.toPx() }
            )
            FloatingIconBadge(
                icon = Icons.Rounded.Route,
                bg = colors.cardTintedSky,
                fg = colors.distanceAccent,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 14.dp, top = 34.dp)
                    .graphicsLayer { translationY = (-bob * 0.85f).dp.toPx() }
            )
            FloatingIconBadge(
                icon = Icons.Rounded.Bedtime,
                bg = colors.cardTintedAmber,
                fg = colors.calorieAccent,
                shape = ScallopCookieShape(lobes = 8, depthFraction = 0.08f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 26.dp, bottom = 14.dp)
                    .graphicsLayer { translationY = (-bob * 0.7f).dp.toPx() }
            )
            FloatingIconBadge(
                icon = Icons.Rounded.Lock,
                bg = colors.cardTintedMint,
                fg = colors.positiveGreen,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 22.dp, bottom = 22.dp)
                    .graphicsLayer { translationY = (bob * 0.9f).dp.toPx() }
            )
        }

        Spacer(Modifier.height(16.dp))

        // Bold left-aligned editorial headline with two-tone accent
        Column {
            Text(
                text = buildAnnotatedString {
                    append("Your health,\n")
                    withStyle(SpanStyle(color = colors.accentPrimary)) {
                        append("in one place.")
                    }
                },
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 46.sp, lineHeight = 49.sp),
                color = colors.textPrimary
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Steps, heart rate, and sleep — calm, vibrant, and completely private.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
private fun FloatingIconBadge(
    icon: ImageVector,
    bg: Color,
    fg: Color,
    shape: androidx.compose.ui.graphics.Shape,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(58.dp),
        shape = shape,
        color = bg,
        shadowElevation = 4.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
private fun PrivacyPage() {
    val colors = QoreTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Yours,\nnot ours.",
            style = MaterialTheme.typography.displayMedium.copy(fontSize = 42.sp, lineHeight = 45.sp),
            color = colors.textPrimary
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "No clutter, no sign-ups, no surprises. Everything stays right here with you.",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textSecondary
        )
        Spacer(Modifier.height(26.dp))

        PrivacyHighlightCard(
            icon = Icons.Rounded.PersonOff,
            title = "No account needed",
            subtitle = "Open the app and jump straight in.",
            bg = colors.cardTintedLavender,
            fg = colors.onCardLavender,
            iconBg = colors.accentPrimary,
            shape = ExpressiveShapes.GroupTop
        )
        Spacer(Modifier.height(4.dp))
        PrivacyHighlightCard(
            icon = Icons.Rounded.Lock,
            title = "Private on your phone",
            subtitle = "No ads, no tracking, no forced cloud uploads.",
            bg = colors.cardTintedMint,
            fg = colors.onCardMint,
            iconBg = colors.positiveGreen,
            shape = ExpressiveShapes.GroupMiddle
        )
        Spacer(Modifier.height(4.dp))
        PrivacyHighlightCard(
            icon = Icons.Rounded.Download,
            title = "Full control anytime",
            subtitle = "Export a copy or wipe everything with one tap.",
            bg = colors.cardTintedSky,
            fg = colors.onCardSky,
            iconBg = colors.distanceAccent,
            shape = ExpressiveShapes.GroupBottom
        )
    }
}

@Composable
private fun GoalsPage(
    name: String,
    onNameChange: (String) -> Unit,
    stepGoal: Float,
    onStepGoalChange: (Float) -> Unit,
    sleepHours: Int,
    onSleepHoursChange: (Int) -> Unit
) {
    val colors = QoreTheme.colors
    val roundedSteps = ((stepGoal / 500f).roundToInt() * 500)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Make it yours",
            style = MaterialTheme.typography.displayMedium.copy(fontSize = 38.sp),
            color = colors.textPrimary
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "You can tweak these anytime in More.",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textSecondary
        )
        Spacer(Modifier.height(22.dp))

        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text("What should we call you?") },
            placeholder = { Text("Friend") },
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.card,
                unfocusedContainerColor = colors.card,
                focusedBorderColor = colors.accentPrimary,
                unfocusedBorderColor = colors.surfaceHigh
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(16.dp))

        QoreCard(
            containerColor = colors.heroCardBg,
            shape = RoundedCornerShape(28.dp),
            contentPadding = 18.dp
        ) {
            Text("DAILY STEP GOAL", style = MaterialTheme.typography.labelSmall, color = colors.heroCardSubtle)
            Spacer(Modifier.height(4.dp))
            Text(
                text = FormatUtils.steps(roundedSteps),
                style = MaterialTheme.typography.displayMedium,
                color = colors.heroCardText
            )
            Spacer(Modifier.height(6.dp))
            Slider(
                value = stepGoal,
                onValueChange = onStepGoalChange,
                valueRange = 3_000f..20_000f,
                colors = SliderDefaults.colors(
                    thumbColor = colors.accentPrimary,
                    activeTrackColor = colors.accentPrimary,
                    inactiveTrackColor = colors.accentPrimary.copy(alpha = 0.2f)
                )
            )
        }

        Spacer(Modifier.height(14.dp))

        QoreCard(
            containerColor = colors.cardTintedLavender,
            shape = RoundedCornerShape(28.dp),
            contentPadding = 18.dp
        ) {
            Text("SLEEP GOAL", style = MaterialTheme.typography.labelSmall, color = colors.onCardLavender.copy(alpha = 0.72f))
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(6, 7, 8, 9).forEach { hrs ->
                    val selected = sleepHours == hrs
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(if (selected) ExpressiveShapes.Pill else RoundedCornerShape(14.dp))
                            .background(if (selected) colors.accentPrimary else colors.card)
                            .clickable { onSleepHoursChange(hrs) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${hrs}h",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (selected) colors.onAccentPrimary else colors.textPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadyPage(
    onPairBand: () -> Unit,
    onExploreSample: () -> Unit,
    onStartEmpty: () -> Unit
) {
    val colors = QoreTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        ScreenlessBandHero(isConnected = false)
        Spacer(Modifier.height(18.dp))
        Text(
            text = "You're all set!",
            style = MaterialTheme.typography.displayMedium.copy(fontSize = 40.sp),
            color = colors.textPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Pair a health band, watch, or ring now — or explore with sample data first.",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))

        Button(
            onClick = onPairBand,
            shape = ExpressiveShapes.Pill,
            colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {
            Icon(Icons.Rounded.Watch, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Connect a device", style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(10.dp))
        FilledTonalButton(
            onClick = onExploreSample,
            shape = ExpressiveShapes.Pill,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = colors.cardTintedLavender,
                contentColor = colors.onCardLavender
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
            Text("Explore with sample data", style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onStartEmpty) {
            Text("Start empty", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
        }
    }
}

@Composable
private fun PrivacyHighlightCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    bg: Color,
    fg: Color,
    iconBg: Color,
    shape: androidx.compose.ui.graphics.Shape
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(ScallopCookieShape(lobes = 8, depthFraction = 0.08f))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, color = fg)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = fg.copy(alpha = 0.8f))
            }
        }
    }
}

@Composable
private fun MorphingPageDots(total: Int, current: Int) {
    val colors = QoreTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in 0 until total) {
            val active = i == current
            val width by animateDpAsState(
                targetValue = if (active) 28.dp else 10.dp,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "dotWidth"
            )
            val tint by animateColorAsState(
                targetValue = if (active) colors.accentPrimary else colors.surfaceHighest,
                animationSpec = tween(220),
                label = "dotColor"
            )
            Box(
                modifier = Modifier
                    .height(10.dp)
                    .width(width)
                    .clip(ExpressiveShapes.Pill)
                    .background(tint)
            )
        }
    }
}
