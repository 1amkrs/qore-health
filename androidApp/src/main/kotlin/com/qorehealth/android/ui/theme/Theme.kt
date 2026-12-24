package com.qorehealth.android.ui.theme

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.qorehealth.android.R
import com.qorehealth.core.domain.model.ThemeMode

/**
 * Vibrant Material 3 Expressive semantic colour tokens.
 * Uses Android 12+ wallpaper-matched Dynamic Colour when available, with a
 * luminance guard guaranteeing Light Mode is always genuinely light and Dark Mode
 * is always genuinely dark regardless of system UI mode.
 */
data class QoreExtendedColors(
    val canvas: Color,
    val surfaceLow: Color,
    val surfaceContainer: Color,
    val surfaceHigh: Color,
    val surfaceHighest: Color,
    val card: Color,
    val cardTintedLavender: Color,
    val onCardLavender: Color,
    val cardTintedRose: Color,
    val onCardRose: Color,
    val cardTintedAmber: Color,
    val onCardAmber: Color,
    val cardTintedMint: Color,
    val onCardMint: Color,
    val cardTintedSky: Color,
    val onCardSky: Color,
    val dividerSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentPrimary: Color,
    val onAccentPrimary: Color,
    val accentSoft: Color,
    val heroCardBg: Color,
    val heroCardText: Color,
    val heroCardSubtle: Color,
    val heartAccent: Color,
    val distanceAccent: Color,
    val sleepDeep: Color,
    val sleepLight: Color,
    val sleepRem: Color,
    val sleepAwake: Color,
    val calorieAccent: Color,
    val positiveGreen: Color,
    val cautionAmber: Color,
    val demoBannerBg: Color,
    val demoBannerText: Color
)

private val LightExtended = QoreExtendedColors(
    canvas = Color(0xFFF6F1FF),
    surfaceLow = Color(0xFFFCF9FF),
    surfaceContainer = Color(0xFFEBE2FF),
    surfaceHigh = Color(0xFFE0D2FF),
    surfaceHighest = Color(0xFFD3C1FF),
    card = Color(0xFFFFFFFF),
    cardTintedLavender = Color(0xFFE2D4FF),
    onCardLavender = Color(0xFF20006B),
    cardTintedRose = Color(0xFFFFD6E4),
    onCardRose = Color(0xFF5A0024),
    cardTintedAmber = Color(0xFFFFEFE0),
    onCardAmber = Color(0xFF4A2500),
    cardTintedMint = Color(0xFFBDF7DF),
    onCardMint = Color(0xFF003B26),
    cardTintedSky = Color(0xFFCDE0FF),
    onCardSky = Color(0xFF002366),
    dividerSubtle = Color(0xFFDAD0F2),
    textPrimary = Color(0xFF150F2B),
    textSecondary = Color(0xFF594E78),
    accentPrimary = Color(0xFF5B32FF),
    onAccentPrimary = Color.White,
    accentSoft = Color(0xFFD5C4FF),
    heroCardBg = Color(0xFFDED0FF),
    heroCardText = Color(0xFF1B0063),
    heroCardSubtle = Color(0xFF472F94),
    heartAccent = Color(0xFFE82262),
    distanceAccent = Color(0xFF1E5BFF),
    sleepDeep = Color(0xFF3E1FD9),
    sleepLight = Color(0xFF7254F2),
    sleepRem = Color(0xFFA994FF),
    sleepAwake = Color(0xFFFF7A00),
    calorieAccent = Color(0xFFE85D04),
    positiveGreen = Color(0xFF009B6B),
    cautionAmber = Color(0xFFD97706),
    demoBannerBg = Color(0xFFE8DEFF),
    demoBannerText = Color(0xFF280C78)
)

private val DarkExtended = QoreExtendedColors(
    canvas = Color(0xFF0C0918),
    surfaceLow = Color(0xFF141028),
    surfaceContainer = Color(0xFF211A3F),
    surfaceHigh = Color(0xFF2C2352),
    surfaceHighest = Color(0xFF382C66),
    card = Color(0xFF1A1433),
    cardTintedLavender = Color(0xFF352473),
    onCardLavender = Color(0xFFEEE8FF),
    cardTintedRose = Color(0xFF5C1532),
    onCardRose = Color(0xFFFFD6E5),
    cardTintedAmber = Color(0xFF332318),
    onCardAmber = Color(0xFFFFE5CC),
    cardTintedMint = Color(0xFF0B4533),
    onCardMint = Color(0xFFB5FADF),
    cardTintedSky = Color(0xFF152F73),
    onCardSky = Color(0xFFD6E4FF),
    dividerSubtle = Color(0xFF33285C),
    textPrimary = Color(0xFFF6F2FF),
    textSecondary = Color(0xFFB9AEE0),
    accentPrimary = Color(0xFFB49CFF),
    onAccentPrimary = Color(0xFF1E006B),
    accentSoft = Color(0xFF423185),
    heroCardBg = Color(0xFF2F1F6B),
    heroCardText = Color(0xFFF5F0FF),
    heroCardSubtle = Color(0xFFCDBFFF),
    heartAccent = Color(0xFFFF5C8A),
    distanceAccent = Color(0xFF6B9EFF),
    sleepDeep = Color(0xFF6A4DFF),
    sleepLight = Color(0xFF9680FF),
    sleepRem = Color(0xFFC8BCFF),
    sleepAwake = Color(0xFFFF9E3D),
    calorieAccent = Color(0xFFFF9248),
    positiveGreen = Color(0xFF34E0A1),
    cautionAmber = Color(0xFFFFB74D),
    demoBannerBg = Color(0xFF2B2252),
    demoBannerText = Color(0xFFE8E0FF)
)

