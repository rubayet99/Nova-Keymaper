package com.example.feature.games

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.NovaBadge
import com.example.core.designsystem.NovaCard
import com.example.core.designsystem.NovaEmptyState
import com.example.core.designsystem.NovaSectionHeader
import com.example.core.designsystem.NovaWarningBanner
import com.example.core.model.GameInfo
import com.example.core.model.KeymapProfile
import com.example.feature.GameSortMode
import com.example.feature.GamesUiState
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.NovaMonoSmall

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GamesScreen(
    uiState: GamesUiState,
    allProfiles: List<KeymapProfile>,
    onSearchChange: (String) -> Unit,
    onGamesOnlyChange: (Boolean) -> Unit,
    onSortChange: (GameSortMode) -> Unit,
    onRefresh: () -> Unit,
    onAddManualPackage: (String) -> Unit,
    onClearManualMsg: () -> Unit,
    onLaunchGame: (String) -> Unit,
    onCreateProfile: (profileName: String, gameName: String, packageName: String) -> Unit,
    onSelectAndEditProfile: (KeymapProfile) -> Unit,
    onDuplicateProfile: (KeymapProfile) -> Unit,
    onRenameProfile: (String, String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val novaColors = LocalNovaColors.current
    var showAddPackageDialog by remember { mutableStateOf(false) }
    var selectedGameForProfiles by remember { mutableStateOf<GameInfo?>(null) }
    var profileToDelete by remember { mutableStateOf<KeymapProfile?>(null) }
    var profileToRename by remember { mutableStateOf<KeymapProfile?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("games_screen"),
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        NovaSectionHeader(
            title = "Game Library",
            subtitle = "Launchable apps discovered via targeted PackageManager queries",
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { showAddPackageDialog = true },
                        modifier = Modifier.testTag("games_add_package_button"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "Add installed package manually", tint = novaColors.cyan)
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("games_refresh_button"),
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh installed apps", tint = novaColors.cyan)
                    }
                }
            },
        )
        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("games_search_input"),
            placeholder = { Text("Search installed games or package ID...") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
        )

        Spacer(modifier = Modifier.height(8.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            item {
                FilterChip(
                    selected = uiState.gamesOnly,
                    onClick = { onGamesOnlyChange(!uiState.gamesOnly) },
                    label = { Text("Games Category Only") },
                    modifier = Modifier.testTag("games_filter_category_chip"),
                )
            }
            items(GameSortMode.entries) { mode ->
                FilterChip(
                    selected = uiState.sortMode == mode,
                    onClick = { onSortChange(mode) },
                    label = { Text(mode.label) },
                )
            }
        }

        if (uiState.manualLookupMessage != null) {
            Spacer(modifier = Modifier.height(8.dp))
            NovaWarningBanner(
                title = "Package Verification",
                message = uiState.manualLookupMessage,
                isInfo = true,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (uiState.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = novaColors.cyan)
            }
        } else if (uiState.apps.isEmpty()) {
            NovaEmptyState(
                icon = Icons.Outlined.SportsEsports,
                title = "No Matching Launchable Apps",
                message = if (uiState.gamesOnly) {
                    "No apps declared Android's CATEGORY_GAME flag on this device. Disable 'Games Category Only' to view all launchable apps."
                } else {
                    "No launchable apps matched your query. Tap Refresh or add an installed package manually."
                },
                action = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (uiState.gamesOnly) {
                            Button(onClick = { onGamesOnlyChange(false) }) {
                                Text("Show All Apps")
                            }
                        }
                        OutlinedButton(onClick = onRefresh) {
                            Text("Refresh")
                        }
                    }
                },
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(uiState.apps, key = { it.packageName }) { app ->
                    GameRowCard(
                        app = app,
                        onLaunch = { onLaunchGame(app.packageName) },
                        onManageProfiles = { selectedGameForProfiles = app },
                    )
                }
            }
        }
    }

    if (showAddPackageDialog) {
        var pkgInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = {
                showAddPackageDialog = false
                onClearManualMsg()
            },
            title = { Text("Add Installed Package") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter an exact Android package name. Nova Keymapper verifies the app is installed and launchable before adding it.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = pkgInput,
                        onValueChange = { pkgInput = it },
                        label = { Text("Package Name (e.g. com.studio.game)") },
                        singleLine = true,
                        modifier = Modifier.testTag("manual_package_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddManualPackage(pkgInput)
                        showAddPackageDialog = false
                    },
                    enabled = pkgInput.isNotBlank(),
                ) {
                    Text("Verify & Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddPackageDialog = false }) { Text("Cancel") }
            },
        )
    }

    selectedGameForProfiles?.let { game ->
        val gameProfiles = allProfiles.filter { it.gamePackageName == game.packageName }
        var newProfileName by remember(game.packageName) { mutableStateOf("${game.name} Layout") }

        ModalBottomSheet(
            onDismissRequest = { selectedGameForProfiles = null },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(text = game.name, style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = game.packageName,
                    style = NovaMonoSmall,
                    color = novaColors.textSecondary,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = newProfileName,
                        onValueChange = { newProfileName = it },
                        label = { Text("New Profile Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            onCreateProfile(newProfileName, game.name, game.packageName)
                            newProfileName = "${game.name} Layout ${gameProfiles.size + 2}"
                        },
                        modifier = Modifier.testTag("game_sheet_create_profile"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Create")
                    }
                }

                if (gameProfiles.isEmpty()) {
                    Text(
                        text = "No profiles linked to this app yet. Create one above to open the visual Mapping Editor.",
                        style = MaterialTheme.typography.bodySmall,
                        color = novaColors.textSecondary,
                    )
                } else {
                    gameProfiles.forEach { prof ->
                        NovaCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(prof.profileName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${prof.controls.size} controls · Updated ${prof.updatedAt.take(10)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = novaColors.textSecondary,
                                    )
                                }
                                Row {
                                    IconButton(onClick = {
                                        selectedGameForProfiles = null
                                        onSelectAndEditProfile(prof)
                                    }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit in Mapper", tint = novaColors.cyan)
                                    }
                                    IconButton(onClick = { onDuplicateProfile(prof) }) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Duplicate profile")
                                    }
                                    IconButton(onClick = { profileToRename = prof }) {
                                        Icon(Icons.Outlined.SportsEsports, contentDescription = "Rename profile")
                                    }
                                    IconButton(onClick = { profileToDelete = prof }) {
                                        Icon(Icons.Outlined.Delete, contentDescription = "Delete profile", tint = novaColors.error)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    profileToRename?.let { target ->
        var text by remember(target.profileId) { mutableStateOf(target.profileName) }
        AlertDialog(
            onDismissRequest = { profileToRename = null },
            title = { Text("Rename Profile") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    label = { Text("Profile Name") },
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenameProfile(target.profileId, text)
                    profileToRename = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { profileToRename = null }) { Text("Cancel") }
            },
        )
    }

    profileToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { profileToDelete = null },
            title = { Text("Delete Profile?") },
            text = { Text("Delete '${target.profileName}'? A last-backup copy is kept locally in app storage.") },
            confirmButton = {
                Button(onClick = {
                    onDeleteProfile(target.profileId)
                    profileToDelete = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { profileToDelete = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun GameRowCard(
    app: GameInfo,
    onLaunch: () -> Unit,
    onManageProfiles: () -> Unit,
) {
    val novaColors = LocalNovaColors.current
    NovaCard(
        modifier = Modifier
            .clickable(onClick = onManageProfiles)
            .testTag("game_card_${app.packageName}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (app.isGameCategory) novaColors.purple.copy(alpha = 0.22f)
                        else novaColors.surfaceElevated,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = app.name.take(2).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (app.isGameCategory) novaColors.purple else novaColors.cyan,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = app.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (app.isGameCategory) {
                        NovaBadge(text = "GAME", tint = novaColors.purple)
                    }
                }
                Text(
                    text = app.packageName,
                    style = NovaMonoSmall,
                    color = novaColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (app.profileCount > 0) {
                        "${app.profileCount} profile(s) · Last edited ${app.lastEditedAt?.take(10) ?: "—"}"
                    } else {
                        "No profiles configured"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (app.profileCount > 0) novaColors.cyan else novaColors.textSecondary,
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = novaColors.cyan.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, novaColors.cyan.copy(alpha = 0.4f)),
            ) {
                IconButton(
                    onClick = onLaunch,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PlayArrow,
                        contentDescription = "Launch ${app.name}",
                        tint = novaColors.cyan,
                    )
                }
            }
        }
    }
}
