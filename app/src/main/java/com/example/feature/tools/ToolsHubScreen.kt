package com.example.feature.tools

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Mouse
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.NovaBadge
import com.example.core.designsystem.NovaCard
import com.example.core.designsystem.StatusPill
import com.example.core.model.KeymapProfile
import com.example.input.InputEngineSnapshot
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.NovaMonoSmall

/**
 * Clean middle-tab screen ("Keymaps & Devices"):
 * Quick access to HUD Keymap Editor, Official & Saved Keymaps, connected Keyboard/Mouse status, and Hardware Tests.
 */
@Composable
fun ToolsHubScreen(
    snapshot: InputEngineSnapshot,
    officialKeymaps: List<KeymapProfile>,
    savedProfiles: List<KeymapProfile>,
    activeProfile: KeymapProfile?,
    onOpenEditor: (KeymapProfile?) -> Unit,
    onApplyOfficialTemplate: (KeymapProfile) -> Unit,
    onOpenDevices: () -> Unit,
    onOpenKeyboardTest: () -> Unit,
    onOpenMouseTest: () -> Unit,
    onOpenGamepadTest: () -> Unit,
    onOpenCrosshairStudio: () -> Unit,
    onOpenProPointer: () -> Unit,
    onOpenCpsStats: () -> Unit,
    onOpenCalibration: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val novaColors = LocalNovaColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("tools_hub_screen"),
    ) {
        Surface(modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Keymaps & Devices",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
                HorizontalDivider(color = novaColors.border, thickness = 1.dp)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Connected Peripherals Summary Banner
            item {
                NovaCard(elevated = true) {
                    Text("Live Hardware Status", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Keyboard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Keyboard", style = MaterialTheme.typography.bodyMedium)
                        }
                        StatusPill(status = snapshot.keyboardStatus)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Mouse, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Mouse", style = MaterialTheme.typography.bodyMedium)
                        }
                        StatusPill(status = snapshot.mouseStatus)
                    }
                }
            }

            // Quick Tool Grid (2x2)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SimpleToolTile(
                            title = "HUD Editor",
                            subtitle = "${activeProfile?.controls?.size ?: 0} active keys",
                            icon = Icons.Outlined.Tune,
                            onClick = { onOpenEditor(activeProfile) },
                            testTag = "tools_open_editor",
                            modifier = Modifier.weight(1f),
                        )
                        SimpleToolTile(
                            title = "Devices (${snapshot.connectedDevices.size})",
                            subtitle = "USB & Bluetooth",
                            icon = Icons.Outlined.Devices,
                            onClick = onOpenDevices,
                            testTag = "tools_open_devices",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SimpleToolTile(
                            title = "Crosshair Studio",
                            subtitle = "Custom reticle",
                            icon = Icons.Outlined.CenterFocusStrong,
                            onClick = onOpenCrosshairStudio,
                            testTag = "tools_open_crosshair",
                            modifier = Modifier.weight(1f),
                        )
                        SimpleToolTile(
                            title = "Smart & Curves",
                            subtitle = "DPI & opacity",
                            icon = Icons.Outlined.Speed,
                            onClick = onOpenProPointer,
                            testTag = "tools_open_pro_pointer",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SimpleToolTile(
                            title = "Keyboard Test",
                            subtitle = "Live key codes",
                            icon = Icons.Outlined.Keyboard,
                            onClick = onOpenKeyboardTest,
                            testTag = "tools_open_kb_test",
                            modifier = Modifier.weight(1f),
                        )
                        SimpleToolTile(
                            title = "Mouse Test",
                            subtitle = "Clicks & scroll",
                            icon = Icons.Outlined.Mouse,
                            onClick = onOpenMouseTest,
                            testTag = "tools_open_mouse_test",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SimpleToolTile(
                            title = "Gamepad Test",
                            subtitle = "Controller keys",
                            icon = Icons.Outlined.SportsEsports,
                            onClick = onOpenGamepadTest,
                            testTag = "tools_open_gamepad_test",
                            modifier = Modifier.weight(1f),
                        )
                        SimpleToolTile(
                            title = "Calibration",
                            subtitle = "Screen & insets",
                            icon = Icons.Outlined.Straighten,
                            onClick = onOpenCalibration,
                            testTag = "tools_open_calibration",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SimpleToolTile(
                            title = "CPS & Monitor",
                            subtitle = "Speed & RAM/Bat",
                            icon = Icons.Outlined.TouchApp,
                            onClick = onOpenCpsStats,
                            testTag = "tools_open_cps_stats",
                            modifier = Modifier.weight(1f),
                        )
                        SimpleToolTile(
                            title = "Diagnostics",
                            subtitle = "Capabilities",
                            icon = Icons.Outlined.BugReport,
                            onClick = onOpenDiagnostics,
                            testTag = "tools_open_diagnostics",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Official Keymap Presets (1-tap load into HUD Editor!)
            item {
                Text("Official Keymaps", style = MaterialTheme.typography.titleMedium)
            }
            items(officialKeymaps, key = { it.profileId }) { preset ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onApplyOfficialTemplate(preset) },
                    shape = RoundedCornerShape(12.dp),
                    color = novaColors.bannerBackground,
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(preset.profileName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Component Count : ${preset.controls.size}",
                                style = NovaMonoSmall,
                                color = novaColors.textSecondary,
                            )
                        }
                        NovaBadge(text = "LOAD", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            // Saved My Keymaps
            if (savedProfiles.isNotEmpty()) {
                item {
                    Text("My Keymaps (${savedProfiles.size})", style = MaterialTheme.typography.titleMedium)
                }
                items(savedProfiles, key = { it.profileId }) { prof ->
                    NovaCard(
                        modifier = Modifier.clickable { onOpenEditor(prof) },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(prof.profileName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${prof.gameName} · Component Count : ${prof.controls.size}",
                                    style = NovaMonoSmall,
                                    color = novaColors.textSecondary,
                                )
                            }
                            Button(
                                onClick = { onOpenEditor(prof) },
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            ) {
                                Text("Edit")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SimpleToolTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val novaColors = LocalNovaColors.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = novaColors.surfaceElevated,
        border = BorderStroke(1.dp, novaColors.border),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = novaColors.textSecondary, maxLines = 1)
            }
        }
    }
}
