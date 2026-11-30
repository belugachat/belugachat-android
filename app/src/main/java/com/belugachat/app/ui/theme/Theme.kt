package com.belugachat.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.belugachat.app.R

private val Dark = darkColorScheme(
    primary = Color(0xFF6B93FF),
    onPrimary = Color(0xFF0B1120),
    primaryContainer = Color(0xFF1E2B4D),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFFA1A7B3),
    onSecondary = Color(0xFF16181D),
    secondaryContainer = Color(0xFF262B38),
    onSecondaryContainer = Color(0xFFF3F4F6),
    tertiary = Color(0xFFFBBF24),
    tertiaryContainer = Color(0xFF3B2E12),
    onTertiaryContainer = Color(0xFFFDE68A),
    background = Color(0xFF16181D),
    onBackground = Color(0xFFF3F4F6),
    surface = Color(0xFF16181D),
    onSurface = Color(0xFFF3F4F6),
    surfaceVariant = Color(0xFF21242C),
    onSurfaceVariant = Color(0xFF9CA3AF),
    surfaceContainerLowest = Color(0xFF111318),
    surfaceContainerLow = Color(0xFF1B1E25),
    surfaceContainer = Color(0xFF21242C),
    surfaceContainerHigh = Color(0xFF262B38),
    surfaceContainerHighest = Color(0xFF2E323D),
    outline = Color(0xFF3E4452),
    outlineVariant = Color(0xFF2E323D),
    error = Color(0xFFF87171),
    errorContainer = Color(0xFF35191F),
    onErrorContainer = Color(0xFFFECACA),
)

private val Light = lightColorScheme(
    primary = Color(0xFF3B6BFF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEEF3FF),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF4B5563),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF4F6FA),
    onSecondaryContainer = Color(0xFF111827),
    tertiary = Color(0xFFD97706),
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF111827),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFF4F6FA),
    onSurfaceVariant = Color(0xFF6B7280),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFF4F6FA),
    surfaceContainerHigh = Color(0xFFEAEFF7),
    surfaceContainerHighest = Color(0xFFE5E9F2),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE5E9F2),
    error = Color(0xFFDC2626),
    errorContainer = Color(0xFFFEF2F2),
    onErrorContainer = Color(0xFF7F1D1D),
)

private val Manrope = FontFamily(
    Font(R.font.manrope_regular, FontWeight.Normal),
    Font(R.font.manrope_medium, FontWeight.Medium),
    Font(R.font.manrope_semibold, FontWeight.SemiBold),
    Font(R.font.manrope_bold, FontWeight.Bold),
)

private fun TextStyle.ui(): TextStyle = copy(fontFamily = Manrope)

private val AppTypography = Typography().let { base ->
    base.copy(
        displayLarge = base.displayLarge.ui(),
        displayMedium = base.displayMedium.ui(),
        displaySmall = base.displaySmall.ui(),
        headlineLarge = base.headlineLarge.ui().copy(fontWeight = FontWeight.Bold),
        headlineMedium = base.headlineMedium.ui().copy(fontWeight = FontWeight.Bold),
        headlineSmall = base.headlineSmall.ui().copy(
            fontSize = 20.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.2).sp,
        ),
        titleLarge = base.titleLarge.ui().copy(
            fontSize = 17.sp,
            lineHeight = 23.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.1).sp,
        ),
        titleMedium = base.titleMedium.ui().copy(
            fontSize = 15.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.sp,
        ),
        titleSmall = base.titleSmall.ui().copy(
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.sp,
        ),
        bodyLarge = base.bodyLarge.ui().copy(
            fontSize = 14.5.sp,
            lineHeight = 21.5.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = 0.sp,
        ),
        bodyMedium = base.bodyMedium.ui().copy(
            fontSize = 13.5.sp,
            lineHeight = 19.5.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = 0.sp,
        ),
        bodySmall = base.bodySmall.ui().copy(
            fontSize = 12.sp,
            lineHeight = 16.5.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = 0.sp,
        ),
        labelLarge = base.labelLarge.ui().copy(
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.sp,
        ),
        labelMedium = base.labelMedium.ui().copy(
            fontSize = 11.5.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.1.sp,
        ),
        labelSmall = base.labelSmall.ui().copy(
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.2.sp,
        ),
    )
}

val MonoStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 17.5.sp)

val LocalDarkTheme = staticCompositionLocalOf { false }
val LocalTextScale = staticCompositionLocalOf { 1.0f }
val LocalMonoStyle = staticCompositionLocalOf { MonoStyle }

data class AccentOption(
    val id: String,
    val label: String,
    val lightPrimary: Color,
    val lightOnPrimary: Color,
    val lightContainer: Color,
    val lightOnContainer: Color,
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkContainer: Color,
    val darkOnContainer: Color,
)

object AccentPalettes {
    val presets: List<AccentOption> = listOf(
        AccentOption(
            id = "arctic",
            label = "Arctic Blue",
            lightPrimary = Color(0xFF3B6BFF),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightContainer = Color(0xFFEEF3FF),
            lightOnContainer = Color(0xFF1E3A8A),
            darkPrimary = Color(0xFF6B93FF),
            darkOnPrimary = Color(0xFF0B1120),
            darkContainer = Color(0xFF1E2B4D),
            darkOnContainer = Color(0xFFDBEAFE),
        ),
        AccentOption(
            id = "emerald",
            label = "Emerald",
            lightPrimary = Color(0xFF0F766E),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightContainer = Color(0xFFCCFBF1),
            lightOnContainer = Color(0xFF134E4A),
            darkPrimary = Color(0xFF2DD4BF),
            darkOnPrimary = Color(0xFF042F2E),
            darkContainer = Color(0xFF115E59),
            darkOnContainer = Color(0xFFCCFBF1),
        ),
        AccentOption(
            id = "violet",
            label = "Violet",
            lightPrimary = Color(0xFF6D28D9),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightContainer = Color(0xFFEDE9FE),
            lightOnContainer = Color(0xFF4C1D95),
            darkPrimary = Color(0xFFA78BFA),
            darkOnPrimary = Color(0xFF1E1B4B),
            darkContainer = Color(0xFF3B2378),
            darkOnContainer = Color(0xFFEDE9FE),
        ),
        AccentOption(
            id = "amber",
            label = "Warm Amber",
            lightPrimary = Color(0xFFB45309),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightContainer = Color(0xFFFEF3C7),
            lightOnContainer = Color(0xFF78350F),
            darkPrimary = Color(0xFFFBBF24),
            darkOnPrimary = Color(0xFF1C1917),
            darkContainer = Color(0xFF452A0D),
            darkOnContainer = Color(0xFFFEF3C7),
        ),
        AccentOption(
            id = "rose",
            label = "Rose",
            lightPrimary = Color(0xFFBE123C),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightContainer = Color(0xFFFFE4E6),
            lightOnContainer = Color(0xFF881337),
            darkPrimary = Color(0xFFFB7185),
            darkOnPrimary = Color(0xFF2A0914),
            darkContainer = Color(0xFF5F132B),
            darkOnContainer = Color(0xFFFFE4E6),
        ),
        AccentOption(
            id = "mono",
            label = "Monochrome",
            lightPrimary = Color(0xFF18181B),
            lightOnPrimary = Color(0xFFFFFFFF),
            lightContainer = Color(0xFFE4E4E7),
            lightOnContainer = Color(0xFF18181B),
            darkPrimary = Color(0xFFF4F4F5),
            darkOnPrimary = Color(0xFF18181B),
            darkContainer = Color(0xFF27272A),
            darkOnContainer = Color(0xFFF4F4F5),
        ),
    )

    fun byId(id: String): AccentOption = presets.firstOrNull { it.id == id } ?: presets.first()

