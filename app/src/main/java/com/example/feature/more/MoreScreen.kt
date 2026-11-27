package com.example.feature.more

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.datastore.ActivationMode
import com.example.core.datastore.AppPreferences
import com.example.core.datastore.MouseCursorStyle
import com.example.core.designsystem.AppLanguage
import com.example.core.device.SystemChecksSnapshot
import com.example.feature.home.ActivationModePromptDialog
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.NovaMonoSmall
import com.example.ui.theme.ThemeMode
import java.util.Locale

/**
 * Clean, super simple More screen matching Screenshot 3:
 * Centered brand emblem -> clean hairline-divided menu rows -> live Device Model/Android/Resolution/RAM footer.
 */
@Composable
fun MoreScreen(
    preferences: AppPreferences,
    systemChecks: SystemChecksSnapshot,
    toolbarRunning: Boolean,
    hasBackup: Boolean,
    onSelectActivationMode: (ActivationMode) -> Unit,
    onOpenWirelessTool: () -> Unit,
    onOpenActivationCenter: () -> Unit,
    onOpenPermissions: () -> Unit,
    onSetTouchCompatible: (Boolean) -> Unit,
    onSetGameOnlyOverlay: (Boolean) -> Unit,
    onSetMouseCursor: (MouseCursorStyle, Float) -> Unit,
    onToggleToolbar: (Boolean) -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenKeyboardTest: () -> Unit,
    onOpenMouseTest: () -> Unit,
    onOpenGamepadTest: () -> Unit,
    onOpenCrosshairStudio: () -> Unit,
    onOpenProPointer: () -> Unit,
    onOpenCalibration: () -> Unit,
    onSetTheme: (ThemeMode) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onRestoreBackup: () -> Unit,
    onResetAllSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val novaColors = LocalNovaColors.current
    var showActivationModeDialog by remember { mutableStateOf(false) }
    var showMouseStyleDialog by remember { mutableStateOf(false) }
    var showAnotherDeviceDialog by remember { mutableStateOf(false) }
    var showAppearanceDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("settings_screen"),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        // Brand Emblem Header (Screenshot 3 top center)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp, bottom = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(56.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "N",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White,
                        )
                    }
                }
                Text(
                    text = "NOVA KEYMAPPER",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        item {
            MoreMenuRow(
                title = "Activation Mode",
                trailingValue = preferences.activationMode.label,
                onClick = { showActivationModeDialog = true },
                testTag = "more_activation_mode",
            )
        }
        item {
            MoreMenuRow(
                title = "Activation Assistant",
                onClick = {
                    if (preferences.activationMode == ActivationMode.WIRELESS) {
                        onOpenWirelessTool()
                    } else {
                        onOpenActivationCenter()
                    }
                },
                testTag = "more_activation_assistant",
            )
        }
        item {
            MoreMenuRow(
                title = "Activate Another Device",
                onClick = { showAnotherDeviceDialog = true },
                testTag = "more_activate_another",
            )
        }
        item {
            MoreMenuRow(
                title = "Customize Mouse Style",
                trailingValue = preferences.mouseCursorStyle.label.substringBefore(' '),
                onClick = { showMouseStyleDialog = true },
                testTag = "more_customize_mouse",
            )
        }
        item {
            MoreMenuRow(
                title = "Crosshair Reticle Studio",
                trailingValue = if (preferences.crosshair.enabled) preferences.crosshair.style.label else "Off",
                onClick = onOpenCrosshairStudio,
                testTag = "more_crosshair_studio",
            )
        }
        item {
            MoreMenuRow(
                title = "Smart Mode & Pointer Curves",
                trailingValue = preferences.pointerPro.curveMode.label.substringBefore(' '),
                onClick = onOpenProPointer,
                testTag = "more_pro_pointer",
            )
        }
        item {
            MoreMenuRow(
                title = "Permissions Management",
                trailingValue = if (systemChecks.allRequiredPermissionsGranted) "Ready" else "Needed",
                onClick = onOpenPermissions,
                testTag = "more_permissions",
            )
        }

        // Touch Compatible mode toggle (Screenshot 3)
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Touch Compatible mode",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Finger touches will work with mouse and keyboard at same time",
                            style = MaterialTheme.typography.bodySmall,
                            color = novaColors.textSecondary,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = preferences.touchCompatibleMode,
                        onCheckedChange = onSetTouchCompatible,
                        modifier = Modifier.testTag("more_touch_compatible_switch"),
                    )
                }
                HorizontalDivider(
                    color = novaColors.border.copy(alpha = 0.7f),
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }

        // Game-Only Auto-Hide Floating Overlay (GG Mouse Pro default behavior)
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Game-Only Floating Overlay",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Show the floating icon only when a game is open (auto-hide on Home & inside app)",
                            style = MaterialTheme.typography.bodySmall,
                            color = novaColors.textSecondary,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = preferences.gameOnlyOverlayMode,
                        onCheckedChange = onSetGameOnlyOverlay,
                        modifier = Modifier.testTag("more_game_only_overlay_switch"),
                    )
                }
                HorizontalDivider(
                    color = novaColors.border.copy(alpha = 0.7f),
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }

        // Floating Toolbar Quick Toggle
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Floating HUD Service",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (systemChecks.overlayPermissionGranted) {
                                if (preferences.gameOnlyOverlayMode) {
                                    "Armed in background — overlay icon appears automatically when a game opens"
                                } else {
                                    "Show floating Nova badge overlay above all apps"
                                }
                            } else {
                                "Requires Overlay Window Permission"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = novaColors.textSecondary,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = toolbarRunning,
                        onCheckedChange = { onToggleToolbar(it) },
                        modifier = Modifier.testTag("more_floating_bar_switch"),
                    )
                }
                HorizontalDivider(
                    color = novaColors.border.copy(alpha = 0.7f),
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }

        item {
            MoreMenuRow(
                title = "Keyboard & Mouse Hardware Tests",
                onClick = onOpenKeyboardTest,
                testTag = "more_hardware_tests",
            )
        }
        item {
            MoreMenuRow(
                title = "Gamepad & Controller Test",
                onClick = onOpenGamepadTest,
                testTag = "more_gamepad_test",
            )
        }
        item {
            MoreMenuRow(
                title = "Display Calibration",
                onClick = onOpenCalibration,
                testTag = "more_calibration",
            )
        }
        item {
            MoreMenuRow(
                title = "Diagnostics & Capability Matrix",
                onClick = onOpenDiagnostics,
                testTag = "more_diagnostics",
            )
        }
        item {
            MoreMenuRow(
                title = "Theme & Language / ভাষা",
                trailingValue = "${preferences.themeMode.name.lowercase().replaceFirstChar { it.uppercase() }} · ${preferences.language.displayName}",
                onClick = { showAppearanceDialog = true },
                testTag = "more_theme_language",
            )
        }
        item {
            MoreMenuRow(
                title = "Privacy & Platform Notice",
                onClick = { showPrivacyDialog = true },
                testTag = "more_privacy",
            )
        }
        if (hasBackup) {
            item {
                MoreMenuRow(
                    title = "Restore Last Local Profile Backup",
                    onClick = onRestoreBackup,
                    testTag = "more_restore_backup",
                )
            }
        }
        item {
            MoreMenuRow(
                title = "App Version",
                trailingValue = "1.0.0",
                showChevron = false,
                onClick = {},
                testTag = "more_app_version",
            )
        }
        item {
            MoreMenuRow(
                title = "Reset All Settings",
                onClick = { showResetConfirm = true },
                testTag = "more_reset_settings",
            )
        }

        // Live Device Model / Android / Resolution / RAM Footer (Screenshot 3 bottom!)
        item {
            Spacer(modifier = Modifier.height(14.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = "| Model : ${Build.MODEL} | System : Android ${Build.VERSION.RELEASE} | Resolution : ${systemChecks.screenWidthPx}x${systemChecks.screenHeightPx}",
                    style = NovaMonoSmall,
                    color = novaColors.textSecondary,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Total Memory(MB) : ${systemChecks.totalMemoryMb} | Available Memory(MB) : ${systemChecks.availableMemoryMb}",
                    style = NovaMonoSmall,
                    color = novaColors.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

    if (showActivationModeDialog) {
        ActivationModePromptDialog(
            onDismiss = { showActivationModeDialog = false },
            onSelectMode = { mode ->
                showActivationModeDialog = false
                onSelectActivationMode(mode)
            },
        )
    }

    if (showMouseStyleDialog) {
        CustomizeMouseStyleDialog(
            currentStyle = preferences.mouseCursorStyle,
            currentScale = preferences.mouseCursorScale,
            onDismiss = { showMouseStyleDialog = false },
            onSave = { style, scale ->
                onSetMouseCursor(style, scale)
                showMouseStyleDialog = false
            },
        )
    }

    if (showAnotherDeviceDialog) {
        AlertDialog(
            onDismissRequest = { showAnotherDeviceDialog = false },
            title = { Text("Activate Another Device") },
            text = {
                Text(
                    text = "To activate another Android phone:\n" +
                        "1. Enable Developer Options & Wireless Debugging (or USB Debugging) on the target phone.\n" +
                        "2. On Android 11+, simply open Wireless Auto-Activation directly on that phone (no PC, no Shizuku, no Root needed).\n" +
                        "3. On Android 10 or below, connect via USB-C OTG or PC ADB and approve the RSA prompt.",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                Button(onClick = { showAnotherDeviceDialog = false }) { Text("Got it") }
            },
        )
    }

    if (showAppearanceDialog) {
        AlertDialog(
            onDismissRequest = { showAppearanceDialog = false },
            title = { Text("Theme & Language") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Theme", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = preferences.themeMode == mode,
                                onClick = { onSetTheme(mode) },
                                label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            )
                        }
                    }
                    Text("Language / ভাষা", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = preferences.language == lang,
                                onClick = { onSetLanguage(lang) },
                                label = { Text(lang.displayName) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAppearanceDialog = false }) { Text("Done") }
            },
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy & Platform Integrity") },
            text = {
                Text(
                    text = "• 100% offline-first: No account, cloud tracking, or ads.\n" +
                        "• Never logs keystrokes or reads screen text from other apps.\n" +
                        "• Never stores Wireless Debugging pairing codes.\n" +
                        "• Reports truthful Android permissions and backend limits — no anti-cheat bypasses or automated gameplay bots.",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text("OK") }
            },
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset All Settings?") },
            text = { Text("Reset theme, mouse style, activation mode preference, and added games list to defaults? Saved keymap profiles in Room remain safe.") },
            confirmButton = {
                Button(onClick = {
                    onResetAllSettings()
                    showResetConfirm = false
                }) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun MoreMenuRow(
    title: String,
    onClick: () -> Unit,
    testTag: String,
    trailingValue: String? = null,
    showChevron: Boolean = true,
) {
    val novaColors = LocalNovaColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (!trailingValue.isNullOrBlank()) {
                    Text(
                        text = trailingValue,
                        style = MaterialTheme.typography.bodyMedium,
                        color = novaColors.textSecondary,
                    )
                }
                if (showChevron) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = novaColors.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        HorizontalDivider(
            color = novaColors.border.copy(alpha = 0.7f),
            modifier = Modifier.padding(horizontal = 20.dp),
        )
    }
}

@Composable
fun CustomizeMouseStyleDialog(
    currentStyle: MouseCursorStyle,
    currentScale: Float,
    onDismiss: () -> Unit,
    onSave: (MouseCursorStyle, Float) -> Unit,
) {
    val novaColors = LocalNovaColors.current
    var selectedStyle by remember { mutableStateOf(currentStyle) }
    var scale by remember { mutableFloatStateOf(currentScale) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Customize Mouse Style") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Live Cursor Preview Box
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF111827),
                    border = BorderStroke(1.dp, novaColors.border),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        NovaMouseCursorGraphic(
                            style = selectedStyle,
                            scale = scale,
                            modifier = Modifier.size(56.dp),
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MouseCursorStyle.entries.forEach { style ->
                        FilterChip(
                            selected = selectedStyle == style,
                            onClick = { selectedStyle = style },
                            label = { Text(style.label) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Column {
                    Text(
                        text = "Pointer Size: ${String.format(Locale.US, "%.1fx", scale)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Slider(
                        value = scale,
                        onValueChange = { scale = it },
                        valueRange = 0.7f..1.8f,
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(selectedStyle, scale) }) { Text("Apply") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun NovaMouseCursorGraphic(
    style: MouseCursorStyle,
    scale: Float = 1.0f,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val s = (minOf(size.width, size.height) * 0.34f * scale).coerceAtMost(minOf(size.width, size.height) * 0.48f)

        when (style) {
            MouseCursorStyle.CLASSIC_GREEN,
            MouseCursorStyle.NOVA_CYAN,
            MouseCursorStyle.INDIGO_TACTICAL -> {
                val fill = when (style) {
                    MouseCursorStyle.CLASSIC_GREEN -> Color(0xFF22E54B)
                    MouseCursorStyle.NOVA_CYAN -> Color(0xFF00E5FF)
                    else -> Color(0xFF4F63EB)
                }
                val arrow = Path().apply {
                    moveTo(cx - s * 0.45f, cy - s * 0.7f)
                    lineTo(cx - s * 0.45f, cy + s * 0.85f)
                    lineTo(cx - s * 0.05f, cy + s * 0.45f)
                    lineTo(cx + s * 0.55f, cy + s * 0.45f)
                    close()
                }
                drawPath(arrow, color = fill)
                drawPath(arrow, color = Color.Black, style = Stroke(width = 2.5f))
            }
            MouseCursorStyle.PRECISION_CROSSHAIR -> {
                val color = Color(0xFF00E5FF)
                drawLine(color, Offset(cx - s, cy), Offset(cx + s, cy), strokeWidth = 3f)
                drawLine(color, Offset(cx, cy - s), Offset(cx, cy + s), strokeWidth = 3f)
                drawCircle(color, radius = s * 0.55f, center = Offset(cx, cy), style = Stroke(width = 2.5f))
            }
            MouseCursorStyle.DOT_RETICLE -> {
                drawCircle(Color(0xFF22E54B), radius = s * 0.32f, center = Offset(cx, cy))
                drawCircle(Color.White, radius = s * 0.55f, center = Offset(cx, cy), style = Stroke(width = 2f))
            }
        }
    }
}
