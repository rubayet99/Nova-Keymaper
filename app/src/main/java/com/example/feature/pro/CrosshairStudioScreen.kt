package com.example.feature.pro

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Refresh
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.datastore.CrosshairConfig
import com.example.core.datastore.CrosshairStyle
import com.example.core.designsystem.NovaCard
import com.example.core.designsystem.NovaWarningBanner
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.NovaMonoSmall
import java.util.Locale
import kotlin.math.roundToInt

private val CrosshairColorPresets: List<Pair<String, Long>> = listOf(
    "Cyan" to 0xFF00E5FF,
    "Neon Green" to 0xFF22E54B,
    "Crimson" to 0xFFFF3B5C,
    "Amber" to 0xFFFFD600,
    "Pure White" to 0xFFFFFFFF,
    "Magenta" to 0xFFE040FB,
)

/**
 * Custom Aim Crosshair Overlay Studio:
 * Lets the user design a crisp, non-cheating visual screen center reticle for the HUD Editor
 * and optional Floating Overlay window (strictly non-touchable visual layer).
 */
@Composable
fun CrosshairStudioScreen(
    config: CrosshairConfig,
    overlayPermissionGranted: Boolean,
    toolbarRunning: Boolean,
    onUpdateConfig: (CrosshairConfig) -> Unit,
    onApplyToFloatingOverlay: (CrosshairConfig) -> Unit,
    onOpenPermissions: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val novaColors = LocalNovaColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("crosshair_studio_screen"),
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
                    IconButton(onClick = onBack, modifier = Modifier.testTag("crosshair_back")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = "Crosshair Studio",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                    IconButton(
                        onClick = { onUpdateConfig(CrosshairConfig(enabled = config.enabled)) },
                        modifier = Modifier.testTag("crosshair_reset"),
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Reset crosshair")
                    }
                }
                HorizontalDivider(color = novaColors.border, thickness = 1.dp)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Live Reticle Preview Canvas
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .testTag("crosshair_preview_canvas"),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF0E1420),
                    border = BorderStroke(1.dp, novaColors.border),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.radialGradient(
                                        listOf(Color(0xFF1F2B46), Color(0xFF0B101B)),
                                    ),
                                ),
                        )
                        // Subtle target grid
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            drawLine(Color.White.copy(alpha = 0.08f), Offset(cx, 0f), Offset(cx, size.height), 1f)
                            drawLine(Color.White.copy(alpha = 0.08f), Offset(0f, cy), Offset(size.width, cy), 1f)
                            drawCircle(Color.White.copy(alpha = 0.08f), radius = 48.dp.toPx(), center = Offset(cx, cy), style = Stroke(1f))
                        }

                        NovaCrosshairReticle(
                            config = config,
                            modifier = Modifier.fillMaxSize(),
                        )

                        Text(
                            text = "${config.style.label} · Offset (${config.offsetX}, ${config.offsetY})",
                            style = NovaMonoSmall,
                            color = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 10.dp),
                        )
                    }
                }
            }

            // Enable Toggles
            item {
                NovaCard(elevated = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable Crosshair Reticle", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Preview center reticle inside the HUD Keymap Editor",
                                style = MaterialTheme.typography.bodySmall,
                                color = novaColors.textSecondary,
                            )
                        }
                        Switch(
                            checked = config.enabled,
                            onCheckedChange = { onUpdateConfig(config.copy(enabled = it)) },
                            modifier = Modifier.testTag("crosshair_enable_switch"),
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = novaColors.border.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Show in Floating Overlay", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (overlayPermissionGranted) {
                                    "Draws a click-through visual reticle when Floating HUD is running"
                                } else {
                                    "Requires Overlay Window permission first"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = novaColors.textSecondary,
                            )
                        }
                        Switch(
                            checked = config.showInOverlay && overlayPermissionGranted,
                            onCheckedChange = { enable ->
                                if (!overlayPermissionGranted) {
                                    onOpenPermissions()
                                } else {
                                    val updated = config.copy(enabled = if (enable) true else config.enabled, showInOverlay = enable)
                                    onUpdateConfig(updated)
                                    onApplyToFloatingOverlay(updated)
                                }
                            },
                            modifier = Modifier.testTag("crosshair_overlay_switch"),
                        )
                    }
                    if (!overlayPermissionGranted) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onOpenPermissions,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Open Permissions Management")
                        }
                    } else if (config.showInOverlay && !toolbarRunning) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { onApplyToFloatingOverlay(config) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Launch Floating HUD + Crosshair")
                        }
                    }
                }
            }

            // Style Presets
            item {
                NovaCard {
                    Text("Reticle Style", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CrosshairStyle.entries) { style ->
                            FilterChip(
                                selected = config.style == style,
                                onClick = {
                                    val next = config.copy(style = style)
                                    onUpdateConfig(next)
                                    if (toolbarRunning && next.showInOverlay) onApplyToFloatingOverlay(next)
                                },
                                label = { Text(style.label) },
                                modifier = Modifier.testTag("crosshair_style_${style.name.lowercase()}"),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Reticle Color", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CrosshairColorPresets.forEach { (_, argb) ->
                            val selected = config.colorArgb == argb
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else novaColors.border,
                                        shape = CircleShape,
                                    )
                                    .clickable {
                                        val next = config.copy(colorArgb = argb)
                                        onUpdateConfig(next)
                                        if (toolbarRunning && next.showInOverlay) onApplyToFloatingOverlay(next)
                                    },
                            )
                        }
                    }
                }
            }

            // Geometry Sliders
            item {
                NovaCard {
                    Text("Dimensions & Opacity", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(8.dp))

                    Text("Size: ${config.sizeDp.roundToInt()} dp", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = config.sizeDp,
                        onValueChange = { onUpdateConfig(config.copy(sizeDp = it)) },
                        valueRange = 12f..56f,
                    )

                    Text("Line Thickness: ${String.format(Locale.US, "%.1f", config.thicknessDp)} dp", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = config.thicknessDp,
                        onValueChange = { onUpdateConfig(config.copy(thicknessDp = it)) },
                        valueRange = 1.0f..5.0f,
                    )

                    Text("Center Gap: ${config.gapDp.roundToInt()} dp", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = config.gapDp,
                        onValueChange = { onUpdateConfig(config.copy(gapDp = it)) },
                        valueRange = 0f..16f,
                    )

                    Text("Opacity: ${(config.opacity * 100).roundToInt()}%", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = config.opacity,
                        onValueChange = { onUpdateConfig(config.copy(opacity = it)) },
                        valueRange = 0.2f..1.0f,
                    )
                }
            }

            // Fine Center Alignment Nudger
            item {
                NovaCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Fine Center Alignment", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Nudge X/Y pixel offset (${config.offsetX}px, ${config.offsetY}px)",
                                style = NovaMonoSmall,
                                color = novaColors.textSecondary,
                            )
                        }
                        OutlinedButton(onClick = { onUpdateConfig(config.copy(offsetX = 0, offsetY = 0)) }) {
                            Text("Center")
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        OutlinedButton(onClick = { onUpdateConfig(config.copy(offsetX = (config.offsetX - 2).coerceAtLeast(-40))) }) {
                            Icon(Icons.Outlined.KeyboardArrowLeft, contentDescription = "Nudge left")
                        }
                        OutlinedButton(onClick = { onUpdateConfig(config.copy(offsetY = (config.offsetY - 2).coerceAtLeast(-40))) }) {
                            Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Nudge up")
                        }
                        OutlinedButton(onClick = { onUpdateConfig(config.copy(offsetY = (config.offsetY + 2).coerceAtMost(40))) }) {
                            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Nudge down")
                        }
                        OutlinedButton(onClick = { onUpdateConfig(config.copy(offsetX = (config.offsetX + 2).coerceAtMost(40))) }) {
                            Icon(Icons.Outlined.KeyboardArrowRight, contentDescription = "Nudge right")
                        }
                    }
                }
            }

            item {
                NovaWarningBanner(
                    title = "Visual Reference Only",
                    message = "The floating reticle is a pure visual accessibility/alignment overlay with FLAG_NOT_TOUCHABLE. It never modifies game files, never auto-aims, and never intercepts touches.",
                    isInfo = true,
                )
            }
        }
    }
}

