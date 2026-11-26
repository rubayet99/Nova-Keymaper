package com.example.feature.devices

import android.view.InputDevice
import android.view.KeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.NovaBadge
import com.example.core.designsystem.NovaCard
import com.example.core.designsystem.NovaEmptyState
import com.example.core.designsystem.NovaWarningBanner
import com.example.core.model.InputDeviceInfo
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.NovaMonoSmall

private val GamepadButtonMap = listOf(
    KeyEvent.KEYCODE_BUTTON_A to "A",
    KeyEvent.KEYCODE_BUTTON_B to "B",
    KeyEvent.KEYCODE_BUTTON_X to "X",
    KeyEvent.KEYCODE_BUTTON_Y to "Y",
    KeyEvent.KEYCODE_BUTTON_L1 to "L1",
    KeyEvent.KEYCODE_BUTTON_R1 to "R1",
    KeyEvent.KEYCODE_BUTTON_L2 to "L2",
    KeyEvent.KEYCODE_BUTTON_R2 to "R2",
    KeyEvent.KEYCODE_DPAD_UP to "▲",
    KeyEvent.KEYCODE_DPAD_DOWN to "▼",
    KeyEvent.KEYCODE_DPAD_LEFT to "◀",
    KeyEvent.KEYCODE_DPAD_RIGHT to "▶",
    KeyEvent.KEYCODE_BUTTON_START to "START",
    KeyEvent.KEYCODE_BUTTON_SELECT to "SELECT",
    KeyEvent.KEYCODE_BUTTON_THUMBL to "L3",
    KeyEvent.KEYCODE_BUTTON_THUMBR to "R3",
)

/**
 * Focused-window real Android Gamepad / Controller tester.
 * Enumerates connected SOURCE_GAMEPAD / SOURCE_JOYSTICK hardware devices and captures
 * live button presses inside this focused screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GamepadTestScreen(
    allDevices: List<InputDeviceInfo>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val novaColors = LocalNovaColors.current
    val controllers = remember(allDevices) {
        allDevices.filter { dev ->
            dev.sourceFlags.any { it == "GAMEPAD" || it == "JOYSTICK" }
        }
    }

    var pressedButtons by remember { mutableStateOf(emptySet<Int>()) }
    var eventLog by remember { mutableStateOf(emptyList<String>()) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                val native = keyEvent.nativeKeyEvent
                val isGamepadSource = (native.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                    (native.source and InputDevice.SOURCE_DPAD) == InputDevice.SOURCE_DPAD ||
                    KeyEvent.isGamepadButton(native.keyCode) ||
                    native.keyCode in listOf(
                        KeyEvent.KEYCODE_DPAD_UP,
                        KeyEvent.KEYCODE_DPAD_DOWN,
                        KeyEvent.KEYCODE_DPAD_LEFT,
                        KeyEvent.KEYCODE_DPAD_RIGHT,
                    )
                if (isGamepadSource) {
                    val label = KeyEvent.keyCodeToString(native.keyCode).removePrefix("KEYCODE_")
                    if (native.action == KeyEvent.ACTION_DOWN) {
                        pressedButtons = pressedButtons + native.keyCode
                        eventLog = (listOf("DOWN · $label (code ${native.keyCode})") + eventLog).take(25)
                    } else if (native.action == KeyEvent.ACTION_UP) {
                        pressedButtons = pressedButtons - native.keyCode
                        eventLog = (listOf("UP   · $label (code ${native.keyCode})") + eventLog).take(25)
                    }
                    true
                } else {
                    false
                }
            }
            .testTag("gamepad_test_screen"),
    ) {
        Surface(modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("gamepad_test_back")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = "Gamepad & Controller Test",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                    TextButton(onClick = {
                        pressedButtons = emptySet()
                        eventLog = emptyList()
                    }) {
                        Text("Clear")
                    }
                }
                HorizontalDivider(color = novaColors.border, thickness = 1.dp)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                NovaWarningBanner(
                    title = "Focused Controller Observation",
                    message = "Connect any Bluetooth or USB OTG controller (Xbox, PlayStation, Switch Pro, HID Gamepad) and press buttons to verify real Android KeyEvent recognition.",
                    isInfo = true,
                )
            }

            // Connected Controllers List
            item {
                if (controllers.isEmpty()) {
                    NovaEmptyState(
                        icon = Icons.Outlined.SportsEsports,
                        title = "No Gamepad Detected",
                        message = "Pair a Bluetooth controller or plug in a USB-C gamepad. You can still test D-Pad or Gamepad keys here once connected.",
                    )
                } else {
                    NovaCard(elevated = true) {
                        Text("Connected Controllers (${controllers.size})", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        controllers.forEach { dev ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dev.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "VID 0x${dev.vendorId.toString(16)} · PID 0x${dev.productId.toString(16)}",
                                        style = NovaMonoSmall,
                                        color = novaColors.textSecondary,
                                    )
                                }
                                NovaBadge(text = "CONNECTED", tint = novaColors.success)
                            }
                        }
                    }
                }
            }

            // Interactive Button State Matrix
            item {
                NovaCard {
                    Text("Live Button Matrix", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GamepadButtonMap.forEach { (code, label) ->
                            val isPressed = code in pressedButtons
                            Surface(
                                shape = if (label.length <= 2) CircleShape else RoundedCornerShape(10.dp),
                                color = if (isPressed) MaterialTheme.colorScheme.primary else novaColors.surfaceElevated,
                                border = BorderStroke(
                                    width = if (isPressed) 2.dp else 1.dp,
                                    color = if (isPressed) MaterialTheme.colorScheme.primary else novaColors.border,
                                ),
                                modifier = Modifier.size(width = if (label.length <= 2) 48.dp else 72.dp, height = 48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (isPressed) Color.White else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Recent Events Log
            item {
                Text("Recent Controller Events (${eventLog.size})", style = MaterialTheme.typography.titleSmall)
            }
            if (eventLog.isEmpty()) {
                item {
                    Text(
                        text = "Waiting for controller button press…",
                        style = NovaMonoSmall,
                        color = novaColors.textSecondary,
                    )
                }
            } else {
                items(eventLog) { entry ->
                    Text(text = entry, style = NovaMonoSmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}
