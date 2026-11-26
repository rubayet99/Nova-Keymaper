package com.example.feature.mapper

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.KeymapProfile

/**
 * Dark Tech Blue Keymap Configs Manager Modal:
 * - Split sidebar: "Official Keymaps" | "My Keymaps"
 * - Lists saved presets showing Preset Name, Component Count, Modify Date, and active green/cyan checkmark
 * - Bottom action bar: Create | Import | Close
 */
@Composable
fun ConfigsDrawerPanel(
    officialKeymaps: List<KeymapProfile>,
    myKeymaps: List<KeymapProfile>,
    activeProfileId: String?,
    onSelectOfficial: (KeymapProfile) -> Unit,
    onSelectMyKeymap: (KeymapProfile) -> Unit,
    onDeleteMyKeymap: (KeymapProfile) -> Unit,
    onExportMyKeymap: (KeymapProfile) -> Unit,
    onCreateNew: () -> Unit,
    onImportJson: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(1) } // Default to My Keymaps (or Official if empty)
    val effectiveTab = if (selectedTab == 1 && myKeymaps.isEmpty()) 0 else selectedTab

    val headerBlue = Color(0xFF1545B5)
    val panelDarkBlue = Color(0xF00B1732)
    val sidebarBlue = Color(0xF511285C)
    val techCyan = Color(0xFF00D2FF)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .padding(14.dp)
            .testTag("configs_drawer_panel"),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(18.dp),
            color = panelDarkBlue,
            border = BorderStroke(1.5.dp, techCyan.copy(alpha = 0.55f)),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(headerBlue)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Keymap Configs",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                    Text(
                        text = "${myKeymaps.size} saved · ${officialKeymaps.size} official",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }

                // Split sidebar + list content
                Row(modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier
                            .width(126.dp)
                            .fillMaxHeight()
                            .background(sidebarBlue),
                    ) {
                        ConfigsSidebarTab(
                            label = "My Keymaps",
                            selected = effectiveTab == 1,
                            onClick = { selectedTab = 1 },
                            testTag = "configs_tab_mine",
                        )
                        ConfigsSidebarTab(
                            label = "Official Keymaps",
                            selected = effectiveTab == 0,
                            onClick = { selectedTab = 0 },
                            testTag = "configs_tab_official",
                        )
                    }

                    val list = if (effectiveTab == 0) officialKeymaps else myKeymaps
                    if (list.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "No Custom Keymaps Yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                )
                                Text(
                                    text = "Tap Create below, Import a v1 JSON file, or choose an Official preset.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.78f),
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentPadding = PaddingValues(vertical = 4.dp),
                        ) {
                            items(list, key = { it.profileId }) { item ->
                                val isActive = item.profileId == activeProfileId
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (isActive) techCyan.copy(alpha = 0.16f) else Color.Transparent)
                                        .clickable {
                                            if (effectiveTab == 0) onSelectOfficial(item) else onSelectMyKeymap(item)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                        .testTag("config_row_${item.profileId}"),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            if (isActive) {
                                                Icon(
                                                    imageVector = Icons.Outlined.CheckCircle,
                                                    contentDescription = "Active keymap",
                                                    tint = Color(0xFF22E54B),
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = item.profileName,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Text(
                                                    text = "Components: ${item.controls.size} · ${item.updatedAt.take(16).replace('T', ' ')}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Color.White.copy(alpha = 0.78f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        if (effectiveTab == 1) {
                                            Row {
                                                IconButton(onClick = { onExportMyKeymap(item) }) {
                                                    Icon(
                                                        Icons.Outlined.FileUpload,
                                                        contentDescription = "Export JSON",
                                                        tint = techCyan,
                                                    )
                                                }
                                                IconButton(onClick = { onDeleteMyKeymap(item) }) {
                                                    Icon(
                                                        Icons.Outlined.Delete,
                                                        contentDescription = "Delete keymap",
                                                        tint = Color(0xFFFF8A80),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                            }
                        }
                    }
                }

                // Bottom action bar: Create | Import | Close
                HorizontalDivider(color = techCyan.copy(alpha = 0.35f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0E1D40))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = onCreateNew,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D64F2)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("configs_create_btn"),
                    ) {
                        Text("Create")
                    }
                    OutlinedButton(
                        onClick = onImportJson,
                        border = BorderStroke(1.dp, techCyan),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("configs_import_btn"),
                    ) {
                        Text("Import", color = techCyan)
                    }
                    OutlinedButton(
                        onClick = onDone,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("configs_done_btn"),
                    ) {
                        Text("Close", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfigsSidebarTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) Color(0xFF1D64F2) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 18.dp)
            .testTag(testTag),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (selected) Color.White else Color.White.copy(alpha = 0.78f),
        )
    }
}
