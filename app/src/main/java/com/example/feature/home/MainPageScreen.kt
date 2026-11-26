package com.example.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.core.datastore.ActivationMode
import com.example.core.designsystem.LocalNovaStrings
import com.example.core.device.SystemChecksSnapshot
import com.example.core.model.GameInfo
import com.example.core.model.KeymapProfile
import com.example.input.InputEngineSnapshot
import com.example.ui.theme.LocalNovaColors

@Composable
fun MainPageScreen(
    snapshot: InputEngineSnapshot,
    systemChecks: SystemChecksSnapshot,
    selectedActivationMode: ActivationMode,
    myGames: List<GameInfo>,
    activeProfile: KeymapProfile?,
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

    val isBackendReady = snapshot.accessibilityBound ||
        snapshot.shizukuInfo?.isBinderAlive == true

    val activationBannerText = when {
        snapshot.accessibilityBound ->
            "Accessibility Gesture Service running (${selectedActivationMode.label} mode)"
        snapshot.shizukuInfo?.isBinderAlive == true ->
            "Shizuku binder reachable — permission check required"
        else ->
            "Not activated. Select an activation mode (${selectedActivationMode.label}) to configure input."
    }

    val permissionsBannerText = if (systemChecks.allRequiredPermissionsGranted) {
        "Required Permissions Granted"
    } else {
        "Required Permissions Needed"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("dashboard_screen"),
    ) {
        // Simple centered top app header (Screenshot 6)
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

        // Banner 1: Activation Status Banner + "Activate" pill button
        StatusActionBanner(
            text = activationBannerText,
            buttonText = if (isBackendReady) "Active" else "Activate",
            buttonColor = if (isBackendReady) novaColors.success else MaterialTheme.colorScheme.primary,
            onActionClick = { showActivationPrompt = true },
            buttonTestTag = "home_activate_button",
            modifier = Modifier.padding(horizontal = 16.dp),
        )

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

        Spacer(modifier = Modifier.height(20.dp))

        // "My Games: (+)" header (Screenshot 6)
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

        Spacer(modifier = Modifier.height(12.dp))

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
                    modifier = Modifier.padding(top = 48.dp),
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
                        text = "Tap the + button next to My Games to add your installed games and launch them with your custom keymap.",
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

    // Activation Method Prompt Dialog (Screenshot 1)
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

    // Clean Game Action Dialog when tapping a game tile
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
                            "${game.profileCount} saved keymap profile(s)"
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

/**
 * Exact clean centered Prompt dialog matching Screenshot 1.
 */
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
                        text = "Prompt",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Please select the activation method. If you want to change it later, you can do so in More → Activation Mode.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = novaColors.textSecondary,
                        textAlign = TextAlign.Center,
                    )
                }

                val options = listOf(
                    ActivationMode.SHIZUKU to "Shizuku",
                    ActivationMode.ANOTHER_PHONE to "By another phone",
                    ActivationMode.WIRELESS to "Wireless activation",
                    ActivationMode.WIRED_PC to "Wired/Computer activation",
                    ActivationMode.ROOT to "Root activation",
                    ActivationMode.ACCESSIBILITY to "Accessibility Gesture Service",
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
