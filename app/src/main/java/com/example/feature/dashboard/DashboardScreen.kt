package com.example.feature.dashboard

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Mouse
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.CapabilityBadge
import com.example.core.designsystem.LocalNovaStrings
import com.example.core.designsystem.NovaCard
import com.example.core.designsystem.NovaEmptyState
import com.example.core.designsystem.NovaSectionHeader
import com.example.core.designsystem.NovaWarningBanner
import com.example.core.designsystem.StatusPill
import com.example.core.model.CapabilityState
import com.example.core.model.KeymapProfile
import com.example.core.model.SystemStatus
import com.example.input.InputEngineSnapshot
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.NovaMonoSmall

@Composable
fun DashboardScreen(
    snapshot: InputEngineSnapshot,
    activeProfile: KeymapProfile?,
    recentProfiles: List<KeymapProfile>,
    toolbarRunning: Boolean,
    onRefresh: () -> Unit,
    onOpenGames: () -> Unit,
    onOpenMapper: (KeymapProfile?) -> Unit,
    onOpenDevices: () -> Unit,
    onOpenActivation: () -> Unit,
    onOpenKeyboardTest: () -> Unit,
    onOpenMouseTest: () -> Unit,
    onOpenCalibration: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onCreateStarterProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val novaColors = LocalNovaColors.current
    val strings = LocalNovaStrings.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Hero Brand & Live Backend Card
        item {
            NovaHeroHeader(
                brandTitle = strings.brandTitle,
                subtitle = strings.brandSubtitle,
                activeBackendName = snapshot.activeBackendName,
                activeBackendState = snapshot.activeBackendState,
                toolbarRunning = toolbarRunning,
                onRefresh = onRefresh,
            )
        }

        // Truthful Compatibility Notice when privileged/accessibility capabilities are absent
        if (snapshot.activeBackendState != CapabilityState.VERIFIED) {
            item {
                NovaWarningBanner(
                    title = "Platform Capability Notice",
                    message = "Android restricts global cross-app input injection. Hardware tests work inside Nova Keymapper immediately; controlled gestures require user-enabled Accessibility, and external backends are verified truthfully in Activation Center.",
                )
            }
        }

        // Live System Status Grid (100% real system state)
        item {
            NovaSectionHeader(
                title = strings.systemStatus,
                subtitle = "Live readouts from Android InputManager, PackageManager & Settings",
                trailing = {
                    OutlinedButton(
                        onClick = onOpenDiagnostics,
                        modifier = Modifier.testTag("dashboard_diagnostics_button"),
                    ) {
                        Icon(Icons.Outlined.BugReport, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.diagnostics)
                    }
                },
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatusMetricTile(
                        title = strings.externalKeyboard,
                        status = snapshot.keyboardStatus,
                        icon = Icons.Outlined.Keyboard,
                        onClick = onOpenKeyboardTest,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("status_tile_keyboard"),
                    )
                    StatusMetricTile(
                        title = strings.externalMouse,
                        status = snapshot.mouseStatus,
                        icon = Icons.Outlined.Mouse,
                        onClick = onOpenMouseTest,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("status_tile_mouse"),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatusMetricTile(
                        title = strings.shizukuService,
                        status = snapshot.shizukuInfo?.status ?: SystemStatus.NOT_TESTED,
                        icon = Icons.Outlined.Memory,
                        onClick = onOpenActivation,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("status_tile_shizuku"),
                    )
                    StatusMetricTile(
                        title = strings.accessibilityService,
                        status = when {
                            snapshot.accessibilityBound -> SystemStatus.RUNNING
                            snapshot.accessibilityEnabled -> SystemStatus.OFFLINE
                            else -> SystemStatus.PERMISSION_REQUIRED
                        },
                        icon = Icons.Outlined.AccessibilityNew,
                        onClick = onOpenActivation,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("status_tile_accessibility"),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatusMetricTile(
                        title = strings.overlayPermission,
                        status = if (snapshot.overlayPermissionGranted) SystemStatus.READY else SystemStatus.PERMISSION_REQUIRED,
                        icon = Icons.Outlined.Layers,
                        onClick = onOpenActivation,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("status_tile_overlay"),
                    )
                    StatusMetricTile(
                        title = strings.rootEnvironment,
                        status = snapshot.rootInfo?.status ?: SystemStatus.UNAVAILABLE,
                        icon = Icons.Outlined.Security,
                        onClick = onOpenActivation,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("status_tile_root"),
                    )
                }
            }
        }

        // Quick Actions Grid
        item {
            NovaSectionHeader(title = strings.quickActions)
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickActionButton(
                        label = strings.activationCenter,
                        icon = Icons.Outlined.Security,
                        accent = novaColors.cyan,
                        onClick = onOpenActivation,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_action_activation"),
                    )
                    QuickActionButton(
                        label = strings.keyboardTest,
                        icon = Icons.Outlined.Keyboard,
                        accent = novaColors.purple,
                        onClick = onOpenKeyboardTest,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_action_keyboard_test"),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickActionButton(
                        label = strings.mouseTest,
                        icon = Icons.Outlined.Mouse,
                        accent = novaColors.cyan,
                        onClick = onOpenMouseTest,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_action_mouse_test"),
                    )
                    QuickActionButton(
                        label = strings.calibration,
                        icon = Icons.Outlined.Straighten,
                        accent = novaColors.purple,
                        onClick = onOpenCalibration,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_action_calibration"),
                    )
                }
            }
        }

        // Active Profile & Recent Profiles
        item {
            NovaSectionHeader(
                title = strings.activeProfile,
                trailing = {
                    FilledTonalButton(
                        onClick = onOpenGames,
                        modifier = Modifier.testTag("dashboard_open_games_button"),
                    ) {
                        Icon(Icons.Outlined.SportsEsports, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.navGames)
                    }
                },
            )
        }

        if (activeProfile == null) {
            item {
                NovaEmptyState(
                    icon = Icons.Outlined.Tune,
                    title = strings.noProfileSelected,
                    message = "Create your first normalized control layout or pick an installed game to configure.",
                    action = {
                        Button(
                            onClick = onCreateStarterProfile,
                            modifier = Modifier.testTag("create_starter_profile_button"),
                        ) {
                            Text("Create Starter Layout")
                        }
                    },
                )
            }
        } else {
            item {
                NovaCard(
                    elevated = true,
                    borderColor = novaColors.cyan.copy(alpha = 0.45f),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeProfile.profileName,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${activeProfile.gameName} · ${activeProfile.controls.size} controls · ${activeProfile.displayReference.orientation}",
                                style = MaterialTheme.typography.bodySmall,
                                color = novaColors.textSecondary,
                            )
                        }
                        Button(
                            onClick = { onOpenMapper(activeProfile) },
                            modifier = Modifier.testTag("dashboard_edit_active_profile"),
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.navMapper)
                        }
                    }
                }
            }

            if (recentProfiles.size > 1) {
                item {
                    NovaSectionHeader(title = strings.recentProfiles)
                }
                items(recentProfiles.take(4), key = { it.profileId }) { profile ->
                    NovaCard(
                        modifier = Modifier
                            .clickable { onOpenMapper(profile) }
                            .testTag("recent_profile_${profile.profileId}"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(profile.profileName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${profile.gameName} · ${profile.controls.size} bindings",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = novaColors.textSecondary,
                                )
                            }
                            Text(
                                text = "v${profile.schemaVersion}",
                                style = NovaMonoSmall,
                                color = novaColors.cyan,
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun NovaHeroHeader(
    brandTitle: String,
    subtitle: String,
    activeBackendName: String,
    activeBackendState: CapabilityState,
    toolbarRunning: Boolean,
    onRefresh: () -> Unit,
) {
    val novaColors = LocalNovaColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, novaColors.cyan.copy(alpha = 0.35f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            novaColors.cyan.copy(alpha = 0.14f),
                            novaColors.purple.copy(alpha = 0.12f),
                            Color.Transparent,
                        ),
                    ),
                ),
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val step = 28.dp.toPx()
                var x = 0f
                while (x < size.width) {
                    drawLine(
                        color = novaColors.border.copy(alpha = 0.25f),
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 1f,
                    )
                    x += step
                }
            }
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = brandTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "$subtitle · v1.0.0",
                            style = MaterialTheme.typography.bodySmall,
                            color = novaColors.textSecondary,
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("dashboard_refresh_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh live system status",
                            tint = novaColors.cyan,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ACTIVE BACKEND",
                            style = NovaMonoSmall,
                            color = novaColors.textSecondary,
                        )
                        Text(
                            text = activeBackendName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    CapabilityBadge(state = activeBackendState)
                }
                if (toolbarRunning) {
                    Text(
                        text = "Floating Toolbar overlay is active",
                        style = NovaMonoSmall,
                        color = novaColors.success,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusMetricTile(
    title: String,
    status: SystemStatus,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val novaColors = LocalNovaColors.current
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, novaColors.border),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(novaColors.surfaceElevated),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = novaColors.cyan,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            StatusPill(status = status)
        }
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .height(54.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
