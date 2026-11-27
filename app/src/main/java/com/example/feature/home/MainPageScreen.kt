package com.example.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.adb.ActivationStage
import com.example.adb.DaemonActivationState
import com.example.core.datastore.ActivationMode
import com.example.core.designsystem.LocalNovaStrings
import com.example.core.device.SystemChecksSnapshot
import com.example.core.model.GameInfo
import com.example.core.model.KeymapProfile
import com.example.input.InputEngineSnapshot
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.NovaMonoSmall

@Composable
fun MainPageScreen(
    snapshot: InputEngineSnapshot,
    systemChecks: SystemChecksSnapshot,
    adbState: DaemonActivationState,
    selectedActivationMode: ActivationMode,
    myGames: List<GameInfo>,
    activeProfile: KeymapProfile?,
    onOneClickActivate: () -> Unit,
    onStopDaemon: () -> Unit,
    onSelectActivationMode: (ActivationMode) -> Unit,
    onOpenWirelessTool: () -> Unit,
    onOpenActivationCenter: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenAddGame: () -> Unit,
    onLaunchGame: (GameInfo) -> Unit,
    onEditGameKeymap: (GameInfo) -> Unit,
    onRemoveGame: (GameInfo) -> Unit,
    onOpenQuickEditor: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val novaColors = LocalNovaColors.current
    val strings = LocalNovaStrings.current
    var showActivationPrompt by remember { mutableStateOf(false) }
    var selectedGameOptions by remember { mutableStateOf<GameInfo?>(null) }

    val daemonAlive = adbState.daemonHealth.isAlive
    val isBusy = adbState.stage in setOf(
        ActivationStage.PAIRING_HANDSHAKE,
        ActivationStage.ENABLING_ADB_WIFI,
        ActivationStage.DISCOVERING_PORT,
        ActivationStage.AUTHENTICATING_RSA,
        ActivationStage.SPAWNING_DAEMON,
    )
    val isAnyBackendReady = daemonAlive || snapshot.accessibilityBound || snapshot.shizukuInfo?.isBinderAlive == true

    val permissionsBannerText = if (systemChecks.allRequiredPermissionsGranted) {
        "Overlay & System Permissions Ready"
    } else {
        "Required Permissions Needed (Overlay & Notifications)"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("dashboard_screen"),
    ) {
        // Centered top header
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = strings.brandTitle,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                HorizontalDivider(color = novaColors.border, thickness = 1.dp)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Hero 1-Click Auto-Activation Card (Standalone Wireless Debugging · NO Shizuku · NO Root)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("home_one_click_card"),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(
                1.dp,
                if (daemonAlive) novaColors.success.copy(alpha = 0.7f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
            ),
            color = Color.Transparent,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = if (daemonAlive) {
                                listOf(Color(0xFF0A241E), Color(0xFF0C1C2E))
                            } else {
                                listOf(Color(0xFF0D1E40), Color(0xFF081226))
                            },
                        ),
                    )
                    .padding(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = when {
                                    daemonAlive -> Icons.Outlined.CheckCircle
                                    adbState.isPaired -> Icons.Outlined.Bolt
                                    else -> Icons.Outlined.Wifi
                                },
                                contentDescription = null,
                                tint = if (daemonAlive) Color(0xFF00E676) else Color(0xFF00D2FF),
                                modifier = Modifier.size(22.dp),
                            )
                            Column {
                                Text(
                                    text = when {
                                        daemonAlive -> "UID ${adbState.daemonHealth.uid} Daemon Active"
                                        adbState.isPaired -> "1-Click Wireless Activation Ready"
                                        else -> "Standalone Wireless Activation"
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                )
                                Text(
                                    text = adbState.statusMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xCCBFD8FF),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Button(
                            onClick = {
                                when {
                                    daemonAlive -> onStopDaemon()
                                    adbState.isPaired -> onOneClickActivate()
                                    else -> onOpenWirelessTool()
                                }
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = when {
                                    daemonAlive -> novaColors.success
                                    adbState.isPaired -> Color(0xFF1D64F2)
                                    else -> MaterialTheme.colorScheme.primary
                                },
                                contentColor = Color.White,
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("home_activate_button"),
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Activating", style = MaterialTheme.typography.labelLarge)
                            } else {
                                Text(
                                    text = when {
                                        daemonAlive -> "Active"
                                        adbState.isPaired -> "Activate"
                                        else -> "Pair Now"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }

                    // Status pills row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Key,
                                contentDescription = null,
                                tint = if (adbState.isPaired) Color(0xFF69F0AE) else Color(0xFF90A4AE),
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (adbState.isPaired) {
                                    "RSA Paired · ${if (adbState.hasWriteSecureSettings) "Auto Wi-Fi ADB ✓" else "Standalone · Zero Shizuku"}"
                                } else {
                                    "Standalone Wireless · No Shizuku · No Root"
                                },
                                style = NovaMonoSmall,
                                color = Color(0xB3E2F1FF),
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = onOpenWirelessTool,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("home_open_pairing_helper"),
                            ) {
                                Text(
                                    text = if (adbState.isPaired) "Pairing" else "1-Time Pair",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF00D2FF),
                                )
                            }
                            TextButton(
                                onClick = { showActivationPrompt = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("home_other_modes_button"),
                            ) {
                                Icon(
                                    Icons.Outlined.Tune,
                                    contentDescription = "Activation modes",
                                    tint = Color(0xCCBFD8FF),
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = isAnyBackendReady && !daemonAlive) {
                        Text(
                            text = "Fallback backend active: ${snapshot.activeBackendName}",
                            style = NovaMonoSmall,
                            color = Color(0xFF80D8FF),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Banner 2: Required Permissions Banner + "Grant" pill button
        StatusActionBanner(
            text = permissionsBannerText,
            buttonText = if (systemChecks.allRequiredPermissionsGranted) "Manage" else "Grant",
            buttonColor = if (systemChecks.allRequiredPermissionsGranted) novaColors.success else MaterialTheme.colorScheme.primary,
            onActionClick = onOpenPermissions,
            buttonTestTag = "home_grant_permissions_button",
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        Spacer(modifier = Modifier.height(18.dp))

        // "My Games: (+)" header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "My Games:",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Surface(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenAddGame)
                        .testTag("home_add_game_button"),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Add game",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            TextButton(
                onClick = onOpenQuickEditor,
                modifier = Modifier.testTag("home_open_editor_quick"),
            ) {
                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(activeProfile?.profileName?.take(14) ?: "HUD Editor")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // My Games Grid
        if (myGames.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier = Modifier.padding(top = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(novaColors.bannerBackground),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SportsEsports,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    Text(
                        text = "No Games Added Yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Add your installed games to launch them with automatic 1-click activation, floating HUD overlay, and per-game JSON keymaps.",
                        style = MaterialTheme.typography.bodySmall,
                        color = novaColors.textSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Button(
                        onClick = onOpenAddGame,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("home_empty_add_game_cta"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Game")
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 104.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(myGames, key = { it.packageName }) { game ->
                    MyGameTile(
                        game = game,
                        onClick = { selectedGameOptions = game },
                    )
                }
            }
        }
    }

    if (showActivationPrompt) {
        ActivationModePromptDialog(
            onDismiss = { showActivationPrompt = false },
            onSelectMode = { mode ->
                showActivationPrompt = false
                onSelectActivationMode(mode)
                when (mode) {
                    ActivationMode.WIRELESS -> onOpenWirelessTool()
                    else -> onOpenActivationCenter()
                }
            },
        )
    }

    selectedGameOptions?.let { game ->
        AlertDialog(
            onDismissRequest = { selectedGameOptions = null },
            title = { Text(game.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = game.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = novaColors.textSecondary,
                    )
                    Text(
                        text = if (game.profileCount > 0) {
                            "${game.profileCount} saved keymap profile(s) · Auto-loads on Play"
                        } else {
                            "No custom keymap yet — uses active layout or Official Keymap."
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            selectedGameOptions = null
                            onEditGameKeymap(game)
                        },
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Keymap")
                    }
                    Button(
                        onClick = {
                            selectedGameOptions = null
                            onLaunchGame(game)
                        },
                    ) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Play")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        selectedGameOptions = null
                        onRemoveGame(game)
                    },
                ) {
                    Text("Remove", color = novaColors.error)
                }
            },
        )
    }
}

@Composable
private fun StatusActionBanner(
    text: String,
    buttonText: String,
    buttonColor: Color,
    onActionClick: () -> Unit,
    buttonTestTag: String,
    modifier: Modifier = Modifier,
) {
    val novaColors = LocalNovaColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = novaColors.bannerBackground,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Button(
                onClick = onActionClick,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = buttonColor,
                    contentColor = Color.White,
                ),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                modifier = Modifier.testTag(buttonTestTag),
            ) {
                Text(buttonText, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun MyGameTile(
    game: GameInfo,
    onClick: () -> Unit,
) {
    val novaColors = LocalNovaColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("my_game_tile_${game.packageName}"),
        shape = RoundedCornerShape(14.dp),
        color = novaColors.surfaceElevated,
        border = BorderStroke(1.dp, novaColors.border),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppIconImage(
                packageName = game.packageName,
                fallbackLabel = game.name,
                size = 54.dp,
            )
            Text(
                text = game.name,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun ActivationModePromptDialog(
    onDismiss: () -> Unit,
    onSelectMode: (ActivationMode) -> Unit,
) {
    val novaColors = LocalNovaColors.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("activation_mode_prompt_dialog"),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Activation Method",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Standalone Wireless Debugging activates directly on-device with 1-Click after one-time pairing — Shizuku is NOT needed.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = novaColors.textSecondary,
                        textAlign = TextAlign.Center,
                    )
                }

                val options = listOf(
                    ActivationMode.WIRELESS to "Wireless Debugging (1-Click · Recommended)",
                    ActivationMode.WIRED_PC to "Wired / Computer ADB",
                    ActivationMode.ACCESSIBILITY to "Accessibility Fallback (Basic Gestures)",
                    ActivationMode.ROOT to "Root Activation (Optional)",
                )

                options.forEach { (mode, label) ->
                    HorizontalDivider(color = novaColors.border, thickness = 0.8.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectMode(mode) }
                            .padding(vertical = 15.dp)
                            .testTag("activation_option_${mode.name.lowercase()}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                HorizontalDivider(color = novaColors.border, thickness = 0.8.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 15.dp)
                        .testTag("activation_option_cancel"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.titleMedium,
                        color = novaColors.textSecondary,
                    )
                }
            }
        }
    }
}

@Composable
fun AppIconImage(
    packageName: String,
    fallbackLabel: String,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val novaColors = LocalNovaColors.current
    val iconBitmap: ImageBitmap? = remember(packageName) {
        runCatching {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            drawableToBitmap(drawable, 128).asImageBitmap()
        }.getOrNull()
    }

    if (iconBitmap != null) {
        Image(
            bitmap = iconBitmap,
            contentDescription = "$fallbackLabel icon",
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(12.dp)),
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(12.dp))
                .background(novaColors.bannerBackground),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = fallbackLabel.take(2).uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
        return drawable.bitmap
    }
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bmp
}
