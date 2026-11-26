package com.example.feature.mapper

import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.AutoAwesomeMotion
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.ScreenLockRotation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.core.datastore.FpsViewConfig
import com.example.core.datastore.MouseDisplayPosition
import com.example.core.designsystem.NovaBadge
import com.example.core.designsystem.NovaWarningBanner
import com.example.ui.theme.NovaMonoSmall
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Ergonomic control trigger modes & flags encoded cleanly inside ControlMapping.holdBehavior
 * so Room DB v1 and JSON Profile Contract v1 stay 100% backward-compatible with zero forbidden keys.
 */
enum class ControlTriggerType(val wire: String, val label: String) {
    PRESS("press", "Press"),
    TAP("tap", "Tap"),
    RAPID_TAP("rapid_tap", "Rapid Tap"),
    SWEEP_TAP("sweep_tap", "Sweep to Tap"),
    ONE_D_TRIGGER("1d_trigger", "1D Trigger"),
    HOLD("hold", "Hold");

    companion object {
        fun fromWire(value: String): ControlTriggerType = when (value.lowercase(Locale.US)) {
            "press", "while_pressed" -> PRESS
            "tap" -> TAP
            "rapid_tap", "double_tap" -> RAPID_TAP
            "sweep_tap" -> SWEEP_TAP
            "1d_trigger", "toggle" -> ONE_D_TRIGGER
            "hold", "on_release" -> HOLD
            else -> PRESS
        }
    }
}

data class ControlBehaviorSpec(
    val triggerType: ControlTriggerType = ControlTriggerType.PRESS,
    val tapDurationMs: Int = 65,
    val tapIntervalMs: Int = 110,
    val resetViewFinger: Boolean = false,
    val resetJoystick: Boolean = false,
    val switchMouseDisplay: Boolean = false,
) {
    /** Encodes to compact string stored in ControlMapping.holdBehavior. */
    fun encode(): String {
        val parts = mutableListOf(triggerType.wire)
        if (triggerType == ControlTriggerType.RAPID_TAP) {
            parts += "dur=${tapDurationMs.coerceIn(MIN_SAFE_MS, 400)}"
            parts += "int=${tapIntervalMs.coerceIn(MIN_SAFE_MS, 500)}"
        }
        if (resetViewFinger) parts += "rst_view"
        if (resetJoystick) parts += "rst_joy"
        if (switchMouseDisplay) parts += "sw_mouse"
        return parts.joinToString("|")
    }

    companion object {
        // Fair-play ergonomic floor (prevents sub-human 1ms autoclicker abuse while remaining responsive)
        const val MIN_SAFE_MS = 50

        fun decode(raw: String): ControlBehaviorSpec {
            if (raw.isBlank()) return ControlBehaviorSpec()
            val tokens = raw.split('|')
            val type = ControlTriggerType.fromWire(tokens.firstOrNull().orEmpty())
            var dur = 65
            var interval = 110
            var rstView = false
            var rstJoy = false
            var swMouse = false
            tokens.drop(1).forEach { token ->
                when {
                    token.startsWith("dur=") -> dur = token.removePrefix("dur=").toIntOrNull()?.coerceIn(MIN_SAFE_MS, 400) ?: 65
                    token.startsWith("int=") -> interval = token.removePrefix("int=").toIntOrNull()?.coerceIn(MIN_SAFE_MS, 500) ?: 110
                    token == "rst_view" -> rstView = true
                    token == "rst_joy" -> rstJoy = true
                    token == "sw_mouse" -> swMouse = true
                }
            }
            return ControlBehaviorSpec(
                triggerType = type,
                tapDurationMs = dur,
                tapIntervalMs = interval,
                resetViewFinger = rstView,
                resetJoystick = rstJoy,
                switchMouseDisplay = swMouse,
            )
        }
    }
}

private val TechBlueGlow = Color(0xFF00D2FF)
private val TechBluePrimary = Color(0xFF1D64F2)
private val TechDarkTranslucent = Color(0xE0080F1E)

data class RadialActionItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val active: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * Draggable Circular Glowing Tech-Blue Floating Trigger FAB +
 * Curved Semi-Circular Radial Main Menu with glowing dotted arc border.
 */
