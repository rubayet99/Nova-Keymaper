package com.example.feature.activation

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.material.icons.filled.Help
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.core.device.SystemChecksSnapshot
import com.example.input.InputEngineSnapshot
import com.example.input.backends.ShizukuBackend
import com.example.ui.theme.LocalNovaColors

/**
 * Clean step-by-step Wireless Activation Tool matching Screenshot 2.
 * Every green "On" / coral "Off" pill reflects genuine live Android Settings / Service state.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WirelessActivationScreen(
    systemChecks: SystemChecksSnapshot,
    engineSnapshot: InputEngineSnapshot,
    shizukuBackend: ShizukuBackend,
    onRefresh: () -> Unit,
    onOpenFullActivationCenter: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val novaColors = LocalNovaColors.current
    var helpDialogTitle by remember { mutableStateOf<String?>(null) }
    var helpDialogBody by remember { mutableStateOf<String?>(null) }
    var showVerifyResult by remember { mutableStateOf<String?>(null) }

    fun openDevSettings() {
        val devIntent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        val fallback = Intent(Settings.ACTION_SETTINGS)
        runCatching { context.startActivity(devIntent) }
            .onFailure { runCatching { context.startActivity(fallback) } }
    }

    val shizukuReady = engineSnapshot.shizukuInfo?.isBinderAlive == true
    val anyServiceReady = shizukuReady || engineSnapshot.accessibilityBound

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("wireless_activation_screen"),
        topBar = {
            Column {
                CenterAlignedTopAppBar(
                    title = { Text("Wireless Activation Tool", style = MaterialTheme.typography.titleLarge) },
                    actions = {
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
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            // Step 1: Developer Options
            item {
                StepStatusRow(
                    title = "1. Turn On \"Developer Options\" from System Settings",
                    isPositive = systemChecks.developerOptionsEnabled,
                    positiveLabel = "On",
                    negativeLabel = "Off",
                    onButtonClick = { openDevSettings() },
                    buttonTestTag = "wireless_step1_btn",
                )
            }

            // Step 2: USB Debugging
            item {
                StepStatusRow(
                    title = "2. Turn On \"USB debugging\" from Developer Options",
                    isPositive = systemChecks.usbDebuggingEnabled,
                    positiveLabel = "On",
                    negativeLabel = "Off",
                    onButtonClick = { openDevSettings() },
                    buttonTestTag = "wireless_step2_btn",
                )
            }

            // Step 3: Wireless Debugging
            item {
                StepStatusRow(
                    title = "3. Turn on Wireless debugging",
                    subtitle = "If this option doesn't detect correctly, please re-enable \"Wireless debugging\" in Developer Options.",
                    isPositive = systemChecks.wirelessDebuggingEnabled,
                    positiveLabel = "On",
                    negativeLabel = "Off",
                    onHelpClick = {
                        helpDialogTitle = "Wireless Debugging (Android 11+)"
                        helpDialogBody = "Open Developer Options → Wireless debugging and switch it ON while connected to Wi-Fi. Android requires manual user enablement."
                    },
                    onButtonClick = { openDevSettings() },
                    buttonTestTag = "wireless_step3_btn",
                )
            }

            // Step 4: Navigate to Settings to Pair/Connect
            item {
                StepStatusRow(
                    title = "4. Navigate to Settings to Pair / Connect",
                    extraLinkText = "View Unpair Instructions",
                    onExtraLinkClick = {
                        helpDialogTitle = "Unpair / Revoke Authorizations"
                        helpDialogBody = "To revoke paired devices, open Android Developer Options → Wireless debugging → select a paired device → Forget, or tap 'Revoke USB debugging authorizations'."
                    },
                    isPositive = shizukuReady,
                    positiveLabel = "Paired",
                    negativeLabel = "Pair",
                    onHelpClick = {
                        helpDialogTitle = "Pairing via Shizuku or PC Companion"
                        helpDialogBody = "Open Wireless debugging → 'Pair device with pairing code' and enter the one-time code inside the Shizuku app or NOVA KEYMAPPER PC. Nova Keymapper never stores or logs pairing codes."
                    },
                    onButtonClick = {
                        val shizukuIntent = shizukuBackend.getLaunchShizukuIntent()
                        if (shizukuIntent != null) {
                            runCatching { context.startActivity(shizukuIntent) }
                        } else {
                            openDevSettings()
                        }
                    },
                    buttonTestTag = "wireless_step4_pair_btn",
                )
            }

            // Step 5: Service / Port Readiness Check
            item {
                StepStatusRow(
                    title = "5. Verify Shizuku / Service Binder Status",
                    subtitle = engineSnapshot.shizukuInfo?.detail,
                    isPositive = anyServiceReady,
                    positiveLabel = "Ready",
                    negativeLabel = "Off",
                    onButtonClick = onRefresh,
                    buttonTestTag = "wireless_step5_port_btn",
                )
            }

            // Step 6: Click to verify / activate
            item {
                StepStatusRow(
                    title = "6. Click to verify & activate",
                    subtitle = "Not responding? Disable and re-enable \"USB debugging\" in Developer Options, or open Accessibility / Full Activation Center.",
                    isPositive = anyServiceReady,
                    positiveLabel = "Verified",
                    negativeLabel = "Activate",
                    onHelpClick = {
                        helpDialogTitle = "Honest Activation Check"
                        helpDialogBody = "Nova Keymapper verifies real Android service bindings (Shizuku binder & AccessibilityService). It never displays a fake Activated state if the OS service is stopped."
                    },
                    onButtonClick = {
                        onRefresh()
                        showVerifyResult = if (anyServiceReady) {
                            "Verified: A supported backend is running (${engineSnapshot.activeBackendName})."
                        } else {
                            "Not yet active. Complete Steps 1–4 with Shizuku / PC ADB, or enable Nova Keymapper Accessibility Gesture Service in Activation Center."
                        }
                    },
                    buttonTestTag = "wireless_step6_activate_btn",
                )
            }

            // Bottom links matching Screenshot 2's "Click me to watch tutorial"
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Open step-by-step setup guide",
                        style = MaterialTheme.typography.titleMedium.copy(
                            textDecoration = TextDecoration.Underline,
                        ),
                        color = novaColors.textSecondary,
                        modifier = Modifier
                            .clickable {
                                helpDialogTitle = "Wireless Activation Guide"
                                helpDialogBody = "1. In Android Settings → About phone, tap Build Number 7 times to unlock Developer Options.\n" +
                                    "2. Enable USB Debugging and Wireless Debugging (while on Wi-Fi).\n" +
                                    "3. Install official Shizuku or connect to NOVA KEYMAPPER PC to pair using the one-time pairing code.\n" +
                                    "4. Alternatively, enable Nova Keymapper Gesture Service in Accessibility Settings for controlled gesture dispatch."
                            }
                            .testTag("wireless_tutorial_link"),
                    )
                    TextButton(onClick = onOpenFullActivationCenter) {
                        Text("Open Full Activation Center & Gesture Test Pad →")
                    }
                }
            }
        }
    }

    if (helpDialogTitle != null && helpDialogBody != null) {
        AlertDialog(
            onDismissRequest = {
                helpDialogTitle = null
                helpDialogBody = null
            },
            title = { Text(helpDialogTitle!!) },
            text = { Text(helpDialogBody!!, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
                    helpDialogTitle = null
                    helpDialogBody = null
                }) { Text("Got it") }
            },
        )
    }

    if (showVerifyResult != null) {
        AlertDialog(
            onDismissRequest = { showVerifyResult = null },
            title = { Text("Verification Result") },
            text = { Text(showVerifyResult!!, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                Button(onClick = { showVerifyResult = null }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showVerifyResult = null
                    onOpenFullActivationCenter()
                }) { Text("Activation Center") }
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
    extraLinkText: String? = null,
    onExtraLinkClick: (() -> Unit)? = null,
    onHelpClick: (() -> Unit)? = null,
) {
    val novaColors = LocalNovaColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (onHelpClick != null) {
                        IconButton(
                            onClick = onHelpClick,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Help,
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
                if (!extraLinkText.isNullOrBlank() && onExtraLinkClick != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = extraLinkText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable(onClick = onExtraLinkClick),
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
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                modifier = Modifier
                    .width(96.dp)
                    .testTag(buttonTestTag),
            ) {
                Text(
                    text = if (isPositive) positiveLabel else negativeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
        }
        HorizontalDivider(
            color = novaColors.border.copy(alpha = 0.7f),
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}
