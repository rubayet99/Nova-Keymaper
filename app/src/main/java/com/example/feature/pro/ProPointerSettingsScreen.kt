package com.example.feature.pro

import android.view.KeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.datastore.AppPreferences
import com.example.core.datastore.HudProConfig
import com.example.core.datastore.PointerCurveMode
import com.example.core.datastore.PointerProConfig
import com.example.core.datastore.SmartModeConfig
import com.example.core.designsystem.NovaBadge
import com.example.core.designsystem.NovaCard
import com.example.core.designsystem.NovaWarningBanner
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.NovaMonoSmall
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pro Pointer, Smart Mode & HUD Appearance Studio:
 * - Smart Mode cursor <-> camera trigger key configuration
 * - Real-time Mouse DPI / X-Y / ADS / Deadzone & interactive Response Curve graph
 * - Global HUD button opacity, hide key badges toggle, and live RAM/status overlay pill
 */
@Composable
fun ProPointerSettingsScreen(
    preferences: AppPreferences,
    onUpdateSmartMode: (SmartModeConfig) -> Unit,
    onUpdatePointerPro: (PointerProConfig) -> Unit,
    onUpdateDefaultSensitivity: (Float, Float, Float) -> Unit,
    onUpdateHudPro: (HudProConfig) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val novaColors = LocalNovaColors.current
    val smart = preferences.smartMode
    val ptr = preferences.pointerPro
    val hud = preferences.hudPro

    var showKeyCapture by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("pro_pointer_settings_screen"),
    ) {
        Surface(modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("pro_pointer_back")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = "Smart Mode & Pointer Pro",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Spacer(modifier = Modifier.padding(horizontal = 24.dp))
                }
                HorizontalDivider(color = novaColors.border, thickness = 1.dp)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Smart Mode Configuration Card
            item {
                NovaCard(elevated = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Smart Mode (Cursor ↔ Aim)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Quickly switch between free mouse cursor and camera aim layout",
                                style = MaterialTheme.typography.bodySmall,
                                color = novaColors.textSecondary,
                            )
                        }
                        Switch(
                            checked = smart.enabled,
                            onCheckedChange = { onUpdateSmartMode(smart.copy(enabled = it)) },
                            modifier = Modifier.testTag("smart_mode_switch"),
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Toggle Trigger Key", style = MaterialTheme.typography.labelLarge)
                            Spacer(modifier = Modifier.height(4.dp))
                            NovaBadge(text = smart.toggleKey, tint = MaterialTheme.colorScheme.primary)
                        }
                        OutlinedButton(
                            onClick = { showKeyCapture = true },
                            modifier = Modifier.testTag("smart_mode_capture_key"),
                        ) {
                            Text("Change Key")
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("MOUSE_RIGHT", "CTRL_LEFT", "ALT_LEFT", "TAB", "GRAVE")) { preset ->
                            FilterChip(
                                selected = smart.toggleKey == preset,
                                onClick = { onUpdateSmartMode(smart.copy(toggleKey = preset)) },
                                label = { Text(preset.replace('_', ' ')) },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = novaColors.border.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(8.dp))
                    ToggleRow(
                        title = "Auto-Show Cursor on Bag / Map Key",
                        subtitle = "Display pointer automatically when looting or viewing map",
                        checked = smart.autoShowCursorOnBag,
                        onCheckedChange = { onUpdateSmartMode(smart.copy(autoShowCursorOnBag = it)) },
                    )
                    ToggleRow(
                        title = "Re-Center Pointer on Toggle",
                        subtitle = "Return pointer preview to screen center when toggling mode",
                        checked = smart.centerCursorOnToggle,
                        onCheckedChange = { onUpdateSmartMode(smart.copy(centerCursorOnToggle = it)) },
                    )
                }
            }

            // 2. Pointer DPI & Acceleration Curve Studio
            item {
                NovaCard(elevated = true) {
                    Text("Mouse Pointer Curve & DPI", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = ptr.curveMode.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = novaColors.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // Live Mathematical Response Curve Graph
                    PointerCurveGraph(
                        curveMode = ptr.curveMode,
                        deadzone = ptr.deadzone,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp)
                            .testTag("pointer_curve_graph"),
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PointerCurveMode.entries) { mode ->
                            FilterChip(
                                selected = ptr.curveMode == mode,
                                onClick = { onUpdatePointerPro(ptr.copy(curveMode = mode)) },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("curve_mode_${mode.name.lowercase()}"),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Horizontal Sensitivity (X): ${String.format(Locale.US, "%.2fx", preferences.defaultSensitivityX)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Slider(
                        value = preferences.defaultSensitivityX,
                        onValueChange = { onUpdateDefaultSensitivity(it, preferences.defaultSensitivityY, preferences.defaultSmoothing) },
                        valueRange = 0.2f..4.0f,
                    )

                    Text(
                        text = "Vertical Sensitivity (Y): ${String.format(Locale.US, "%.2fx", preferences.defaultSensitivityY)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Slider(
                        value = preferences.defaultSensitivityY,
                        onValueChange = { onUpdateDefaultSensitivity(preferences.defaultSensitivityX, it, preferences.defaultSmoothing) },
                        valueRange = 0.2f..4.0f,
                    )

                    Text(
                        text = "Scope / ADS Sensitivity Multiplier: ${String.format(Locale.US, "%.2fx", ptr.adsSensitivityMultiplier)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Slider(
                        value = ptr.adsSensitivityMultiplier,
                        onValueChange = { onUpdatePointerPro(ptr.copy(adsSensitivityMultiplier = it)) },
                        valueRange = 0.25f..1.50f,
                    )

                    Text(
                        text = "Center Deadzone: ${(ptr.deadzone * 100).roundToInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Slider(
                        value = ptr.deadzone,
                        onValueChange = { onUpdatePointerPro(ptr.copy(deadzone = it)) },
                        valueRange = 0.0f..0.25f,
                    )
                }
            }

            // 3. HUD Button Opacity & Telemetry Overlay
            item {
                NovaCard {
                    Text("HUD Appearance & Telemetry", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "HUD Key Badge Opacity: ${(hud.hudButtonOpacity * 100).roundToInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Slider(
                        value = hud.hudButtonOpacity,
                        onValueChange = { onUpdateHudPro(hud.copy(hudButtonOpacity = it)) },
                        valueRange = 0.15f..1.0f,
                        modifier = Modifier.testTag("hud_opacity_slider"),
                    )

                    ToggleRow(
                        title = "Hide Key Labels in Unfocus Preview",
                        subtitle = "Keep screen clean while previewing your mapped controls",
                        checked = hud.hideKeyBadgesInOverlay,
                        onCheckedChange = { onUpdateHudPro(hud.copy(hideKeyBadgesInOverlay = it)) },
                    )
                    ToggleRow(
                        title = "Show Live RAM & Smart Status Pill",
                        subtitle = "Displays available device memory & Smart Mode indicator in Floating HUD",
                        checked = hud.showPerfOverlay,
                        onCheckedChange = { onUpdateHudPro(hud.copy(showPerfOverlay = it)) },
                    )
                }
            }

            item {
                NovaWarningBanner(
                    title = "Android Platform Honesty",
                    message = "Curve, sensitivity, and Smart Mode preferences are saved locally and applied in Nova Keymapper's HUD preview & calibration tools. Cross-app pointer lock on stock Android requires an authorized Shizuku/ADB runtime backend.",
                    isInfo = true,
                )
            }
        }
    }

    if (showKeyCapture) {
        val focusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
        AlertDialog(
            onDismissRequest = { showKeyCapture = false },
            title = { Text("Bind Smart Mode Key") },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .focusable()
                        .onPreviewKeyEvent { keyEvent ->
                            val native = keyEvent.nativeKeyEvent
                            if (native.action == KeyEvent.ACTION_DOWN) {
                                val label = KeyEvent.keyCodeToString(native.keyCode).removePrefix("KEYCODE_")
                                onUpdateSmartMode(smart.copy(toggleKey = label))
                                showKeyCapture = false
                                true
                            } else {
                                false
                            }
                        },
                ) {
                    Text(
                        text = "Press any key on your connected USB/Bluetooth keyboard now to bind it as the Smart Mode toggle key.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                Button(onClick = { showKeyCapture = false }) { Text("Done") }
            },
            dismissButton = {
                TextButton(onClick = { showKeyCapture = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val novaColors = LocalNovaColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = novaColors.textSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PointerCurveGraph(
    curveMode: PointerCurveMode,
    deadzone: Float,
    modifier: Modifier = Modifier,
) {
    val novaColors = LocalNovaColors.current
    val primary = MaterialTheme.colorScheme.primary
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF0E1420),
        border = BorderStroke(1.dp, novaColors.border),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
            ) {
                val w = size.width
                val h = size.height

                // Grid lines
                for (i in 0..4) {
                    val x = w * (i / 4f)
                    val y = h * (i / 4f)
                    drawLine(Color.White.copy(alpha = 0.08f), Offset(x, 0f), Offset(x, h), 1f)
                    drawLine(Color.White.copy(alpha = 0.08f), Offset(0f, y), Offset(w, y), 1f)
                }

                // Deadzone shaded band
                val dzWidth = w * deadzone.coerceIn(0f, 0.35f)
                if (dzWidth > 1f) {
                    drawRect(
                        color = Color(0x33FF5252),
                        topLeft = Offset.Zero,
                        size = androidx.compose.ui.geometry.Size(dzWidth, h),
                    )
                }

                // Reference linear diagonal
                drawLine(
                    color = Color.White.copy(alpha = 0.22f),
                    start = Offset(0f, h),
                    end = Offset(w, 0f),
                    strokeWidth = 2f,
                )

                // Active mathematical response curve
                val path = Path()
                val steps = 48
                for (i in 0..steps) {
                    val t = i / steps.toFloat()
                    val yVal = curveMode.evaluate(t, deadzone)
                    val px = t * w
                    val py = h - (yVal * h)
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                drawPath(path = path, color = Color(0xFF00E5FF), style = Stroke(width = 4f))
                drawCircle(color = primary, radius = 5.dp.toPx(), center = Offset(w * 0.5f, h - curveMode.evaluate(0.5f, deadzone) * h))
            }
            Text(
                text = "Input → Output Response",
                style = NovaMonoSmall,
                color = Color.White.copy(alpha = 0.65f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
            )
        }
    }
}