@Composable
fun CurvedRadialHudOverlay(
    isMenuOpen: Boolean,
    keyboardTypingMode: Boolean,
    crosshairEnabled: Boolean,
    keepScreenOn: Boolean,
    deviceInfoMonitorOn: Boolean,
    cpsMonitorOn: Boolean,
    onToggleMenu: () -> Unit,
    onHome: () -> Unit,
    onSettings: () -> Unit,
    onOpenConfigs: () -> Unit,
    onEditKeymap: () -> Unit,
    onKeymapSettings: () -> Unit,
    onToggleKeyboardTyping: () -> Unit,
    onOpenDynamicScenes: () -> Unit,
    onOpenAimCurves: () -> Unit,
    onToggleKeepScreenOn: () -> Unit,
    onToggleCrosshair: () -> Unit,
    onOpenDoNotDisturb: () -> Unit,
    onToggleDeviceInfoMonitor: () -> Unit,
    onOpenResolution: () -> Unit,
    onToggleScreenStretch: () -> Unit,
    onToggleCpsStats: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var fabOffsetX by remember { mutableFloatStateOf(16f) }
    var fabOffsetY by remember { mutableFloatStateOf(240f) }
    var activePage by remember { mutableIntStateOf(0) } // 0 = Core Controls, 1 = Utility Page

    val coreItems = remember(keyboardTypingMode) {
        listOf(
            RadialActionItem("configs", "Keymap Configs", Icons.Outlined.Layers, false, onOpenConfigs),
            RadialActionItem("edit", "Edit keymap", Icons.Outlined.Edit, true, onEditKeymap),
            RadialActionItem("km_settings", "Keymap Settings", Icons.Outlined.Tune, false, onKeymapSettings),
            RadialActionItem("typing", "Keyboard Typing", Icons.Outlined.Keyboard, keyboardTypingMode, onToggleKeyboardTyping),
            RadialActionItem("scenes", "Multi-Scene", Icons.Outlined.AutoAwesomeMotion, false, onOpenDynamicScenes),
            RadialActionItem("barrel", "Aim Control", Icons.Outlined.Speed, false, onOpenAimCurves),
        )
    }

    val utilityItems = remember(keepScreenOn, crosshairEnabled, deviceInfoMonitorOn, cpsMonitorOn) {
        listOf(
            RadialActionItem("game_mode", "Game Mode", Icons.Outlined.SportsEsports, true, onHome),
            RadialActionItem("hang_off", "Screen hang off", Icons.Outlined.WbSunny, keepScreenOn, onToggleKeepScreenOn),
            RadialActionItem("crosshair", "Virtual crosshair", Icons.Outlined.CenterFocusStrong, crosshairEnabled, onToggleCrosshair),
            RadialActionItem("dnd", "Do Not Disturb", Icons.Outlined.DoNotDisturbOn, false, onOpenDoNotDisturb),
            RadialActionItem("dev_info", "Device monitor", Icons.Outlined.Memory, deviceInfoMonitorOn, onToggleDeviceInfoMonitor),
            RadialActionItem("resolution", "Resolution", Icons.Outlined.Straighten, false, onOpenResolution),
            RadialActionItem("stretch", "Screen stretch", Icons.Outlined.AspectRatio, false, onToggleScreenStretch),
            RadialActionItem("cps", "CPS Statistics", Icons.Outlined.TouchApp, cpsMonitorOn, onToggleCpsStats),
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Curved Semi-Circular Main Menu anchored to left edge
        AnimatedVisibility(
            visible = isMenuOpen,
            enter = slideInHorizontally(initialOffsetX = { -it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut(),
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            Box(
                modifier = Modifier
                    .width(292.dp)
                    .height(440.dp)
                    .testTag("curved_radial_menu"),
            ) {
                // Semi-circular dark translucent backdrop + glowing dotted circular arc border
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val arcWidth = size.width * 1.92f
                    val arcLeft = -size.width * 0.92f
                    val arcSize = Size(arcWidth, size.height)

                    // Translucent black/tech-blue fill
                    drawArc(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xEB0E1B36), TechDarkTranslucent),
                            center = Offset(0f, size.height / 2f),
                            radius = size.width * 1.25f,
                        ),
                        startAngle = -90f,
                        sweepAngle = 180f,
                        useCenter = true,
                        topLeft = Offset(arcLeft, 0f),
                        size = arcSize,
                    )

                    // Outer soft cyan glow arc
                    drawArc(
                        color = TechBlueGlow.copy(alpha = 0.28f),
                        startAngle = -88f,
                        sweepAngle = 176f,
                        useCenter = false,
                        topLeft = Offset(arcLeft - 4f, 4f),
                        size = Size(arcWidth, size.height - 8f),
                        style = Stroke(width = 10f),
                    )

                    // Glowing dotted circular arc border
                    drawArc(
                        color = TechBlueGlow,
                        startAngle = -88f,
                        sweepAngle = 176f,
                        useCenter = false,
                        topLeft = Offset(arcLeft - 4f, 4f),
                        size = Size(arcWidth, size.height - 8f),
                        style = Stroke(
                            width = 3.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
                        ),
                    )
                }

                // Menu Content inside the semi-circle
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 12.dp, end = 34.dp, top = 26.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Header: Home + Settings + Close
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RadialHeaderIcon(
                                icon = Icons.Outlined.Home,
                                description = "Home",
                                onClick = {
                                    onToggleMenu()
                                    onHome()
                                },
                                testTag = "radial_header_home",
                            )
                            RadialHeaderIcon(
                                icon = Icons.Outlined.Settings,
                                description = "Settings",
                                onClick = {
                                    onToggleMenu()
                                    onSettings()
                                },
                                testTag = "radial_header_settings",
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0x4400D2FF),
                            border = BorderStroke(1.dp, TechBlueGlow.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { activePage = if (activePage == 0) 1 else 0 }
                                .testTag("radial_page_switch"),
                        ) {
                            Text(
                                text = if (activePage == 0) "Utilities ▶" else "◀ Core",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = TechBlueGlow,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }

                    Text(
                        text = if (activePage == 0) "CORE CONTROLS" else "UTILITY TOOLS",
                        style = NovaMonoSmall.copy(fontWeight = FontWeight.Bold),
                        color = TechBlueGlow.copy(alpha = 0.9f),
                        modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
                    )

                    // Scrollable Circular Blue Icon Grid
                    val pageItems = if (activePage == 0) coreItems else utilityItems
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        items(pageItems, key = { it.id }) { item ->
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { item.onClick() }
                                    .padding(vertical = 4.dp)
                                    .testTag("radial_item_${item.id}"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (item.active) {
                                                Brush.linearGradient(listOf(TechBlueGlow, TechBluePrimary))
                                            } else {
                                                Brush.linearGradient(listOf(Color(0xCC1E4ED8), Color(0xCC112A75)))
                                            },
                                        )
                                        .border(
                                            width = 1.5.dp,
                                            color = if (item.active) Color.White else TechBlueGlow.copy(alpha = 0.65f),
                                            shape = CircleShape,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.label,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.92f),
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    // Page indicator dots + Close hint
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(if (activePage == 0) 8.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(if (activePage == 0) TechBlueGlow else Color.White.copy(alpha = 0.35f)),
                            )
                            Box(
                                modifier = Modifier
                                    .size(if (activePage == 1) 8.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(if (activePage == 1) TechBlueGlow else Color.White.copy(alpha = 0.35f)),
                            )
                        }
                        TextButton(
                            onClick = onToggleMenu,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        ) {
                            Text("Close", color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        // Draggable Circular Glowing Blue Floating Trigger FAB
        Box(
            modifier = Modifier
                .offset { IntOffset(fabOffsetX.roundToInt(), fabOffsetY.roundToInt()) }
                .size(52.dp)
                .shadow(10.dp, CircleShape, ambientColor = TechBlueGlow, spotColor = TechBlueGlow)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(TechBlueGlow, TechBluePrimary, Color(0xFF0C2466)),
                    ),
                )
                .border(2.dp, Color.White.copy(alpha = 0.9f), CircleShape)
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        fabOffsetX = (fabOffsetX + dragAmount.x).coerceAtLeast(0f)
                        fabOffsetY = (fabOffsetY + dragAmount.y).coerceAtLeast(60f)
                    }
                }
                .clickable(onClick = onToggleMenu)
                .testTag("radial_trigger_fab"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isMenuOpen) Icons.Outlined.ScreenLockRotation else Icons.Outlined.SportsEsports,
                contentDescription = "Toggle Nova Radial Menu",
                tint = Color.White,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun RadialHeaderIcon(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color(0x551D64F2))
            .border(1.dp, TechBlueGlow.copy(alpha = 0.65f), CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

/**
 * Dedicated FPS View Configuration Modal (360° Aim & Cursor Hide/Show):
 * - Switch (Show/Hide) View Hotkey (Modify)
 * - Reset View Hotkey (Modify / Clear)
 * - Mouse Display Position (Center / Last Position)
 * - Horizontal & Vertical Sensitivity Sliders
 * - Optimization Toggles (Custom View Frame, Prevent view freezing, Premium Sensitivity, Counter acceleration)
 */
@Composable
fun FpsViewConfigDialog(
    config: FpsViewConfig,
    onDismiss: () -> Unit,
    onSave: (FpsViewConfig) -> Unit,
    onDeleteComponent: () -> Unit,
) {
    var draft by remember(config) { mutableStateOf(config) }
    var capturingTarget by remember { mutableStateOf<String?>(null) } // "switch" or "reset"

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0D172B),
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("FPS View Configuration", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                NovaBadge(text = "360° AIM", tint = TechBlueGlow)
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .testTag("fps_view_config_dialog"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    NovaWarningBanner(
                        title = "Cursor Lock Capability",
                        message = "Pressing your Switch View hotkey toggles cursor visibility in HUD preview. Cross-app relative pointer capture on stock Android requires an authorized Shizuku/ADB runtime backend.",
                        isInfo = true,
                    )
                }

                // Switch (Show/Hide) View Hotkey
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Switch (Show/Hide) View Hotkey", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            Spacer(modifier = Modifier.height(4.dp))
                            NovaBadge(text = draft.switchViewHotkey, tint = TechBlueGlow)
                        }
                        OutlinedButton(
                            onClick = { capturingTarget = "switch" },
                            border = BorderStroke(1.dp, TechBlueGlow),
                            modifier = Modifier.testTag("fps_modify_switch_hotkey"),
                        ) {
                            Text("Modify", color = TechBlueGlow)
                        }
                    }
                }

                // Reset View Hotkey
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Reset View Hotkey", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            Spacer(modifier = Modifier.height(4.dp))
                            NovaBadge(
                                text = draft.resetViewHotkey.ifBlank { "NONE" },
                                tint = if (draft.resetViewHotkey.isBlank()) Color.Gray else TechBlueGlow,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { capturingTarget = "reset" },
                                border = BorderStroke(1.dp, TechBlueGlow),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            ) { Text("Modify", color = TechBlueGlow) }
                            if (draft.resetViewHotkey.isNotBlank()) {
                                TextButton(onClick = { draft = draft.copy(resetViewHotkey = "") }) {
                                    Text("Clear", color = Color(0xFFFF8A80))
                                }
                            }
                        }
                    }
                }

                // Mouse Display Position
                item {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Mouse Display Position", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MouseDisplayPosition.entries.forEach { pos ->
                            FilterChip(
                                selected = draft.mouseDisplayPosition == pos,
                                onClick = { draft = draft.copy(mouseDisplayPosition = pos) },
                                label = { Text(pos.label) },
                            )
                        }
                    }
                }

                // Sensitivity Sliders
                item {
                    Text(
                        text = "Horizontal Sensitivity (X): ${String.format(Locale.US, "%.2fx", draft.horizontalSensitivity)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f),
                    )
                    Slider(
                        value = draft.horizontalSensitivity,
                        onValueChange = { draft = draft.copy(horizontalSensitivity = it) },
                        valueRange = 0.2f..4.0f,
                    )
                    Text(
                        text = "Vertical Sensitivity (Y): ${String.format(Locale.US, "%.2fx", draft.verticalSensitivity)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f),
                    )
                    Slider(
                        value = draft.verticalSensitivity,
                        onValueChange = { draft = draft.copy(verticalSensitivity = it) },
                        valueRange = 0.2f..4.0f,
                    )
                }

                // Optimization Toggles
                item {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Optimization Toggles", style = MaterialTheme.typography.titleSmall, color = TechBlueGlow)
                    FpsToggleLine("Custom View Frame", draft.customViewFrame) { draft = draft.copy(customViewFrame = it) }
                    FpsToggleLine("Prevent view freezing", draft.preventViewFreezing) { draft = draft.copy(preventViewFreezing = it) }
                    FpsToggleLine("Premium Sensitivity", draft.premiumSensitivity) { draft = draft.copy(premiumSensitivity = it) }
                    FpsToggleLine("Counter acceleration", draft.counterAcceleration) { draft = draft.copy(counterAcceleration = it) }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(draft) },
                colors = ButtonDefaults.buttonColors(containerColor = TechBluePrimary),
                modifier = Modifier.testTag("fps_config_save_btn"),
            ) { Text("Save") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onDeleteComponent) {
                    Text("Delete", color = Color(0xFFFF8A80))
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = Color.White.copy(alpha = 0.8f))
                }
            }
        },
    )

    if (capturingTarget != null) {
        val focusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
        AlertDialog(
            onDismissRequest = { capturingTarget = null },
            title = { Text("Bind ${if (capturingTarget == "switch") "Switch View" else "Reset View"} Hotkey") },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .focusable()
                        .onPreviewKeyEvent { keyEvent ->
                            val native = keyEvent.nativeKeyEvent
                            if (native.action == KeyEvent.ACTION_DOWN) {
                                val label = KeyEvent.keyCodeToString(native.keyCode).removePrefix("KEYCODE_")
                                draft = if (capturingTarget == "switch") {
                                    draft.copy(switchViewHotkey = label)
                                } else {
                                    draft.copy(resetViewHotkey = label)
                                }
                                capturingTarget = null
                                true
                            } else {
                                false
                            }
                        },
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Press any physical keyboard key now, or select a quick preset:",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("TAB", "MOUSE_MIDDLE", "CTRL_LEFT", "ALT_LEFT", "GRAVE", "MOUSE_RIGHT")) { preset ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        draft = if (capturingTarget == "switch") {
                                            draft.copy(switchViewHotkey = preset)
                                        } else {
                                            draft.copy(resetViewHotkey = preset)
                                        }
                                        capturingTarget = null
                                    },
                                    label = { Text(preset) },
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { capturingTarget = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun FpsToggleLine(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.92f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
