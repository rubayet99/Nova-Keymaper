package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// NOVA KEYMAPPER Dark Palette (Master Spec Section 9.1)
val NovaBackground = Color(0xFF080B12)
val NovaSurface = Color(0xFF111827)
val NovaSurfaceElevated = Color(0xFF172033)
val NovaCyanPrimary = Color(0xFF00E5FF)
val NovaPurpleAccent = Color(0xFF8B5CF6)
val NovaTextPrimary = Color(0xFFF8FAFC)
val NovaTextSecondary = Color(0xFF94A3B8)
val NovaSuccess = Color(0xFF22C55E)
val NovaWarning = Color(0xFFF59E0B)
val NovaError = Color(0xFFEF4444)
val NovaBorder = Color(0xFF273449)

// Clean Simple Light Palette (Inspired by user reference screenshots)
val NovaLightBackground = Color(0xFFFFFFFF)
val NovaLightSurface = Color(0xFFFFFFFF)
val NovaLightSurfaceElevated = Color(0xFFF3F5FC)
val NovaLightBannerBg = Color(0xFFDCE2FA)
val NovaLightIndigoPrimary = Color(0xFF4F63EB)
val NovaLightIndigoContainer = Color(0xFFE5EAFF)
val NovaLightPurpleAccent = Color(0xFF6366F1)
val NovaLightTextPrimary = Color(0xFF111827)
val NovaLightTextSecondary = Color(0xFF64748B)
val NovaLightBorder = Color(0xFFE5E7EB)
val NovaLightSuccess = Color(0xFF3CC88C)
val NovaLightWarning = Color(0xFFF59E0B)
val NovaLightError = Color(0xFFEE4D71)

// Translucent Floating HUD Overlay Blue
val NovaHudBlue = Color(0xD94F63EB)
val NovaHudBlueDark = Color(0xE63443B3)
val NovaHudCollapseRed = Color(0xFFEE453C)

@Immutable
data class NovaExtendedColors(
    val surfaceElevated: Color,
    val bannerBackground: Color,
    val border: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val cyan: Color,
    val purple: Color,
    val textSecondary: Color,
    val canvasGrid: Color,
    val hudBar: Color,
    val hudPanel: Color,
)

val DarkNovaExtendedColors = NovaExtendedColors(
    surfaceElevated = NovaSurfaceElevated,
    bannerBackground = Color(0xFF1A2540),
    border = NovaBorder,
    success = NovaSuccess,
    warning = NovaWarning,
    error = NovaError,
    cyan = NovaCyanPrimary,
    purple = NovaPurpleAccent,
    textSecondary = NovaTextSecondary,
    canvasGrid = Color(0xFF1C2940),
    hudBar = Color(0xE63B4CCA),
    hudPanel = Color(0xEB2D3B9E),
)

val LightNovaExtendedColors = NovaExtendedColors(
    surfaceElevated = NovaLightSurfaceElevated,
    bannerBackground = NovaLightBannerBg,
    border = NovaLightBorder,
    success = NovaLightSuccess,
    warning = NovaLightWarning,
    error = NovaLightError,
    cyan = NovaLightIndigoPrimary,
    purple = NovaLightPurpleAccent,
    textSecondary = NovaLightTextSecondary,
    canvasGrid = Color(0xFFCBD5E1),
    hudBar = NovaHudBlue,
    hudPanel = NovaHudBlueDark,
)