/**
 * Reusable Compose reticle renderer shared by CrosshairStudioScreen and MappingEditorScreen.
 */
@Composable
fun NovaCrosshairReticle(
    config: CrosshairConfig,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f + config.offsetX.dp.toPx()
        val cy = size.height / 2f + config.offsetY.dp.toPx()
        val arm = (config.sizeDp / 2f).dp.toPx()
        val gap = config.gapDp.dp.toPx().coerceAtMost(arm * 0.7f)
        val strokePx = config.thicknessDp.dp.toPx()
        val mainColor = Color(config.colorArgb).copy(alpha = config.opacity)
        val shadowColor = Color.Black.copy(alpha = (config.opacity * 0.55f).coerceIn(0f, 1f))

        fun drawCrLine(start: Offset, end: Offset) {
            drawLine(shadowColor, start, end, strokeWidth = strokePx + 2f, cap = StrokeCap.Round)
            drawLine(mainColor, start, end, strokeWidth = strokePx, cap = StrokeCap.Round)
        }

        when (config.style) {
            CrosshairStyle.PLUS -> {
                drawCrLine(Offset(cx - arm, cy), Offset(cx - gap, cy))
                drawCrLine(Offset(cx + gap, cy), Offset(cx + arm, cy))
                drawCrLine(Offset(cx, cy - arm), Offset(cx, cy - gap))
                drawCrLine(Offset(cx, cy + gap), Offset(cx, cy + arm))
            }
            CrosshairStyle.DOT -> {
                val r = (strokePx * 1.45f).coerceAtLeast(3f)
                drawCircle(shadowColor, radius = r + 1.5f, center = Offset(cx, cy))
                drawCircle(mainColor, radius = r, center = Offset(cx, cy))
            }
            CrosshairStyle.CIRCLE_DOT -> {
                drawCircle(shadowColor, radius = arm, center = Offset(cx, cy), style = Stroke(width = strokePx + 2f))
                drawCircle(mainColor, radius = arm, center = Offset(cx, cy), style = Stroke(width = strokePx))
                val r = (strokePx * 1.15f).coerceAtLeast(2.5f)
                drawCircle(mainColor, radius = r, center = Offset(cx, cy))
            }
            CrosshairStyle.BRACKETS -> {
                val h = arm * 0.65f
                drawCrLine(Offset(cx - arm, cy - h), Offset(cx - arm, cy + h))
                drawCrLine(Offset(cx - arm, cy - h), Offset(cx - arm + h * 0.45f, cy - h))
                drawCrLine(Offset(cx - arm, cy + h), Offset(cx - arm + h * 0.45f, cy + h))

                drawCrLine(Offset(cx + arm, cy - h), Offset(cx + arm, cy + h))
                drawCrLine(Offset(cx + arm, cy - h), Offset(cx + arm - h * 0.45f, cy - h))
                drawCrLine(Offset(cx + arm, cy + h), Offset(cx + arm - h * 0.45f, cy + h))
                drawCircle(mainColor, radius = (strokePx * 1.1f).coerceAtLeast(2.5f), center = Offset(cx, cy))
            }
            CrosshairStyle.T_CROSS -> {
                drawCrLine(Offset(cx - arm, cy), Offset(cx - gap, cy))
                drawCrLine(Offset(cx + gap, cy), Offset(cx + arm, cy))
                drawCrLine(Offset(cx, cy + gap), Offset(cx, cy + arm))
                drawCircle(mainColor, radius = (strokePx * 0.9f).coerceAtLeast(2f), center = Offset(cx, cy))
            }
        }
    }
}
