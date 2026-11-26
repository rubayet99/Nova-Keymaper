package com.example.feature.diagnostics

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import com.example.core.designsystem.CapabilityBadge
import com.example.core.designsystem.NovaCard
import com.example.core.designsystem.NovaSectionHeader
import com.example.core.designsystem.NovaWarningBanner
import com.example.core.designsystem.StatusPill
import com.example.input.InputEngineSnapshot
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.NovaMonoSmall

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticsScreen(
    snapshot: InputEngineSnapshot,
    savedProfileCount: Int,
    lastError: String?,
    onBuildReportJson: () -> String,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val novaColors = LocalNovaColors.current
    val dm = context.resources.displayMetrics
    var showExportConfirm by remember { mutableStateOf(false) }
    var exportStatus by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri != null) {
            val payload = onBuildReportJson()
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(payload.toByteArray(Charsets.UTF_8))
                }
            }.isSuccess
            exportStatus = if (ok) "Redacted diagnostic report exported." else "Failed to save diagnostic report."
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("diagnostics_screen"),
        topBar = {
            TopAppBar(
                title = { Text("Diagnostics & Compatibility") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("diagnostics_back")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh diagnostics", tint = novaColors.cyan)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (exportStatus != null) {
                item {
                    NovaWarningBanner(title = "Export Status", message = exportStatus!!, isInfo = true)
                }
            }

            // Environment Summary
            item {
                NovaCard(elevated = true) {
                    Text("Device & Environment", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Model: ${Build.MANUFACTURER} ${Build.MODEL}", style = NovaMonoSmall)
                    Text("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})", style = NovaMonoSmall)
                    Text("Display: ${dm.widthPixels}×${dm.heightPixels} px · ${dm.densityDpi} dpi", style = NovaMonoSmall)
                    Text("Saved Profiles: $savedProfileCount · Visible Input Devices: ${snapshot.connectedDevices.size}", style = NovaMonoSmall)
                    Text(
                        text = "Last Error: ${lastError ?: "None"}",
                        style = NovaMonoSmall,
                        color = if (lastError != null) novaColors.error else novaColors.success,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { showExportConfirm = true },
                        modifier = Modifier.testTag("diagnostics_export_button"),
                    ) {
                        Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export Redacted Report (JSON)")
                    }
                }
            }

            item {
                NovaSectionHeader(
                    title = "Backend Capability Matrix",
                    subtitle = "Truthful capability inspection across all 4 input backends",
                )
            }

            items(snapshot.backends, key = { it.backendId }) { backend ->
                NovaCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = backend.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        CapabilityBadge(state = backend.state)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    StatusPill(status = backend.systemStatus)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(backend.explanation, style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Focused KB: ${backend.canObserveAppFocusedKeyboard} · Focused Mouse: ${backend.canObserveAppFocusedMouse} · Gesture API: ${backend.canDispatchAccessibilityGestures} · Privileged Inject: ${backend.canPerformPrivilegedInputInjection}",
                        style = NovaMonoSmall,
                        color = novaColors.cyan,
                    )
                    if (backend.limitations.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        backend.limitations.forEach { lim ->
                            Text(
                                text = "• $lim",
                                style = MaterialTheme.typography.bodySmall,
                                color = novaColors.textSecondary,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showExportConfirm) {
        AlertDialog(
            onDismissRequest = { showExportConfirm = false },
            title = { Text("Export Redacted Diagnostics?") },
            text = {
                Text(
                    text = "This report includes Android API level, device model, backend capability states, and hashed input descriptors. Pairing codes, serial numbers, and private content are never included.",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                Button(onClick = {
                    showExportConfirm = false
                    exportLauncher.launch("nova_keymapper_diagnostics.json")
                }) {
                    Text("Choose File & Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExportConfirm = false }) { Text("Cancel") }
            },
        )
    }
}
