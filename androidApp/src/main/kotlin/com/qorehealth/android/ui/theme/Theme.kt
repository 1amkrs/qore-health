package com.qorehealth.android.ui.theme

import android.app.Activity
import android.os.Build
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
 * Material 3 Expressive semantic colour & tonal surface tokens.
 * Anchored in a rich purple, indigo, and violet brand foundation with
 * distinct high-contrast tonal accents for each health domain.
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
    canvas = Color(0xFFF5F1FC),
    surfaceLow = Color(0xFFFAF8FF),
    surfaceContainer = Color(0xFFECE6F8),
    surfaceHigh = Color(0xFFE4DCF4),
    surfaceHighest = Color(0xFFDBD2EE),
    card = Color(0xFFFFFFFF),
    cardTintedLavender = Color(0xFFE8E0FF),
    onCardLavender = Color(0xFF211259),
    cardTintedRose = Color(0xFFFFE2EA),
    onCardRose = Color(0xFF4F0A22),
    cardTintedAmber = Color(0xFFFFE8CE),
    onCardAmber = Color(0xFF4D2300),
    cardTintedMint = Color(0xFFD5F5E7),
    onCardMint = Color(0xFF003827),
    cardTintedSky = Color(0xFFDCE6FF),
    onCardSky = Color(0xFF0C2260),
    dividerSubtle = Color(0xFFDFD8EE),
    textPrimary = Color(0xFF171326),
    textSecondary = Color(0xFF5F5874),
    accentPrimary = Color(0xFF4834C2),
    onAccentPrimary = Color.White,
    accentSoft = Color(0xFFD7CEFF),
    heroCardBg = Color(0xFFE6DDFF),
    heroCardText = Color(0xFF1B0F4D),
    heroCardSubtle = Color(0xFF4E4085),
    heartAccent = Color(0xFFD42C60),
    distanceAccent = Color(0xFF2B54C9),
    sleepDeep = Color(0xFF34229E),
    sleepLight = Color(0xFF6B59DC),
    sleepRem = Color(0xFFA296F5),
    sleepAwake = Color(0xFFEB7D1E),
    calorieAccent = Color(0xFFC95A08),
    positiveGreen = Color(0xFF0E7C52),
    cautionAmber = Color(0xFFA65B00),
    demoBannerBg = Color(0xFFFFE9BD),
    demoBannerText = Color(0xFF5C3500)
)

private val DarkExtended = QoreExtendedColors(
    canvas = Color(0xFF0E0C1A),
    surfaceLow = Color(0xFF151226),
    surfaceContainer = Color(0xFF1E1A33),
    surfaceHigh = Color(0xFF272241),
    surfaceHighest = Color(0xFF322C50),
    card = Color(0xFF1C1830),
    cardTintedLavender = Color(0xFF2E2460),
    onCardLavender = Color(0xFFEAE3FF),
    cardTintedRose = Color(0xFF4A182B),
    onCardRose = Color(0xFFFFD8E3),
    cardTintedAmber = Color(0xFF45280D),
    onCardAmber = Color(0xFFFFDFBA),
    cardTintedMint = Color(0xFF10382C),
    onCardMint = Color(0xFFBDF5DC),
    cardTintedSky = Color(0xFF1A2B5E),
    onCardSky = Color(0xFFD9E3FF),
    dividerSubtle = Color(0xFF302A4D),
    textPrimary = Color(0xFFF3EFFB),
    textSecondary = Color(0xFFB1A9C9),
    accentPrimary = Color(0xFFA899FF),
    onAccentPrimary = Color(0xFF1D105C),
    accentSoft = Color(0xFF3A3075),
    heroCardBg = Color(0xFF282054),
    heroCardText = Color(0xFFF3EEFF),
    heroCardSubtle = Color(0xFFC4B8F5),
    heartAccent = Color(0xFFFF6E93),
    distanceAccent = Color(0xFF8AA8FF),
    sleepDeep = Color(0xFF5C4CE0),
    sleepLight = Color(0xFF8E7FF7),
    sleepRem = Color(0xFFC1B7FF),
    sleepAwake = Color(0xFFFFA54D),
    calorieAccent = Color(0xFFFFA057),
    positiveGreen = Color(0xFF4AD696),
    cautionAmber = Color(0xFFFFB85C),
    demoBannerBg = Color(0xFF3E2D0F),
    demoBannerText = Color(0xFFFFDB94)
)

