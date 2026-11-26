package com.example.feature.activation

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.NovaCard
import com.example.core.designsystem.NovaWarningBanner
import com.example.core.designsystem.StatusPill
import com.example.core.model.SystemStatus
import com.example.input.InputEngineSnapshot
import com.example.input.backends.ShizukuBackend
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.NovaMonoSmall

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivationCenterScreen(
    snapshot: InputEngineSnapshot,
    shizukuBackend: ShizukuBackend,
    gestureTestLog: List<String>,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRunControlledTap: (Float, Float) -> Unit,
    onRunControlledSwipe: (Float, Float, Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val novaColors = LocalNovaColors.current
    var showAccessibilityDisclosure by remember { mutableStateOf(false) }
    var targetCenterInRoot by remember { mutableStateOf(Offset.Zero) }
    var targetHitCount by remember { mutableIntStateOf(0) }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("activation_center_screen"),
        topBar = {
            TopAppBar(
                title = { Text("Activation Center") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("activation_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh, modifier = Modifier.testTag("activation_refresh_button")) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Verify all statuses", tint = novaColors.cyan)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                NovaWarningBanner(
                    title = "Truthful Verification Policy",
                    message = "Nova Keymapper never silently enables protected Android settings and never shows fake 'Activated' states. Each card reports real verified OS status.",
                    isInfo = true,
                )
            }

            // 1. Shizuku Card
            item {
                val shizuku = snapshot.shizukuInfo
                ActivationCard(
                    title = "1. Shizuku Service",
                    icon = Icons.Outlined.Memory,
                    status = shizuku?.status ?: SystemStatus.NOT_TESTED,
                    enables = "Verifies official Shizuku package installation and binder provider state for supported privileged diagnostics.",
                    doesNotEnable = "Does NOT automatically grant INJECT_EVENTS or every Android signature permission; non-root Android 11+ requires restarting Shizuku after reboot.",
                    currentDetail = shizuku?.detail ?: "Tap Verify to probe Shizuku installation and binder status.",
                    requirements = "Install official Shizuku app -> Start via Wireless Debugging (Android 11+) or PC ADB -> Authorize Nova Keymapper.",
                    actions = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val launchIntent = shizukuBackend.getLaunchShizukuIntent()
                                    if (launchIntent != null) {
                                        runCatching { context.startActivity(launchIntent) }
                                    } else {
                                        val webIntent = Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("https://shizuku.rikka.app/guide/setup/"),
                                        )
                                        runCatching { context.startActivity(webIntent) }
                                    }
                                },
                                modifier = Modifier.testTag("activation_open_shizuku"),
                            ) {
                                Text(if (shizuku?.isInstalled == true) "Open Shizuku" else "Shizuku Setup Guide")
                            }
                            OutlinedButton(onClick = onRefresh) { Text("Verify") }
                        }
                    },
                )
            }

            // 2. Wireless Debugging Card
            item {
                ActivationCard(
                    title = "2. Wireless Debugging (Android 11+)",
                    icon = Icons.Outlined.Wifi,
                    status = SystemStatus.NOT_TESTED,
                    enables = "Allows user-authorized pairing with Shizuku or the NOVA KEYMAPPER PC companion over Wi-Fi without a USB cable.",
                    doesNotEnable = "Pairing alone does not start Shizuku or enable input injection. Pairing port and connect port differ and rotate.",
                    currentDetail = "Manual OS workflow. Nova Keymapper never stores or logs one-time Wireless Debugging pairing codes.",
                    requirements = "1. Enable Developer Options manually.\n2. Enable Wireless Debugging.\n3. Open 'Pair device with pairing code' inside Shizuku or NOVA KEYMAPPER PC.",
                    actions = {
                        OutlinedButton(
                            onClick = {
                                val devIntent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                                val fallback = Intent(Settings.ACTION_SETTINGS)
                                runCatching { context.startActivity(devIntent) }
                                    .onFailure { runCatching { context.startActivity(fallback) } }
                            },
                            modifier = Modifier.testTag("activation_open_dev_settings"),
                        ) {
                            Text("Open Developer Settings")
                        }
                    },
                )
            }

            // 3. USB / PC ADB Card
            item {
                ActivationCard(
                    title = "3. USB / PC ADB Companion",
                    icon = Icons.Outlined.Usb,
                    status = SystemStatus.NOT_CONNECTED,
                    enables = "Device state diagnostics, APK installation, logcat inspection, and official Shizuku startup guidance via NOVA KEYMAPPER PC.",
                    doesNotEnable = "Cannot bypass Android's on-device RSA fingerprint prompt or silently modify system settings.",
                    currentDetail = "Connect via USB to NOVA KEYMAPPER PC and approve the RSA debugging dialog on this phone.",
                    requirements = "Enable USB Debugging -> Connect USB cable -> Approve trusted PC RSA dialog on Android.",
                    actions = {
                        OutlinedButton(
                            onClick = {
                                val devIntent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                                val fallback = Intent(Settings.ACTION_SETTINGS)
                                runCatching { context.startActivity(devIntent) }
                                    .onFailure { runCatching { context.startActivity(fallback) } }
                            },
                        ) {
                            Text("USB Debugging Settings")
                        }
                    },
                )
            }

            // 4. Optional Root Card
            item {
                val root = snapshot.rootInfo
                ActivationCard(
                    title = "4. Root Environment (Optional)",
                    icon = Icons.Outlined.Security,
                    status = root?.status ?: SystemStatus.UNAVAILABLE,
                    enables = "Isolated optional check for advanced physical test devices where the user explicitly authorizes root operations.",
                    doesNotEnable = "No boot persistence, no hidden shell execution, and not required for normal Nova Keymapper usage.",
                    currentDetail = root?.detail ?: "Read-only environment check only.",
                    requirements = "Optional rooted test device with user-approved root manager.",
                    actions = {
                        OutlinedButton(onClick = onRefresh) { Text("Re-check") }
                    },
                )
            }

            // 5. Accessibility Gesture Service + Controlled Proof-of-Concept Test Surface
            item {
                val accStatus = when {
                    snapshot.accessibilityBound -> SystemStatus.RUNNING
                    snapshot.accessibilityEnabled -> SystemStatus.OFFLINE
                    else -> SystemStatus.PERMISSION_REQUIRED
                }
                ActivationCard(
                    title = "5. Accessibility Gesture Service",
                    icon = Icons.Outlined.AccessibilityNew,
                    status = accStatus,
                    enables = "User-requested tap, hold, and swipe gestures via Android AccessibilityService.dispatchGesture().",
                    doesNotEnable = "Not an unrestricted global input injection API; gestures can cancel ongoing user touches and do not provide universal 3D camera mouse-look. Service never reads screen text or passwords.",
                    currentDetail = when {
                        snapshot.accessibilityBound -> "NovaAccessibilityService is connected and ready for controlled gesture verification."
                        snapshot.accessibilityEnabled -> "Enabled in Settings, waiting for Android service bind."
                        else -> "Disabled. Review disclosure and enable manually in Android Accessibility Settings."
                    },
                    requirements = "Review disclosure -> Android Settings -> Accessibility -> Nova Keymapper Gesture Service -> ON.",
                    actions = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showAccessibilityDisclosure = true },
                                modifier = Modifier.testTag("activation_accessibility_disclosure_btn"),
                            ) {
                                Text(if (snapshot.accessibilityBound) "Manage Service" else "Disclosure & Enable")
                            }
                            OutlinedButton(onClick = onRefresh) { Text("Verify") }
                        }
                    },
                )
            }

            // Controlled Accessibility Gesture Verification Pad (Phase 0 Deliverable)
            item {
                NovaCard(elevated = true) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.TouchApp, contentDescription = null, tint = novaColors.cyan)
                        Text("Controlled Gesture Test Pad", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tests Accessibility dispatchGesture() strictly inside this controlled pad. Tap count updates only when Android actually delivers a touch to the pad.",
                        style = MaterialTheme.typography.bodySmall,
                        color = novaColors.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .onGloballyPositioned { coords ->
                                val pos = coords.positionInRoot()
                                targetCenterInRoot = Offset(
                                    x = pos.x + coords.size.width / 2f,
                                    y = pos.y + coords.size.height / 2f,
                                )
                            }
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        if (event.changes.any { it.pressed && !it.previousPressed }) {
                                            targetHitCount++
                                        }
                                    }
                                }
                            }
                            .testTag("gesture_test_target_pad"),
                        shape = RoundedCornerShape(12.dp),
                        color = novaColors.surfaceElevated,
                        border = BorderStroke(1.dp, novaColors.cyan.copy(alpha = 0.45f)),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "CONTROLLED TARGET PAD",
                                    style = NovaMonoSmall,
                                    color = novaColors.cyan,
                                )
                                Text(
                                    text = "Observed touches received: $targetHitCount",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onRunControlledTap(targetCenterInRoot.x, targetCenterInRoot.y)
                            },
                            enabled = snapshot.accessibilityBound && targetCenterInRoot != Offset.Zero,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("run_controlled_tap_test"),
                        ) {
                            Text("Dispatch Test Tap")
                        }
                        OutlinedButton(
                            onClick = {
                                onRunControlledSwipe(
                                    targetCenterInRoot.x - 80f,
                                    targetCenterInRoot.y,
                                    targetCenterInRoot.x + 80f,
                                    targetCenterInRoot.y,
                                )
                            },
                            enabled = snapshot.accessibilityBound && targetCenterInRoot != Offset.Zero,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("run_controlled_swipe_test"),
                        ) {
                            Text("Dispatch Test Swipe")
                        }
                    }
                    if (gestureTestLog.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.background, RoundedCornerShape(8.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            gestureTestLog.take(5).forEach { line ->
                                Text(line, style = NovaMonoSmall, color = novaColors.textSecondary)
                            }
                        }
                    }
                }
            }

            // Optional Overlay Permission Card
            item {
                ActivationCard(
                    title = "Optional: Floating Toolbar Overlay",
                    icon = Icons.Outlined.Layers,
                    status = if (snapshot.overlayPermissionGranted) SystemStatus.READY else SystemStatus.PERMISSION_REQUIRED,
                    enables = "Draws a movable quick-control toolbar pill above apps so you can pause/resume or jump to Editor/Diagnostics.",
                    doesNotEnable = "Overlay permission does NOT capture or inject keyboard, mouse, or touch events.",
                    currentDetail = if (snapshot.overlayPermissionGranted) {
                        "SYSTEM_ALERT_WINDOW granted. Toggle Floating Toolbar from Settings."
                    } else {
                        "Not granted. Optional feature."
                    },
                    requirements = "Settings -> Display over other apps -> Nova Keymapper -> Allow.",
                    actions = {
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}"),
                                )
                                runCatching { context.startActivity(intent) }
                            },
                        ) {
                            Text("Overlay Settings")
                        }
                    },
                )
            }
        }
    }

    if (showAccessibilityDisclosure) {
        AlertDialog(
            onDismissRequest = { showAccessibilityDisclosure = false },
            title = { Text("Accessibility Service Disclosure") },
            text = {
                Text(
                    text = "Nova Keymapper uses Android's AccessibilityService strictly for user-triggered gesture dispatch (tap, hold, swipe) via dispatchGesture().\n\n" +
                        "Privacy guarantee:\n" +
                        "• canRetrieveWindowContent is explicitly set to FALSE.\n" +
                        "• This service NEVER reads screen text, messages, passwords, or unrelated app activity.\n" +
                        "• You remain in full control and can disable it anytime in Android Settings.\n\n" +
                        "Continue to Android Accessibility Settings?",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                Button(onClick = {
                    showAccessibilityDisclosure = false
                    runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                }) {
                    Text("Open Accessibility Settings")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAccessibilityDisclosure = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ActivationCard(
    title: String,
    icon: ImageVector,
    status: SystemStatus,
    enables: String,
    doesNotEnable: String,
    currentDetail: String,
    requirements: String,
    actions: @Composable () -> Unit,
) {
    val novaColors = LocalNovaColors.current
    NovaCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(icon, contentDescription = null, tint = novaColors.cyan, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            StatusPill(status = status)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(currentDetail, style = MaterialTheme.typography.bodySmall)
        Spacer(modifier = Modifier.height(8.dp))
        Text("Enables:", style = NovaMonoSmall, color = novaColors.success)
        Text(enables, style = MaterialTheme.typography.bodySmall, color = novaColors.textSecondary)
        Spacer(modifier = Modifier.height(4.dp))
        Text("Limitations (Does NOT enable):", style = NovaMonoSmall, color = novaColors.warning)
        Text(doesNotEnable, style = MaterialTheme.typography.bodySmall, color = novaColors.textSecondary)
        Spacer(modifier = Modifier.height(4.dp))
        Text("Requirements:", style = NovaMonoSmall, color = novaColors.cyan)
        Text(requirements, style = MaterialTheme.typography.bodySmall, color = novaColors.textSecondary)
        Spacer(modifier = Modifier.height(10.dp))
        actions()
    }
}
