package com.paradox.orientationultra.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.paradox.orientationultra.domain.model.ThemeMode

private val DarkColors = darkColorScheme(
    primary = Color(0xFFF2F2F3),
    onPrimary = Color(0xFF111112),
    primaryContainer = Color(0xFF2C2C2F),
    onPrimaryContainer = Color(0xFFF5F5F6),
    secondary = Color(0xFFBDBDC2),
    onSecondary = Color(0xFF111112),
    secondaryContainer = Color(0xFF2A2A2D),
    onSecondaryContainer = Color(0xFFEDEDEF),
    background = Color(0xFF0E0E0F),
    onBackground = Color(0xFFF4F4F5),
    surface = Color(0xFF0E0E0F),
    onSurface = Color(0xFFF4F4F5),
    surfaceVariant = Color(0xFF1C1C1E),
    onSurfaceVariant = Color(0xFFA6A6AB),
    surfaceContainerLowest = Color(0xFF0A0A0B),
    surfaceContainerLow = Color(0xFF131314),
    surfaceContainer = Color(0xFF171719),
    surfaceContainerHigh = Color(0xFF1C1C1E),
    surfaceContainerHighest = Color(0xFF252527),
    outline = Color(0xFF3C3C3F),
    outlineVariant = Color(0xFF2B2B2E),
    error = Color(0xFFF2A39C),
    onError = Color(0xFF2B0B08),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF151517),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE4E4E7),
    onPrimaryContainer = Color(0xFF151517),
    secondary = Color(0xFF55555B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE8E8EB),
    onSecondaryContainer = Color(0xFF1B1B1E),
    background = Color(0xFFF7F7F8),
    onBackground = Color(0xFF151517),
    surface = Color(0xFFF7F7F8),
    onSurface = Color(0xFF151517),
    surfaceVariant = Color(0xFFEDEDEF),
    onSurfaceVariant = Color(0xFF5C5C62),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F2F4),
    surfaceContainer = Color(0xFFEEEEF0),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFE6E6E9),
    outline = Color(0xFFC6C6CB),
    outlineVariant = Color(0xFFDCDCE0),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
)

/** Muted status colours (no neon). */
@Immutable
data class StatusColors(val good: Color, val warning: Color)

val LocalStatusColors = staticCompositionLocalOf { StatusColors(Color(0xFF9CCFA4), Color(0xFFE2B04A)) }

private val AppTypography = Typography().let { t ->
    t.copy(
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.Medium),
    )
}

@Composable
fun OrientationUltraTheme(themeMode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val statusColors = if (dark) StatusColors(Color(0xFF9CCFA4), Color(0xFFE2B04A)) else StatusColors(Color(0xFF2E7D45), Color(0xFF9A6400))
    androidx.compose.runtime.CompositionLocalProvider(LocalStatusColors provides statusColors) {
        MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, typography = AppTypography, content = content)
    }
}
