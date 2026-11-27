package com.example.feature.devices

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.NovaBadge
import com.example.core.designsystem.NovaCard
import com.example.core.designsystem.NovaWarningBanner
import com.example.core.model.InputDeviceInfo
import com.example.core.model.ObservedMouseEvent
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.NovaMonoMedium
import com.example.ui.theme.NovaMonoSmall
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MouseTestScreen(
    connectedMice: List<InputDeviceInfo>,
    observedEvents: List<ObservedMouseEvent>,
    sensX: Float,
    sensY: Float,
    smoothing: Float,
    onObserveMouse: (ObservedMouseEvent) -> Unit,
    onUpdateDefaults: (Float, Float, Float) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val novaColors = LocalNovaColors.current
    var cursorPos by remember { mutableStateOf(Offset.Zero) }
    var lastPos by remember { mutableStateOf(Offset.Zero) }
    var invertX by remember { mutableStateOf(false) }
    var invertY by remember { mutableStateOf(false) }
    var activeButtons by remember { mutableStateOf<Set<String>>(emptySet()) }
    var cumulativeScrollY by remember { mutableFloatStateOf(0f) }
    var currentHz by remember { mutableFloatStateOf(0f) }
    var peakHz by remember { mutableFloatStateOf(0f) }
    var avgIntervalMs by remember { mutableFloatStateOf(0f) }
    val recentTimestampsNs = remember { ArrayDeque<Long>() }
    var hzHistory by remember { mutableStateOf<List<Float>>(emptyList()) }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("mouse_test_screen"),
        topBar = {
            TopAppBar(
                title = { Text("Mouse & Polling Rate Test") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("mouse_test_back")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        cumulativeScrollY = 0f
                        currentHz = 0f
                        peakHz = 0f
                        avgIntervalMs = 0f
                        recentTimestampsNs.clear()
                        hzHistory = emptyList()
                        onClear()
                    }) {
                        Icon(Icons.Outlined.ClearAll, contentDescription = "Clear mouse events")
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
            item {
                NovaWarningBanner(
                    title = "Hardware Pointer & Polling Rate Diagnostic",
                    message = "Move your USB or Bluetooth mouse rapidly inside the test pad below to measure real-time polling rate (Hz), inter-event interval (ms), clicks, and scroll wheel deltas.",
                    isInfo = true,
                )
            }

            // Live Mouse Polling Rate Monitor Card
            item {
                NovaCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Polling Rate Monitor", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Avg Interval: ${String.format(Locale.US, "%.2f", avgIntervalMs)} ms · Peak: ${peakHz.toInt()} Hz",
                                style = NovaMonoSmall,
                                color = novaColors.textSecondary,
                            )
                        }
                        NovaBadge(
                            text = "${currentHz.toInt()} Hz",
                            tint = when {
                                currentHz >= 450f -> novaColors.success
                                currentHz >= 120f -> novaColors.cyan
                                else -> novaColors.warning
                            },
                        )
                    }
                    if (hzHistory.size >= 2) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                        ) {
                            val maxVal = (hzHistory.maxOrNull() ?: 125f).coerceAtLeast(125f)
                            val stepX = size.width / (hzHistory.size - 1).coerceAtLeast(1)
                            for (i in 1 until hzHistory.size) {
                                val x1 = (i - 1) * stepX
                                val y1 = size.height - (hzHistory[i - 1] / maxVal) * size.height
                                val x2 = i * stepX
                                val y2 = size.height - (hzHistory[i] / maxVal) * size.height
                                drawLine(
                                    color = novaColors.cyan,
                                    start = Offset(x1, y1),
                                    end = Offset(x2, y2),
                                    strokeWidth = 3f,
                                )
                            }
                        }
                    }
                }
            }

            item {
                NovaCard {
                    Text("Detected Mouse / Pointer Hardware (${connectedMice.size})", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    if (connectedMice.isEmpty()) {
                        Text(
                            text = "No external USB/Bluetooth mouse reported by InputManager. You can still verify pointer events inside the pad below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = novaColors.textSecondary,
                        )
                    } else {
                        connectedMice.forEach { m ->
                            Text(
                                text = "• ${m.name} (Scroll=${m.hasScrollAxes}, Relative=${m.hasRelativeMouse})",
                                style = NovaMonoSmall,
                                color = novaColors.cyan,
                            )
                        }
                    }
                }
            }

            // Live Interactive Mouse / Pointer Canvas
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .pointerInput(sensX, sensY, invertX, invertY) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull() ?: continue
                                    val nowNs = System.nanoTime()
                                    recentTimestampsNs.addLast(nowNs)
                                    while (recentTimestampsNs.size > 1 && nowNs - recentTimestampsNs.first() > 1_000_000_000L) {
                                        recentTimestampsNs.removeFirst()
                                    }
                                    if (recentTimestampsNs.size >= 2) {
                                        val spanSec = ((recentTimestampsNs.last() - recentTimestampsNs.first()) / 1_000_000_000.0)
                                            .coerceAtLeast(0.01)
                                        val measuredHz = ((recentTimestampsNs.size - 1) / spanSec).toFloat().coerceIn(0f, 8000f)
                                        currentHz = measuredHz
                                        if (measuredHz > peakHz) peakHz = measuredHz
                                        avgIntervalMs = if (measuredHz > 0.1f) 1000f / measuredHz else 0f
                                        hzHistory = (hzHistory + measuredHz).takeLast(40)
                                    }

                                    val pos = change.position
                                    val rawDx = (pos.x - lastPos.x) * sensX * if (invertX) -1f else 1f
                                    val rawDy = (pos.y - lastPos.y) * sensY * if (invertY) -1f else 1f
                                    lastPos = pos
                                    cursorPos = pos

                                    val buttons = buildSet {
                                        if (event.buttons.isPrimaryPressed) add("LEFT")
                                        if (event.buttons.isSecondaryPressed) add("RIGHT")
                                        if (event.buttons.isTertiaryPressed) add("MIDDLE")
                                    }
                                    activeButtons = buttons

                                    val scrollDelta = change.scrollDelta
                                    if (event.type == PointerEventType.Scroll) {
                                        cumulativeScrollY += scrollDelta.y
                                    }

                                    val evtLabel = when (event.type) {
                                        PointerEventType.Press -> "PRESS"
                                        PointerEventType.Release -> "RELEASE"
                                        PointerEventType.Scroll -> "SCROLL"
                                        PointerEventType.Move -> "MOVE"
                                        else -> event.type.toString()
                                    }
                                    onObserveMouse(
                                        ObservedMouseEvent(
                                            timestampMs = System.currentTimeMillis(),
                                            eventType = evtLabel,
                                            x = pos.x,
                                            y = pos.y,
                                            deltaX = rawDx,
                                            deltaY = rawDy,
                                            scrollX = scrollDelta.x,
                                            scrollY = scrollDelta.y,
                                            buttonsPressed = buttons,
                                            sourceSummary = change.type.toString(),
                                        ),
                                    )
                                }
                            }
                        }
                        .testTag("mouse_test_canvas"),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, novaColors.cyan.copy(alpha = 0.5f)),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawLine(
                                color = novaColors.border,
                                start = Offset(size.width / 2f, 0f),
                                end = Offset(size.width / 2f, size.height),
                                strokeWidth = 1f,
                            )
                            drawLine(
                                color = novaColors.border,
                                start = Offset(0f, size.height / 2f),
                                end = Offset(size.width, size.height / 2f),
                                strokeWidth = 1f,
                            )
                            if (cursorPos != Offset.Zero) {
                                drawLine(
                                    color = novaColors.cyan.copy(alpha = 0.45f),
                                    start = Offset(cursorPos.x, 0f),
                                    end = Offset(cursorPos.x, size.height),
                                    strokeWidth = 1.5f,
                                )
                                drawLine(
                                    color = novaColors.cyan.copy(alpha = 0.45f),
                                    start = Offset(0f, cursorPos.y),
                                    end = Offset(size.width, cursorPos.y),
                                    strokeWidth = 1.5f,
                                )
                                drawCircle(
                                    color = novaColors.cyan,
                                    radius = 12f,
                                    center = cursorPos,
                                )
                            }
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp),
                        ) {
                            Text(
                                text = "X=${cursorPos.x.toInt()} Y=${cursorPos.y.toInt()} · Scroll=${String.format(Locale.US, "%.1f", cumulativeScrollY)}",
                                style = NovaMonoSmall,
                                color = novaColors.cyan,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf("LEFT", "MIDDLE", "RIGHT").forEach { btn ->
                                NovaBadge(
                                    text = btn,
                                    tint = if (btn in activeButtons) novaColors.success else novaColors.textSecondary,
                                )
                            }
                        }
                    }
                }
            }

            // Sensitivity & Smoothing Controls
            item {
                NovaCard {
                    Text("Sensitivity & Inversion Preview", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Sensitivity X: ${String.format(Locale.US, "%.2f", sensX)}", style = MaterialTheme.typography.bodySmall)
                    Slider(value = sensX, onValueChange = { onUpdateDefaults(it, sensY, smoothing) }, valueRange = 0.1f..5.0f)
                    Text("Sensitivity Y: ${String.format(Locale.US, "%.2f", sensY)}", style = MaterialTheme.typography.bodySmall)
                    Slider(value = sensY, onValueChange = { onUpdateDefaults(sensX, it, smoothing) }, valueRange = 0.1f..5.0f)
                    Text(
                        text = "Smoothing: ${String.format(Locale.US, "%.2f", smoothing)} (Default OFF; smoothing increases input latency)",
                        style = MaterialTheme.typography.bodySmall,
                        color = novaColors.textSecondary,
                    )
                    Slider(value = smoothing, onValueChange = { onUpdateDefaults(sensX, sensY, it) }, valueRange = 0f..1f)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Invert X", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = invertX, onCheckedChange = { invertX = it })
                        Text("Invert Y", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = invertY, onCheckedChange = { invertY = it })
                    }
                }
            }

            item {
                Text("Observed Pointer Events (${observedEvents.size})", style = MaterialTheme.typography.titleMedium)
            }

            items(observedEvents.take(15)) { evt ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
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
                            Text(
                                text = "${evt.eventType} (${evt.x.toInt()}, ${evt.y.toInt()}) Δ(${String.format(Locale.US, "%.1f", evt.deltaX)}, ${String.format(Locale.US, "%.1f", evt.deltaY)})",
                                style = NovaMonoMedium,
                                color = novaColors.cyan,
                            )
                            Text(
                                text = "source=${evt.sourceSummary} buttons=${evt.buttonsPressed.ifEmpty { setOf("NONE") }} scrollY=${String.format(Locale.US, "%.1f", evt.scrollY)}",
                                style = NovaMonoSmall,
                                color = novaColors.textSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}
