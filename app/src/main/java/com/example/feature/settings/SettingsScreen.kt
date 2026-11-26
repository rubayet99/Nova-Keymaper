package com.example.feature.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.datastore.AppPreferences
import com.example.core.designsystem.AppLanguage
import com.example.core.designsystem.NovaCard
import com.example.core.designsystem.NovaSectionHeader
import com.example.core.designsystem.StatusPill
import com.example.core.model.SystemStatus
import com.example.input.InputEngineSnapshot
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.ThemeMode
import java.util.Locale

@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    snapshot: InputEngineSnapshot,
    toolbarRunning: Boolean,
    hasBackup: Boolean,
    onSetTheme: (ThemeMode) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetHaptics: (Boolean) -> Unit,
    onSetSound: (Boolean) -> Unit,
    onSetDefaultSensitivity: (Float, Float, Float) -> Unit,
    onSetSnapDefault: (Boolean) -> Unit,
    onToggleToolbar: (Boolean) -> Unit,
    onRestoreBackup: () -> Unit,
    onOpenActivation: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val novaColors = LocalNovaColors.current
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            NovaSectionHeader(
                title = "Settings",
                subtitle = "Appearance, localization, input defaults, privacy & diagnostics",
            )
        }

        // Appearance & Language
        item {
            NovaCard {
                Text("Theme", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = preferences.themeMode == mode,
                            onClick = { onSetTheme(mode) },
                            label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}"),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text("Language / ভাষা", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = preferences.language == lang,
                            onClick = { onSetLanguage(lang) },
                            label = { Text(lang.displayName) },
                            modifier = Modifier.testTag("lang_chip_${lang.code}"),
                        )
                    }
                }
            }
        }

        // Floating Gaming Toolbar
        item {
            NovaCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.Layers, contentDescription = null, tint = novaColors.cyan)
                        Text("Floating Gaming Toolbar", style = MaterialTheme.typography.titleMedium)
                    }
                    StatusPill(
                        status = when {
                            toolbarRunning -> SystemStatus.RUNNING
                            snapshot.overlayPermissionGranted -> SystemStatus.READY
                            else -> SystemStatus.PERMISSION_REQUIRED
                        },
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Optional movable overlay pill for quick access to active profile status, pause/resume, and editor. Overlay permission does NOT grant input capture or injection.",
                    style = MaterialTheme.typography.bodySmall,
                    color = novaColors.textSecondary,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!snapshot.overlayPermissionGranted) {
                        Button(
                            onClick = {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}"),
                                )
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier.testTag("settings_grant_overlay_button"),
                        ) {
                            Text("Grant Overlay Permission")
                        }
                    } else {
                        Button(
                            onClick = { onToggleToolbar(!toolbarRunning) },
                            modifier = Modifier.testTag("settings_toggle_toolbar_button"),
                        ) {
                            Text(if (toolbarRunning) "Stop Toolbar" else "Launch Floating Toolbar")
                        }
                    }
                }
            }
        }

        // Input & Editor Defaults
        item {
            NovaCard {
                Text("Input & Editor Defaults", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Haptic Feedback", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = preferences.hapticsEnabled, onCheckedChange = onSetHaptics)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("UI Sound Feedback", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = preferences.soundFeedbackEnabled, onCheckedChange = onSetSound)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Snap-to-Grid Default", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = preferences.snapToGridDefault, onCheckedChange = onSetSnapDefault)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Default Mouse Sensitivity X: ${String.format(Locale.US, "%.2f", preferences.defaultSensitivityX)}",
                    style = MaterialTheme.typography.bodySmall,
                )
                Slider(
                    value = preferences.defaultSensitivityX,
                    onValueChange = { onSetDefaultSensitivity(it, preferences.defaultSensitivityY, preferences.defaultSmoothing) },
                    valueRange = 0.1f..5.0f,
                )
                Text(
                    text = "Default Mouse Sensitivity Y: ${String.format(Locale.US, "%.2f", preferences.defaultSensitivityY)}",
                    style = MaterialTheme.typography.bodySmall,
                )
                Slider(
                    value = preferences.defaultSensitivityY,
                    onValueChange = { onSetDefaultSensitivity(preferences.defaultSensitivityX, it, preferences.defaultSmoothing) },
                    valueRange = 0.1f..5.0f,
                )
                Text(
                    text = "Default Smoothing: ${String.format(Locale.US, "%.2f", preferences.defaultSmoothing)} (Default 0.0 = off; higher adds latency)",
                    style = MaterialTheme.typography.bodySmall,
                    color = novaColors.textSecondary,
                )
                Slider(
                    value = preferences.defaultSmoothing,
                    onValueChange = { onSetDefaultSensitivity(preferences.defaultSensitivityX, preferences.defaultSensitivityY, it) },
                    valueRange = 0f..1f,
                )
            }
        }

        // Profiles Backup, Activation & Diagnostics
        item {
            NovaCard {
                Text("System, Backups & Privacy", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenActivation,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Activation & Permissions Overview")
                    }
                    OutlinedButton(
                        onClick = onOpenDiagnostics,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.BugReport, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Diagnostics & Compatibility Matrix")
                    }
                    OutlinedButton(
                        onClick = onRestoreBackup,
                        enabled = hasBackup,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (hasBackup) "Restore Last Local Profile Backup" else "No Local Backup Yet")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { showPrivacyDialog = true },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.PrivacyTip, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Privacy")
                        }
                        OutlinedButton(
                            onClick = { showHelpDialog = true },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Help")
                        }
                        OutlinedButton(
                            onClick = { showAboutDialog = true },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("About")
                        }
                    }
                }
            }
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy & Data Handling") },
            text = {
                Text(
                    text = "• Offline-first: No account, cloud sync, analytics, or background network calls in v1.\n" +
                        "• Zero keylogging: Nova Keymapper never records typed text or passwords from other applications.\n" +
                        "• Accessibility service has canRetrieveWindowContent=false and never inspects screen content.\n" +
                        "• Pairing codes are never stored or logged.\n" +
                        "• Profile JSON files use Android Storage Access Framework (SAF) — no broad storage permissions requested.",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = { TextButton(onClick = { showPrivacyDialog = false }) { Text("OK") } },
        )
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            title = { Text("Troubleshooting & Platform Limits") },
            text = {
                Text(
                    text = "• Hardware keyboard/mouse tests require a physical USB OTG or Bluetooth HID device connected while the test screen is focused.\n" +
                        "• Ordinary Android apps cannot globally capture or inject events into every third-party game.\n" +
                        "• Shizuku on Android 11+ non-root devices must be started via Wireless Debugging and restarted after reboot.\n" +
                        "• Accessibility dispatchGesture() supports controlled taps/swipes only and can cancel concurrent user touches.",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = { TextButton(onClick = { showHelpDialog = false }) { Text("Close") } },
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("About Nova Keymapper") },
            text = {
                Text(
                    text = "NOVA KEYMAPPER v1.0.0\n" +
                        "Profile Contract: JSON Schema v1 (Android + Windows PC compatible)\n\n" +
                        "Built with Kotlin, Jetpack Compose, Material 3, AndroidX Room, DataStore, and Coil.\n" +
                        "Fonts: Space Grotesk, Plus Jakarta Sans, JetBrains Mono (SIL Open Font License).\n\n" +
                        "Independent original software. Does not include anti-cheat bypasses, recoil scripts, or automated gameplay bots.",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = { TextButton(onClick = { showAboutDialog = false }) { Text("Close") } },
        )
    }
}
