package com.myfit.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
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

/** Fixed brand palette: calm dark neutrals with one energetic green, so the app looks the same on every phone. */
private val DarkColors = darkColorScheme(
    primary = Color(0xFF4ADE80),
    onPrimary = Color(0xFF04210F),
    primaryContainer = Color(0xFF173B26),
    onPrimaryContainer = Color(0xFFC6F6D5),
    secondary = Color(0xFF9FB3A6),
    onSecondary = Color(0xFF0E1A13),
    secondaryContainer = Color(0xFF26302A),
    onSecondaryContainer = Color(0xFFDCE7DF),
    tertiary = Color(0xFFFB923C),
    onTertiary = Color(0xFF2E1300),
    tertiaryContainer = Color(0xFF4A2508),
    onTertiaryContainer = Color(0xFFFFDCC2),
    error = Color(0xFFF87171),
    onError = Color(0xFF2D0606),
    errorContainer = Color(0xFF4C1515),
    onErrorContainer = Color(0xFFFFD9D9),
    background = Color(0xFF0D1012),
    onBackground = Color(0xFFE9EDF0),
    surface = Color(0xFF0D1012),
    onSurface = Color(0xFFE9EDF0),
    surfaceVariant = Color(0xFF20262B),
    onSurfaceVariant = Color(0xFF9DA7B0),
    surfaceContainerLowest = Color(0xFF090B0C),
    surfaceContainerLow = Color(0xFF121619),
    surfaceContainer = Color(0xFF161B1F),
    surfaceContainerHigh = Color(0xFF1C2227),
    surfaceContainerHighest = Color(0xFF242B31),
    outline = Color(0xFF465058),
    outlineVariant = Color(0xFF2A3238),
    inverseSurface = Color(0xFFE9EDF0),
    inverseOnSurface = Color(0xFF161B1F),
    inversePrimary = Color(0xFF15803D),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF15803D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD3F5DE),
    onPrimaryContainer = Color(0xFF07361A),
    secondary = Color(0xFF52635A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE3ECE6),
    onSecondaryContainer = Color(0xFF17231C),
    tertiary = Color(0xFFC2410C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE4D1),
    onTertiaryContainer = Color(0xFF3B1503),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF450A0A),
    background = Color(0xFFF4F6F7),
    onBackground = Color(0xFF14181B),
    surface = Color(0xFFF4F6F7),
    onSurface = Color(0xFF14181B),
    surfaceVariant = Color(0xFFE6EAED),
    onSurfaceVariant = Color(0xFF56616B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAFBFB),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEEF1F3),
    surfaceContainerHighest = Color(0xFFE6EAED),
    outline = Color(0xFFA3ADB5),
    outlineVariant = Color(0xFFDDE2E6),
    inverseSurface = Color(0xFF22282C),
    inverseOnSurface = Color(0xFFEFF2F4),
    inversePrimary = Color(0xFF4ADE80),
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
    carbs = Color(0xFFFBBF24),
    fat = Color(0xFFC084FC),
    heroStart = Color(0xFF1F5135),
    heroEnd = Color(0xFF12291C),
    onHero = Color(0xFFF0FFF4),
)

private val LightFit = FitColors(
    protein = Color(0xFF2563EB),
    carbs = Color(0xFFD97706),
    fat = Color(0xFF9333EA),
    heroStart = Color(0xFF15803D),
    heroEnd = Color(0xFF0F5C2C),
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
    CompositionLocalProvider(LocalFitColors provides if (dark) DarkFit else LightFit) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = AppType,
            shapes = AppShapes,
            content = content,
        )
    }
}