val LocalQoreColors = staticCompositionLocalOf { LightExtended }

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF5B32FF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDED0FF),
    onPrimaryContainer = Color(0xFF1B0063),
    secondary = Color(0xFF7B4DFF),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEBE2FF),
    onSecondaryContainer = Color(0xFF210A63),
    tertiary = Color(0xFFE82262),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD6E4),
    onTertiaryContainer = Color(0xFF5A0024),
    background = Color(0xFFF6F1FF),
    onBackground = Color(0xFF150F2B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF150F2B),
    surfaceVariant = Color(0xFFE6DCFF),
    onSurfaceVariant = Color(0xFF594E78),
    outline = Color(0xFFC7B9EB)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFB49CFF),
    onPrimary = Color(0xFF1E006B),
    primaryContainer = Color(0xFF352473),
    onPrimaryContainer = Color(0xFFEEE8FF),
    secondary = Color(0xFFC8B8FF),
    onSecondary = Color(0xFF251263),
    secondaryContainer = Color(0xFF2A2050),
    onSecondaryContainer = Color(0xFFEFEAFF),
    tertiary = Color(0xFFFF5C8A),
    onTertiary = Color(0xFF5E0023),
    tertiaryContainer = Color(0xFF5C1532),
    onTertiaryContainer = Color(0xFFFFD6E5),
    background = Color(0xFF0C0918),
    onBackground = Color(0xFFF6F2FF),
    surface = Color(0xFF1A1433),
    onSurface = Color(0xFFF6F2FF),
    surfaceVariant = Color(0xFF2C2352),
    onSurfaceVariant = Color(0xFFB9AEE0),
    outline = Color(0xFF473A75)
)

@OptIn(ExperimentalTextApi::class)
private fun robotoFlexFamily(
    weight: Int,
    width: Float,
    grade: Int,
    opticalSize: Float
): FontFamily = FontFamily(
    Font(
        resId = R.font.roboto_flex,
        weight = FontWeight(weight),
        variationSettings = FontVariation.Settings(
            FontVariation.weight(weight),
            FontVariation.width(width),
            FontVariation.grade(grade),
            FontVariation.opticalSizing(opticalSize.sp)
        )
    )
)

/**
 * 100% Roboto Flex variable-font typography system:
 * - Emphasized wide bold axes for Display, Headline, and Title styles.
 * - Clean, balanced optical axes for Body and Label styles.
 */
private val QoreTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = robotoFlexFamily(weight = 800, width = 115f, grade = 40, opticalSize = 52f),
        fontSize = 52.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-1.6).sp,
        lineHeight = 54.sp,
        fontFeatureSettings = "tnum"
    ),
    displayMedium = TextStyle(
        fontFamily = robotoFlexFamily(weight = 800, width = 114f, grade = 35, opticalSize = 40f),
        fontSize = 40.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-1.0).sp,
        lineHeight = 44.sp,
        fontFeatureSettings = "tnum"
    ),
    displaySmall = TextStyle(
        fontFamily = robotoFlexFamily(weight = 750, width = 112f, grade = 30, opticalSize = 34f),
        fontSize = 34.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.6).sp,
        lineHeight = 38.sp,
        fontFeatureSettings = "tnum"
    ),
    headlineLarge = TextStyle(
        fontFamily = robotoFlexFamily(weight = 800, width = 116f, grade = 35, opticalSize = 30f),
        fontSize = 30.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.5).sp,
        lineHeight = 34.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = robotoFlexFamily(weight = 750, width = 114f, grade = 30, opticalSize = 26f),
        fontSize = 26.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
        lineHeight = 30.sp
    ),
    titleLarge = TextStyle(
        fontFamily = robotoFlexFamily(weight = 700, width = 112f, grade = 25, opticalSize = 21f),
        fontSize = 21.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = robotoFlexFamily(weight = 700, width = 108f, grade = 15, opticalSize = 16f),
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.05).sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = robotoFlexFamily(weight = 500, width = 100f, grade = 0, opticalSize = 15f),
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = robotoFlexFamily(weight = 400, width = 100f, grade = 0, opticalSize = 13f),
        fontSize = 13.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 19.sp
    ),
    labelLarge = TextStyle(
        fontFamily = robotoFlexFamily(weight = 650, width = 104f, grade = 10, opticalSize = 14f),
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = robotoFlexFamily(weight = 600, width = 102f, grade = 5, opticalSize = 12f),
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = robotoFlexFamily(weight = 600, width = 100f, grade = 0, opticalSize = 11f),
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 14.sp
    )
)