val LocalQoreColors = staticCompositionLocalOf { LightExtended }

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF4834C2),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6DDFF),
    onPrimaryContainer = Color(0xFF1B0F4D),
    secondary = Color(0xFF6255A6),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFECE6F8),
    onSecondaryContainer = Color(0xFF211748),
    tertiary = Color(0xFFD42C60),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE2EA),
    onTertiaryContainer = Color(0xFF4F0A22),
    background = Color(0xFFF5F1FC),
    onBackground = Color(0xFF171326),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF171326),
    surfaceVariant = Color(0xFFE8E1F5),
    onSurfaceVariant = Color(0xFF5F5874),
    outline = Color(0xFFCBC2DE)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFA899FF),
    onPrimary = Color(0xFF1D105C),
    primaryContainer = Color(0xFF2E2460),
    onPrimaryContainer = Color(0xFFEAE3FF),
    secondary = Color(0xFFBDB3F5),
    onSecondary = Color(0xFF23194F),
    secondaryContainer = Color(0xFF272241),
    onSecondaryContainer = Color(0xFFECE6FF),
    tertiary = Color(0xFFFF6E93),
    onTertiary = Color(0xFF5B0021),
    tertiaryContainer = Color(0xFF4A182B),
    onTertiaryContainer = Color(0xFFFFD8E3),
    background = Color(0xFF0E0C1A),
    onBackground = Color(0xFFF3EFFB),
    surface = Color(0xFF1C1830),
    onSurface = Color(0xFFF3EFFB),
    surfaceVariant = Color(0xFF272241),
    onSurfaceVariant = Color(0xFFB1A9C9),
    outline = Color(0xFF423A66)
)

@OptIn(ExperimentalTextApi::class)
private fun robotoFlexDisplayFamily(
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

private val NotoSansFamily = FontFamily(
    Font(R.font.noto_sans_regular, FontWeight.Normal),
    Font(R.font.noto_sans_medium, FontWeight.Medium),
    Font(R.font.noto_sans_semibold, FontWeight.SemiBold),
    Font(R.font.noto_sans_bold, FontWeight.Bold)
)

private val QoreTypography = Typography(
    // md.sys.typescale.emphasized — Roboto Flex variable font (wide, bold, expressive)
    displayLarge = TextStyle(
        fontFamily = robotoFlexDisplayFamily(weight = 800, width = 115f, grade = 40, opticalSize = 52f),
        fontSize = 52.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-1.6).sp,
        lineHeight = 54.sp,
        fontFeatureSettings = "tnum"
    ),
    displayMedium = TextStyle(
        fontFamily = robotoFlexDisplayFamily(weight = 800, width = 114f, grade = 35, opticalSize = 40f),
        fontSize = 40.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-1.0).sp,
        lineHeight = 44.sp,
        fontFeatureSettings = "tnum"
    ),
    displaySmall = TextStyle(
        fontFamily = robotoFlexDisplayFamily(weight = 750, width = 112f, grade = 30, opticalSize = 34f),
        fontSize = 34.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.6).sp,
        lineHeight = 38.sp,
        fontFeatureSettings = "tnum"
    ),
    headlineLarge = TextStyle(
        fontFamily = robotoFlexDisplayFamily(weight = 800, width = 116f, grade = 35, opticalSize = 30f),
        fontSize = 30.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.5).sp,
        lineHeight = 34.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = robotoFlexDisplayFamily(weight = 750, width = 114f, grade = 30, opticalSize = 26f),
        fontSize = 26.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
        lineHeight = 30.sp
    ),
    titleLarge = TextStyle(
        fontFamily = robotoFlexDisplayFamily(weight = 700, width = 112f, grade = 25, opticalSize = 21f),
        fontSize = 21.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = robotoFlexDisplayFamily(weight = 700, width = 108f, grade = 15, opticalSize = 16f),
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.05).sp,
        lineHeight = 22.sp
    ),
    // Noto Sans — crisp, highly legible body & UI labels
    bodyLarge = TextStyle(
        fontFamily = NotoSansFamily,
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = NotoSansFamily,
        fontSize = 13.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 19.sp
    ),
    labelLarge = TextStyle(
        fontFamily = NotoSansFamily,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = NotoSansFamily,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = NotoSansFamily,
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

/**
 * Signature Material 3 Expressive corner shapes for grouped lists and
 * asymmetrical bento tiles.
 */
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
    useDynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val baseScheme = if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (isDark) DarkColorScheme else LightColorScheme
    }

    val extended = if (isDark) {
        if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            DarkExtended.copy(
                canvas = baseScheme.background,
                accentPrimary = baseScheme.primary,
                onAccentPrimary = baseScheme.onPrimary,
                heroCardBg = baseScheme.primaryContainer,
                heroCardText = baseScheme.onPrimaryContainer,
                cardTintedLavender = baseScheme.secondaryContainer,
                card = baseScheme.surfaceContainer
            )
        } else DarkExtended
    } else {
        if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            LightExtended.copy(
                canvas = baseScheme.background,
                accentPrimary = baseScheme.primary,
                onAccentPrimary = baseScheme.onPrimary,
                heroCardBg = baseScheme.primaryContainer,
                heroCardText = baseScheme.onPrimaryContainer,
                cardTintedLavender = baseScheme.secondaryContainer,
                card = baseScheme.surfaceContainerLow
            )
        } else LightExtended
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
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
