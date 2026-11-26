package com.example.feature.devices

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Mouse
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.NovaBadge
import com.example.core.designsystem.NovaCard
import com.example.core.designsystem.NovaEmptyState
import com.example.core.designsystem.NovaSectionHeader
import com.example.core.designsystem.NovaWarningBanner
import com.example.core.model.InputDeviceInfo
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.NovaMonoSmall

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DevicesScreen(
    devices: List<InputDeviceInfo>,
    lastHotplugEvent: String,
    onRefresh: () -> Unit,
    onOpenKeyboardTest: () -> Unit,
    onOpenMouseTest: () -> Unit,
    onOpenGamepadTest: () -> Unit,
    onOpenCalibration: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val novaColors = LocalNovaColors.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("devices_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            NovaSectionHeader(
                title = "Input Device Manager",
                subtitle = "Live Android InputManager & InputDevice enumeration",
                trailing = {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("devices_refresh_button"),
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh devices", tint = novaColors.cyan)
                    }
                },
            )
        }

        // Hardware Test Suite Launchers
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DeviceToolCard(
                    title = "Keyboard Test",
                    subtitle = "Focused key events",
                    icon = Icons.Outlined.Keyboard,
                    tint = novaColors.cyan,
                    onClick = onOpenKeyboardTest,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("devices_open_keyboard_test"),
                )
                DeviceToolCard(
                    title = "Mouse Test",
                    subtitle = "Pointer & scroll",
                    icon = Icons.Outlined.Mouse,
                    tint = novaColors.purple,
                    onClick = onOpenMouseTest,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("devices_open_mouse_test"),
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DeviceToolCard(
                    title = "Gamepad Test",
                    subtitle = "Controller keys",
                    icon = Icons.Outlined.SportsEsports,
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = onOpenGamepadTest,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("devices_open_gamepad_test"),
                )
                DeviceToolCard(
                    title = "Calibration",
                    subtitle = "Insets & scale",
                    icon = Icons.Outlined.Straighten,
                    tint = novaColors.success,
                    onClick = onOpenCalibration,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("devices_open_calibration"),
                )
            }
        }

        item {
            NovaWarningBanner(
                title = "Last Hotplug Event",
                message = "$lastHotplugEvent · Runtime device IDs are ephemeral and never persisted as permanent hardware identifiers.",
                isInfo = true,
            )
        }

        item {
            val extCount = devices.count { it.isExternal }
            NovaSectionHeader(
                title = "Detected Input Devices (${devices.size})",
                subtitle = "$extCount external hardware device(s), ${devices.size - extCount} built-in / virtual",
            )
        }

        if (devices.isEmpty()) {
            item {
                NovaEmptyState(
                    icon = Icons.Outlined.Devices,
                    title = "No Input Devices Reported",
                    message = "Connect a USB OTG or Bluetooth HID keyboard/mouse and tap Refresh.",
                )
            }
        } else {
            items(devices, key = { "${it.runtimeDeviceId}_${it.descriptorHash}" }) { dev ->
                NovaCard(elevated = dev.isExternal) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = dev.name,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        NovaBadge(
                            text = if (dev.isExternal) "EXTERNAL" else if (dev.isVirtual) "VIRTUAL" else "INTERNAL",
                            tint = if (dev.isExternal) novaColors.cyan else novaColors.textSecondary,
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Runtime ID: ${dev.runtimeDeviceId} · VID/PID: 0x${dev.vendorId.toString(16)}/0x${dev.productId.toString(16)} · Hash: ${dev.descriptorHash}",
                        style = NovaMonoSmall,
                        color = novaColors.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        dev.sourceFlags.forEach { flag ->
                            NovaBadge(text = flag, tint = novaColors.purple)
                        }
                        if (dev.hasScrollAxes) {
                            NovaBadge(text = "SCROLL_WHEEL", tint = novaColors.success)
                        }
                        if (dev.hasAlphaNumericKeyboard) {
                            NovaBadge(text = "ALPHA_KB", tint = novaColors.cyan)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceToolCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = tint.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = LocalNovaColors.current.textSecondary)
            }
        }
    }
}
