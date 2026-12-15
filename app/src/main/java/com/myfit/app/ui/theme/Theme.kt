package com.myfit.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** "Ember" palette: warm charcoal with a hot orange-to-pink accent, plus cool cyan for contrast. Same on every phone. */
private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF7A3D),
    onPrimary = Color(0xFF2B0E00),
    primaryContainer = Color(0xFF5A2A14),
    onPrimaryContainer = Color(0xFFFFDBC9),
    secondary = Color(0xFFFFB38A),
    onSecondary = Color(0xFF2E1103),
    secondaryContainer = Color(0xFF3B2A24),
    onSecondaryContainer = Color(0xFFFFC7A8),
    tertiary = Color(0xFF38D9F5),
    onTertiary = Color(0xFF00242C),
    tertiaryContainer = Color(0xFF0B3A44),
    onTertiaryContainer = Color(0xFFC9F5FF),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF2D0606),
    errorContainer = Color(0xFF4C1515),
    onErrorContainer = Color(0xFFFFD9D9),
    background = Color(0xFF0F0D10),
    onBackground = Color(0xFFF2ECEE),
    surface = Color(0xFF0F0D10),
    onSurface = Color(0xFFF2ECEE),
    surfaceVariant = Color(0xFF2A2427),
    onSurfaceVariant = Color(0xFFB0A5AA),
    surfaceContainerLowest = Color(0xFF0A090B),
    surfaceContainerLow = Color(0xFF151216),
    surfaceContainer = Color(0xFF1B171C),
    surfaceContainerHigh = Color(0xFF231E24),
    surfaceContainerHighest = Color(0xFF2C262D),
    outline = Color(0xFF574C52),
    outlineVariant = Color(0xFF332C31),
    inverseSurface = Color(0xFFF2ECEE),
    inverseOnSurface = Color(0xFF1B171C),
    inversePrimary = Color(0xFFC2410C),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFFE2531B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFE3D5),
    onPrimaryContainer = Color(0xFF3D1300),
    secondary = Color(0xFFB4532A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFE6D9),
    onSecondaryContainer = Color(0xFF7A2E0E),
    tertiary = Color(0xFF0E8FA8),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD3F4FB),
    onTertiaryContainer = Color(0xFF00313B),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF450A0A),
    background = Color(0xFFFBF7F5),
    onBackground = Color(0xFF1C1517),
    surface = Color(0xFFFBF7F5),
    onSurface = Color(0xFF1C1517),
    surfaceVariant = Color(0xFFF1E8E5),
    onSurfaceVariant = Color(0xFF6A5C60),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFDFAF9),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF6EFEC),
    surfaceContainerHighest = Color(0xFFF0E7E3),
    outline = Color(0xFFB8A9AD),
    outlineVariant = Color(0xFFEADFDC),
    inverseSurface = Color(0xFF2A2225),
    inverseOnSurface = Color(0xFFF7F0F2),
    inversePrimary = Color(0xFFFF9A66),
)

/** Extra colours Material doesn't have a slot for: one per macro. */
@Immutable
data class FitColors(
    val protein: Color,
    val carbs: Color,
    val fat: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val onHero: Color,
)

private val DarkFit = FitColors(
    protein = Color(0xFF60A5FA),
    carbs = Color(0xFFFACC15),
    fat = Color(0xFFC084FC),
    heroStart = Color(0xFFFF6A2B),
    heroEnd = Color(0xFFD6246E),
    onHero = Color(0xFFFFFFFF),
)

private val LightFit = FitColors(
    protein = Color(0xFF2563EB),
    carbs = Color(0xFFCA8A04),
    fat = Color(0xFF9333EA),
    heroStart = Color(0xFFFF6A2B),
    heroEnd = Color(0xFFD6246E),
    onHero = Color(0xFFFFFFFF),
)

private val LocalFitColors = staticCompositionLocalOf { DarkFit }

object Fit {
    val colors: FitColors
        @Composable @ReadOnlyComposable get() = LocalFitColors.current
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

private val base = Typography()
private val AppType = Typography(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-1).sp),
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge,
    bodyMedium = base.bodyMedium,
    bodySmall = base.bodySmall.copy(lineHeight = 18.sp),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    labelMedium = base.labelMedium.copy(fontWeight = FontWeight.Medium),
    labelSmall = base.labelSmall.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.6.sp),
)

/** Small caps-style label used above sections ("TODAY", "MACROS"). */
val OverlineStyle: TextStyle
    @Composable @ReadOnlyComposable get() = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp)

@Composable
fun MyFitTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val colors = if (dark) DarkColors else LightColors
    CompositionLocalProvider(LocalFitColors provides if (dark) DarkFit else LightFit) {
        MaterialTheme(colorScheme = colors, typography = AppType, shapes = AppShapes) {
            // Screens sit on a transparent Scaffold over the living background, so nothing sets a text colour
            // and Compose falls back to black. Give every plain Text the theme's readable colour instead.
            CompositionLocalProvider(LocalContentColor provides colors.onBackground, content = content)
        }
    }
}