    fun labelFor(id: String): String = byId(id).label
}

fun belugaColorScheme(
    dark: Boolean,
    accent: String = "arctic",
    highContrast: Boolean = false,
    pureBlack: Boolean = false,
): ColorScheme {
    val base = if (dark) Dark else Light
    val palette = AccentPalettes.byId(accent)
    var scheme = if (dark) {
        base.copy(
            primary = palette.darkPrimary,
            onPrimary = palette.darkOnPrimary,
            primaryContainer = palette.darkContainer,
            onPrimaryContainer = palette.darkOnContainer,
        )
    } else {
        base.copy(
            primary = palette.lightPrimary,
            onPrimary = palette.lightOnPrimary,
            primaryContainer = palette.lightContainer,
            onPrimaryContainer = palette.lightOnContainer,
        )
    }

    if (pureBlack && dark) {
        scheme = scheme.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF0A0B0E),
            surfaceContainer = Color(0xFF12141A),
            surfaceContainerHigh = Color(0xFF1A1D26),
            surfaceContainerHighest = Color(0xFF242834),
        )
    }

    if (highContrast) {
        scheme = if (dark) {
            scheme.copy(
                onBackground = Color.White,
                onSurface = Color.White,
                onSurfaceVariant = Color(0xFFD1D5DB),
                outline = Color(0xFF9CA3AF),
                outlineVariant = Color(0xFF6B7280),
            )
        } else {
            scheme.copy(
                onBackground = Color.Black,
                onSurface = Color.Black,
                onSurfaceVariant = Color(0xFF1F2937),
                outline = Color(0xFF475569),
                outlineVariant = Color(0xFF94A3B8),
            )
        }
    }

    return scheme
}

private fun TextStyle.scaled(factor: Float): TextStyle = copy(
    fontSize = if (fontSize.isSp) (fontSize.value * factor).sp else fontSize,
    lineHeight = if (lineHeight.isSp) (lineHeight.value * factor).sp else lineHeight,
)

fun belugaTypography(scale: Float): Typography {
    val s = scale.coerceIn(0.85f, 1.50f)
    if (s == 1.0f) return AppTypography
    return AppTypography.copy(
        displayLarge = AppTypography.displayLarge.scaled(s),
        displayMedium = AppTypography.displayMedium.scaled(s),
        displaySmall = AppTypography.displaySmall.scaled(s),
        headlineLarge = AppTypography.headlineLarge.scaled(s),
        headlineMedium = AppTypography.headlineMedium.scaled(s),
        headlineSmall = AppTypography.headlineSmall.scaled(s),
        titleLarge = AppTypography.titleLarge.scaled(s),
        titleMedium = AppTypography.titleMedium.scaled(s),
        titleSmall = AppTypography.titleSmall.scaled(s),
        bodyLarge = AppTypography.bodyLarge.scaled(s),
        bodyMedium = AppTypography.bodyMedium.scaled(s),
        bodySmall = AppTypography.bodySmall.scaled(s),
        labelLarge = AppTypography.labelLarge.scaled(s),
        labelMedium = AppTypography.labelMedium.scaled(s),
        labelSmall = AppTypography.labelSmall.scaled(s),
    )
}

@Composable
fun BelugaChatTheme(
    mode: String,
    accent: String = "arctic",
    textScale: Float = 1.0f,
    highContrast: Boolean = false,
    pureBlack: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val clampedScale = textScale.coerceIn(0.85f, 1.50f)
    val colorScheme = belugaColorScheme(dark, accent, highContrast, pureBlack)
    val typography = belugaTypography(clampedScale)
    val mono = MonoStyle.scaled(clampedScale)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    CompositionLocalProvider(
        LocalDarkTheme provides dark,
        LocalTextScale provides clampedScale,
        LocalMonoStyle provides mono,
    ) {
        MaterialTheme(colorScheme = colorScheme, typography = typography, content = content)
    }
}
