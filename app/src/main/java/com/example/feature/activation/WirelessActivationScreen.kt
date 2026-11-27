package com.example.feature.activation

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.adb.ActivationStage
import com.example.adb.AdbDiscoveredPorts
import com.example.adb.DaemonActivationState
import com.example.core.designsystem.NovaBadge
import com.example.core.designsystem.NovaCard
import com.example.core.device.SystemChecksSnapshot
import com.example.service.overlay.FloatingToolbarService
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.NovaMonoSmall

/**
 * Standalone Android 11+ Wireless Debugging Pairing & 1-Click Auto-Activation Screen.
 * - First-time setup: Generates persistent RSA-2048 keys (Android Keystore wrapped), starts NsdManager
 *   mDNS discovery (`_adb-tls-pairing._tcp`), and offers BOTH an Inline Notification Reply box and a
 *   Floating Pairing Helper Overlay so the user can enter the 6-digit code directly over Developer Options.
 * - Subsequent uses: True 1-Click Auto-Activate enables `adb_wifi_enabled` (via auto-granted
 *   `WRITE_SECURE_SETTINGS`), discovers `_adb-tls-connect._tcp`, authenticates silently with the
 *   saved RSA keypair, and launches the UID 2000 `InputInjectorMain` daemon in under 1 second.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WirelessActivationScreen(
    systemChecks: SystemChecksSnapshot,
    adbState: DaemonActivationState,
    discoveredPorts: AdbDiscoveredPorts,
    onStartPortScanner: () -> Unit,
    onStopPortScanner: () -> Unit,
    onPairOnce: (code: String, manualPort: Int?) -> Unit,
    onActivateOneClick: (manualConnectPort: Int?) -> Unit,
    onStopDaemon: () -> Unit,
    onPostPairingNotification: () -> Boolean,
    onRevokeKeys: () -> Unit,
    onRefresh: () -> Unit,
    onOpenFullActivationCenter: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val novaColors = LocalNovaColors.current

    var pairingCodeInput by remember { mutableStateOf("") }
    var manualPairPortInput by remember { mutableStateOf("") }
    var manualConnectPortInput by remember { mutableStateOf("") }
    var showRevokeConfirm by remember { mutableStateOf(false) }
    var helpDialogText by remember { mutableStateOf<Pair<String, String>?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onPostPairingNotification()
        }
    }

    DisposableEffect(Unit) {
        onStartPortScanner()
        onDispose { onStopPortScanner() }
    }

    fun openDevSettings() {
        val devIntent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        val fallback = Intent(Settings.ACTION_SETTINGS)
        runCatching { context.startActivity(devIntent) }
            .onFailure { runCatching { context.startActivity(fallback) } }
    }

    val isBusy = adbState.stage in setOf(
        ActivationStage.PAIRING_HANDSHAKE,
        ActivationStage.ENABLING_ADB_WIFI,
        ActivationStage.DISCOVERING_PORT,
        ActivationStage.AUTHENTICATING_RSA,
        ActivationStage.SPAWNING_DAEMON,
    )

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("wireless_activation_screen"),
        topBar = {
            Column {
                CenterAlignedTopAppBar(
                    title = { Text("Wireless Auto-Activation", style = MaterialTheme.typography.titleLarge) },
                    actions = {
                        IconButton(onClick = onRefresh, modifier = Modifier.testTag("wireless_refresh_btn")) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Refresh status")
                        }
                        TextButton(
                            onClick = onDone,
                            modifier = Modifier.testTag("wireless_done_button"),
                        ) {
                            Text(
                                text = "Done",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
                HorizontalDivider(color = novaColors.border, thickness = 1.dp)
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Card 1: Persistent RSA Identity & Live Daemon Status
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
                            Icon(Icons.Outlined.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Persistent RSA-2048 Identity", style = MaterialTheme.typography.titleMedium)
                        }
                        NovaBadge(
                            text = when {
                                adbState.daemonHealth.isAlive -> "UID ${adbState.daemonHealth.uid} LIVE"
                                adbState.isPaired -> "PAIRED ONCE"
                                else -> "UNPAIRED"
                            },
                            tint = when {
                                adbState.daemonHealth.isAlive -> novaColors.success
                                adbState.isPaired -> novaColors.cyan
                                else -> novaColors.warning
                            },
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "RSA SHA-256: ${adbState.rsaFingerprint}",
                        style = NovaMonoSmall,
                        color = novaColors.cyan,
                    )
                    Text(
                        text = "WRITE_SECURE_SETTINGS: ${if (adbState.hasWriteSecureSettings) "GRANTED (Auto Wi-Fi ADB ✓)" else "Will auto-grant on first daemon boot"}",
                        style = NovaMonoSmall,
                        color = if (adbState.hasWriteSecureSettings) novaColors.success else novaColors.textSecondary,
                    )
                    Text(
                        text = "mDNS Ports: Pair=${discoveredPorts.pairingPort ?: "Scanning..."} · Connect=${discoveredPorts.connectPort ?: "Scanning..."}",
                        style = NovaMonoSmall,
                        color = novaColors.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = adbState.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                if (adbState.daemonHealth.isAlive) {
                                    onStopDaemon()
                                } else {
                                    onActivateOneClick(manualConnectPortInput.trim().toIntOrNull())
                                }
                            },
                            enabled = !isBusy && (adbState.isPaired || adbState.daemonHealth.isAlive),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("wireless_one_click_activate_btn"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (adbState.daemonHealth.isAlive) novaColors.error else novaColors.success,
                            ),
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            } else {
                                Icon(Icons.Outlined.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(if (adbState.daemonHealth.isAlive) "Stop Daemon" else "1-Click Activate")
                        }
                        OutlinedButton(
                            onClick = { showRevokeConfirm = true },
                            modifier = Modifier.testTag("wireless_revoke_keys_btn"),
                        ) {
                            Icon(Icons.Outlined.DeleteForever, contentDescription = "Reset RSA keys", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Card 2: First-Time Pairing Helper (Notification Reply + Floating Overlay Helper)
            item {
                NovaCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "First-Time Pairing Helper (Android 11+)",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        IconButton(
                            onClick = {
                                helpDialogText = "How One-Time Pairing Works" to
                                    "1. Tap 'Inline Notification Reply' or 'Floating Helper'.\n" +
                                    "2. Tap 'Open Developer Options' → Wireless debugging → 'Pair device with pairing code'.\n" +
                                    "3. Enter the 6-digit code directly into the notification reply or floating card.\n" +
                                    "4. Nova Keymapper completes the SPAKE2+ TLS handshake, stores your encrypted RSA keypair, auto-grants WRITE_SECURE_SETTINGS, and never asks for a pairing code again."
                            },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Help, contentDescription = "Pairing help", modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Pair once while viewing Developer Options. Every future launch uses silent 1-click RSA activation with zero pairing codes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = novaColors.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // Two helper launch buttons: Notification Reply + Floating Overlay
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    if (!onPostPairingNotification()) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                } else {
                                    onPostPairingNotification()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("wireless_post_notification_btn"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Notification Reply", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                if (Settings.canDrawOverlays(context)) {
                                    FloatingToolbarService.showPairingHelperOverlay(context)
                                    openDevSettings()
                                } else {
                                    helpDialogText = "Overlay Permission Needed" to
                                        "Grant 'Display over other apps' permission first to show the floating pairing card on top of Developer Options, or use the Inline Notification Reply button instead."
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("wireless_floating_helper_btn"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Outlined.PictureInPictureAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Floating Card", maxLines = 1)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = { openDevSettings() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wireless_open_dev_options_btn"),
                    ) {
                        Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Developer Options → Wireless Debugging")
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = novaColors.border)
                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Direct Code Entry (Split-Screen / Manual)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = pairingCodeInput,
                            onValueChange = { pairingCodeInput = it.filter(Char::isDigit).take(6) },
                            label = { Text("6-Digit Code") },
                            placeholder = { Text("123456") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("wireless_pairing_code_input"),
                        )
                        OutlinedTextField(
                            value = manualPairPortInput,
                            onValueChange = { manualPairPortInput = it.filter(Char::isDigit).take(5) },
                            label = { Text("Pair Port") },
                            placeholder = { Text(discoveredPorts.pairingPort?.toString() ?: "Auto") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(0.85f)
                                .testTag("wireless_pairing_port_input"),
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Button(
                        onClick = {
                            onPairOnce(pairingCodeInput, manualPairPortInput.toIntOrNull())
                        },
                        enabled = !isBusy && pairingCodeInput.length == 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wireless_submit_pair_btn"),
                    ) {
                        Text("Pair Permanently & Auto-Activate")
                    }
                }
            }

            // Card 3: System Pre-Check Checklist
            item {
                NovaCard {
                    Text("Live System Pre-Checks", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    StepStatusRow(
                        title = "Developer Options",
                        isPositive = systemChecks.developerOptionsEnabled,
                        positiveLabel = "On",
                        negativeLabel = "Off",
                        onButtonClick = { openDevSettings() },
                        buttonTestTag = "wireless_step1_btn",
                    )
                    StepStatusRow(
                        title = "Wireless Debugging (adb_wifi_enabled)",
                        isPositive = systemChecks.wirelessDebuggingEnabled || adbState.isAdbWifiEnabled,
                        positiveLabel = "On",
                        negativeLabel = "Off",
                        onButtonClick = { openDevSettings() },
                        buttonTestTag = "wireless_step3_btn",
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = manualConnectPortInput,
                        onValueChange = { manualConnectPortInput = it.filter(Char::isDigit).take(5) },
                        label = { Text("Optional Manual Connect Port (Override mDNS)") },
                        placeholder = { Text(discoveredPorts.connectPort?.toString() ?: "Auto-discovered via NsdManager") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Card 4: Live Activation Console
            if (adbState.logLines.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF070E1C),
                        border = BorderStroke(1.dp, novaColors.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Activation Telemetry Log",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFF00D2FF),
                            )
                            adbState.logLines.take(10).forEach { line ->
                                Text(
                                    text = line,
                                    style = NovaMonoSmall,
                                    color = Color(0xCCBFD8FF),
                                )
                            }
                        }
                    }
                }
            }

            item {
                TextButton(
                    onClick = onOpenFullActivationCenter,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Open Accessibility & Diagnostic Test Pad →")
                }
            }
        }
    }

    if (showRevokeConfirm) {
        AlertDialog(
            onDismissRequest = { showRevokeConfirm = false },
            title = { Text("Reset Persisted RSA Keys?") },
            text = {
                Text("This clears your stored ADB RSA-2048 keypair and generates a fresh identity. You will need to run one-time Wireless Debugging pairing again.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRevokeConfirm = false
                        onRevokeKeys()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = novaColors.error),
                ) { Text("Reset Keys") }
            },
            dismissButton = {
                TextButton(onClick = { showRevokeConfirm = false }) { Text("Cancel") }
            },
        )
    }

    helpDialogText?.let { (title, body) ->
        AlertDialog(
            onDismissRequest = { helpDialogText = null },
            title = { Text(title) },
            text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = { helpDialogText = null }) { Text("Got it") }
            },
        )
    }
}

@Composable
fun StepStatusRow(
    title: String,
    isPositive: Boolean,
    positiveLabel: String,
    negativeLabel: String,
    onButtonClick: () -> Unit,
    buttonTestTag: String,
    subtitle: String? = null,
    onHelpClick: (() -> Unit)? = null,
) {
    val novaColors = LocalNovaColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (onHelpClick != null) {
                        IconButton(
                            onClick = onHelpClick,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Help,
                                contentDescription = "Help for $title",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = novaColors.textSecondary,
                    )
                }
            }
            Button(
                onClick = onButtonClick,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isPositive) novaColors.success else novaColors.error,
                    contentColor = Color.White,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                modifier = Modifier
                    .width(84.dp)
                    .testTag(buttonTestTag),
            ) {
                Text(
                    text = if (isPositive) positiveLabel else negativeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                )
            }
        }
        HorizontalDivider(color = novaColors.border.copy(alpha = 0.6f))
    }
}
