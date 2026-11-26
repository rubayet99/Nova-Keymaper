package com.example.feature.activation

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.device.SystemChecksSnapshot
import com.example.input.InputEngineSnapshot
import com.example.ui.theme.LocalNovaColors

/**
 * Clean Permissions Management screen matching Screenshot 4.
 * Every status pill reflects real Android permission & power state.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionsManagementScreen(
    systemChecks: SystemChecksSnapshot,
    engineSnapshot: InputEngineSnapshot,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val novaColors = LocalNovaColors.current
    var helpInfo by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showAccessibilityDisclosure by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("permissions_management_screen"),
        topBar = {
            Column {
                CenterAlignedTopAppBar(
                    title = { Text("Permissions Management", style = MaterialTheme.typography.titleLarge) },
                    actions = {
                        TextButton(
                            onClick = onDone,
                            modifier = Modifier.testTag("permissions_done_button"),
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
            contentPadding = PaddingValues(vertical = 10.dp),
        ) {
            item {
                Text(
                    text = "Required Permission",
                    style = MaterialTheme.typography.titleSmall,
                    color = novaColors.textSecondary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            item {
                StepStatusRow(
                    title = "Overlay Window Permission",
                    isPositive = systemChecks.overlayPermissionGranted,
                    positiveLabel = "Granted",
                    negativeLabel = "Grant",
                    onHelpClick = {
                        helpInfo = "Overlay Window Permission" to
                            "Allows Nova Keymapper to display the optional floating toolbar pill above games for quick access to Configs, Editor, and Settings. Overlay permission does not capture or inject input."
                    },
                    onButtonClick = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}"),
                        )
                        runCatching { context.startActivity(intent) }
                    },
                    buttonTestTag = "perm_overlay_btn",
                )
            }

            item {
                StepStatusRow(
                    title = "Run in Background Permission",
                    isPositive = systemChecks.ignoringBatteryOptimizations,
                    positiveLabel = "Granted",
                    negativeLabel = "Grant",
                    onHelpClick = {
                        helpInfo = "Run in Background Permission" to
                            "Exempts Nova Keymapper from aggressive battery sleep so the floating toolbar and device monitor stay responsive during long sessions."
                    },
                    onButtonClick = {
                        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        runCatching { context.startActivity(intent) }
                            .onFailure {
                                runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                            }
                    },
                    buttonTestTag = "perm_background_btn",
                )
            }

            item {
                StepStatusRow(
                    title = "Accessibility Gesture Service (Optional)",
                    isPositive = engineSnapshot.accessibilityBound,
                    positiveLabel = "Active",
                    negativeLabel = "Grant",
                    onHelpClick = {
                        helpInfo = "Accessibility Gesture Service" to
                            "Optional service for user-triggered tap, hold, and swipe gesture dispatch. canRetrieveWindowContent is strictly FALSE — it never reads screen content or passwords."
                    },
                    onButtonClick = { showAccessibilityDisclosure = true },
                    buttonTestTag = "perm_accessibility_btn",
                )
            }

            item {
                Text(
                    text = "Recommended Settings",
                    style = MaterialTheme.typography.titleSmall,
                    color = novaColors.textSecondary,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
                )
            }

            item {
                StepStatusRow(
                    title = "Turn Off Power Saver Mode",
                    isPositive = !systemChecks.powerSaveModeActive,
                    positiveLabel = "Off",
                    negativeLabel = "On",
                    onButtonClick = {
                        val intent = Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
                        runCatching { context.startActivity(intent) }
                            .onFailure {
                                runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                            }
                    },
                    buttonTestTag = "perm_power_saver_btn",
                )
            }
        }
    }

    helpInfo?.let { (title, body) ->
        AlertDialog(
            onDismissRequest = { helpInfo = null },
            title = { Text(title) },
            text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = { TextButton(onClick = { helpInfo = null }) { Text("OK") } },
        )
    }

    if (showAccessibilityDisclosure) {
        AlertDialog(
            onDismissRequest = { showAccessibilityDisclosure = false },
            title = { Text("Accessibility Service Disclosure") },
            text = {
                Text(
                    text = "Nova Keymapper uses Android AccessibilityService strictly for user-requested gesture dispatch (tap/hold/swipe). It never reads screen text, passwords, or unrelated app content.\n\nOpen Android Accessibility Settings?",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                Button(onClick = {
                    showAccessibilityDisclosure = false
                    runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                }) { Text("Open Settings") }
            },
            dismissButton = {
                TextButton(onClick = { showAccessibilityDisclosure = false }) { Text("Cancel") }
            },
        )
    }
}