private val QoreShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

object ExpressiveShapes {
    val HeroTopCard = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp, bottomStart = 18.dp, bottomEnd = 32.dp)
    val AsymmetricStart = RoundedCornerShape(topStart = 30.dp, topEnd = 12.dp, bottomStart = 30.dp, bottomEnd = 18.dp)
    val AsymmetricEnd = RoundedCornerShape(topStart = 12.dp, topEnd = 30.dp, bottomStart = 18.dp, bottomEnd = 30.dp)
    val GroupTop = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
    val GroupMiddle = RoundedCornerShape(6.dp)
    val GroupBottom = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 26.dp, bottomEnd = 26.dp)
    val GroupSingle = RoundedCornerShape(26.dp)
    val Pill = RoundedCornerShape(percent = 50)
}

@Composable
fun QoreHealthTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    useDynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val supportsDynamic = useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val baseScheme = if (supportsDynamic) {
        val candidate = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        // Luminance guard: never allow a dark wallpaper scheme to leak into Light Mode or vice versa
        val validContrast = if (isDark) {
            candidate.background.luminance() < 0.5f
        } else {
            candidate.background.luminance() > 0.5f
        }
        if (validContrast) candidate else if (isDark) DarkColorScheme else LightColorScheme
    } else {
        if (isDark) DarkColorScheme else LightColorScheme
    }

    val extended = if (supportsDynamic) {
        val base = if (isDark) DarkExtended else LightExtended
        val heroBg = if (isDark) {
            lerp(baseScheme.primaryContainer, baseScheme.primary, 0.14f)
        } else {
            lerp(baseScheme.primaryContainer, baseScheme.primary, 0.08f)
        }
        val safeCanvas = if (isDark) {
            if (baseScheme.background.luminance() < 0.5f) baseScheme.background else DarkExtended.canvas
        } else {
            if (baseScheme.background.luminance() > 0.5f) baseScheme.background else LightExtended.canvas
        }
        base.copy(
            canvas = safeCanvas,
            surfaceLow = baseScheme.surfaceContainerLow,
            surfaceContainer = baseScheme.surfaceContainer,
            surfaceHigh = baseScheme.surfaceContainerHigh,
            surfaceHighest = baseScheme.surfaceContainerHighest,
            card = if (isDark) baseScheme.surfaceContainerLow else Color.White,
            textPrimary = baseScheme.onBackground,
            textSecondary = baseScheme.onSurfaceVariant,
            accentPrimary = baseScheme.primary,
            onAccentPrimary = baseScheme.onPrimary,
            accentSoft = baseScheme.primaryContainer,
            heroCardBg = heroBg,
            heroCardText = baseScheme.onPrimaryContainer,
            heroCardSubtle = baseScheme.onPrimaryContainer.copy(alpha = 0.78f),
            cardTintedLavender = baseScheme.secondaryContainer,
            onCardLavender = baseScheme.onSecondaryContainer,
            demoBannerBg = baseScheme.secondaryContainer,
            demoBannerText = baseScheme.onSecondaryContainer,
            sleepDeep = baseScheme.primary,
            sleepLight = lerp(baseScheme.primary, baseScheme.secondaryContainer, 0.36f),
            sleepRem = lerp(baseScheme.primary, baseScheme.secondaryContainer, 0.62f)
        )
    } else {
        if (isDark) DarkExtended else LightExtended
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            val window = activity.window
            window.setBackgroundDrawable(ColorDrawable(extended.canvas.toArgb()))
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
            if (activity is ComponentActivity) {
                val barStyle = if (isDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                }
                activity.enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }
        }
    }

    CompositionLocalProvider(LocalQoreColors provides extended) {
        MaterialTheme(
            colorScheme = baseScheme,
            typography = QoreTypography,
            shapes = QoreShapes,
            content = content
        )
    }
}

object QoreTheme {
    val colors: QoreExtendedColors
        @Composable get() = LocalQoreColors.current
}
