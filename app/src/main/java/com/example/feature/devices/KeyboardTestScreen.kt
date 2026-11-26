package com.example.feature.devices

import android.view.InputDevice
import android.view.KeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ClearAll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.NovaBadge
import com.example.core.designsystem.NovaCard
import com.example.core.designsystem.NovaWarningBanner
import com.example.core.model.InputDeviceInfo
import com.example.core.model.ObservedKeyEvent
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.NovaMonoMedium
import com.example.ui.theme.NovaMonoSmall

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun KeyboardTestScreen(
    connectedKeyboards: List<InputDeviceInfo>,
    observedEvents: List<ObservedKeyEvent>,
    pressedKeyCodes: Set<Int>,
    onObserveKey: (ObservedKeyEvent) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val novaColors = LocalNovaColors.current
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val quickPreviewKeys = listOf(
        KeyEvent.KEYCODE_W to "W",
        KeyEvent.KEYCODE_A to "A",
        KeyEvent.KEYCODE_S to "S",
        KeyEvent.KEYCODE_D to "D",
        KeyEvent.KEYCODE_SPACE to "SPACE",
        KeyEvent.KEYCODE_SHIFT_LEFT to "SHIFT",
        KeyEvent.KEYCODE_CTRL_LEFT to "CTRL",
        KeyEvent.KEYCODE_E to "E",
        KeyEvent.KEYCODE_R to "R",
        KeyEvent.KEYCODE_F to "F",
        KeyEvent.KEYCODE_Q to "Q",
        KeyEvent.KEYCODE_1 to "1",
        KeyEvent.KEYCODE_2 to "2",
        KeyEvent.KEYCODE_3 to "3",
        KeyEvent.KEYCODE_ESCAPE to "ESC",
    )

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("keyboard_test_screen"),
        topBar = {
            TopAppBar(
                title = { Text("Keyboard Test (Focused)") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("keyboard_test_back")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onClear, modifier = Modifier.testTag("keyboard_test_clear")) {
                        Icon(Icons.Outlined.ClearAll, contentDescription = "Clear key log")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .focusRequester(focusRequester)
                .focusable()
                .onPreviewKeyEvent { keyEvent ->
                    val native = keyEvent.nativeKeyEvent
                    if (native.action == KeyEvent.ACTION_DOWN || native.action == KeyEvent.ACTION_UP) {
                        val devName = runCatching { InputDevice.getDevice(native.deviceId)?.name }
                            .getOrNull() ?: "Unknown (#${native.deviceId})"
                        val charVal = native.unicodeChar.takeIf { it > 31 }?.toChar()?.toString() ?: "—"
                        onObserveKey(
                            ObservedKeyEvent(
                                timestampMs = native.eventTime,
                                action = if (native.action == KeyEvent.ACTION_DOWN) "DOWN" else "UP",
                                keyCode = native.keyCode,
                                keyName = KeyEvent.keyCodeToString(native.keyCode),
                                scanCode = native.scanCode,
                                unicodeChar = charVal,
                                repeatCount = native.repeatCount,
                                deviceName = devName,
                                runtimeDeviceId = native.deviceId,
                            ),
                        )
                        true
                    } else {
                        false
                    }
                },
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                NovaWarningBanner(
                    title = "Focused-Window Detection Only",
                    message = "Android routes hardware keyboard events to the currently focused window. Events shown here are strictly those delivered to Nova Keymapper while this screen is active — not global interception from other apps.",
                    isInfo = true,
                )
            }

            item {
                NovaCard {
                    Text(
                        text = "Detected Hardware Keyboards (${connectedKeyboards.size})",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    if (connectedKeyboards.isEmpty()) {
                        Text(
                            text = "No external physical keyboard detected by InputManager. Connect a USB OTG or Bluetooth HID keyboard to test real keycodes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = novaColors.textSecondary,
                        )
                    } else {
                        connectedKeyboards.forEach { kb ->
                            Text(
                                text = "• ${kb.name} (Runtime ID ${kb.runtimeDeviceId})",
                                style = NovaMonoSmall,
                                color = novaColors.cyan,
                            )
                        }
                    }
                }
            }

            // Live Key Matrix Highlight
            item {
                NovaCard(
                    elevated = true,
                    modifier = Modifier.clickable { runCatching { focusRequester.requestFocus() } },
                ) {
                    Text("Live Gaming Key Matrix (Tap to ensure focus)", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        quickPreviewKeys.forEach { (code, label) ->
                            val isDown = code in pressedKeyCodes
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isDown) novaColors.cyan.copy(alpha = 0.25f) else MaterialTheme.colorScheme.background,
                                border = BorderStroke(
                                    width = if (isDown) 2.dp else 1.dp,
                                    color = if (isDown) novaColors.cyan else novaColors.border,
                                ),
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        style = NovaMonoMedium,
                                        color = if (isDown) novaColors.cyan else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Observed Key Event Stream (${observedEvents.size})",
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            if (observedEvents.isEmpty()) {
                item {
                    NovaCard {
                        Text(
                            text = "Waiting for real hardware key presses... No synthetic or fake events are generated.",
                            style = MaterialTheme.typography.bodySmall,
                            color = novaColors.textSecondary,
                        )
                    }
                }
            } else {
                items(observedEvents) { evt ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, novaColors.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(evt.keyName, style = NovaMonoMedium, color = novaColors.cyan)
                                Text(
                                    text = "code=${evt.keyCode} scan=${evt.scanCode} repeat=${evt.repeatCount} · ${evt.deviceName}",
                                    style = NovaMonoSmall,
                                    color = novaColors.textSecondary,
                                )
                            }
                            NovaBadge(
                                text = evt.action,
                                tint = if (evt.action == "DOWN") novaColors.success else novaColors.purple,
                            )
                        }
                    }
                }
            }
        }
    }
}
