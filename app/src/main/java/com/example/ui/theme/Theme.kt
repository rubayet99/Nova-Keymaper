package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val NovaDarkColorScheme = darkColorScheme(
    primary = NovaCyanPrimary,
    onPrimary = Color(0xFF001F26),
    primaryContainer = Color(0xFF003642),
    onPrimaryContainer = Color(0xFFB5F5FF),
    secondary = NovaPurpleAccent,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF2D1E57),
    onSecondaryContainer = Color(0xFFE9D5FF),
    tertiary = NovaSuccess,
    onTertiary = Color(0xFF052E16),
    background = NovaBackground,
    onBackground = NovaTextPrimary,
    surface = NovaSurface,
    onSurface = NovaTextPrimary,
    surfaceVariant = NovaSurfaceElevated,
    onSurfaceVariant = NovaTextSecondary,
    outline = NovaBorder,
    outlineVariant = Color(0xFF1E293B),
    error = NovaError,
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFF3F1219),
    onErrorContainer = Color(0xFFFECACA),
)

private val NovaLightColorScheme = lightColorScheme(
    primary = NovaLightIndigoPrimary,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = NovaLightIndigoContainer,
    onPrimaryContainer = Color(0xFF1E2A78),
    secondary = NovaLightPurpleAccent,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF2E1065),
    tertiary = NovaLightSuccess,
    onTertiary = Color(0xFFFFFFFF),
    background = NovaLightBackground,
    onBackground = NovaLightTextPrimary,
    surface = NovaLightSurface,
    onSurface = NovaLightTextPrimary,
    surfaceVariant = NovaLightSurfaceElevated,
    onSurfaceVariant = NovaLightTextSecondary,
    outline = NovaLightBorder,
    outlineVariant = Color(0xFFE5E7EB),
    error = NovaLightError,
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
)

val NovaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

val LocalNovaColors = staticCompositionLocalOf { LightNovaExtendedColors }

enum class ThemeMode {
    LIGHT,
    DARK,
    SYSTEM,
}

@Composable
fun NovaKeymapperTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit,
) {
    val useDarkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (useDarkTheme) NovaDarkColorScheme else NovaLightColorScheme
    val extendedColors = if (useDarkTheme) DarkNovaExtendedColors else LightNovaExtendedColors

    CompositionLocalProvider(LocalNovaColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = NovaShapes,
            content = content,
        )
    }
}
