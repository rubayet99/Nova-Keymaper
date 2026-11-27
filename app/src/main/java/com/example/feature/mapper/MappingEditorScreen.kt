package com.example.feature.mapper

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.AutoAwesomeMotion
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ControlCamera
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Mouse
import androidx.compose.material.icons.outlined.RemoveRedEye
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Swipe
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.database.ImportConflictStrategy
import com.example.core.datastore.CrosshairConfig
import com.example.core.datastore.FpsViewConfig
import com.example.core.datastore.HudProConfig
import com.example.core.datastore.MouseCursorStyle
import com.example.core.designsystem.CapabilityBadge
import com.example.core.designsystem.NovaBadge
import com.example.core.designsystem.NovaWarningBanner
import com.example.core.model.ActionType
import com.example.core.model.CapabilityState
import com.example.core.model.ControlMapping
import com.example.core.model.ControlType
import com.example.core.model.CoordinateNormalizer
import com.example.core.model.InputSourceType
import com.example.core.model.KeymapProfile
import com.example.feature.more.NovaMouseCursorGraphic
import com.example.feature.pro.NovaCrosshairReticle
import com.example.input.InputEngineCoordinator
import com.example.input.InputEngineSnapshot
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.NovaHudCollapseRed
import com.example.ui.theme.NovaMonoSmall
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

private val EditorTechBlueBar = Color(0xEB133A94)
private val EditorTechCyan = Color(0xFF00D2FF)
private val EditorTechDarkSurface = Color(0xE80A1224)

/**
 * Dark Tech Blue & Translucent Black Visual HUD Keymap Editor:
 * - Floating Top Keymap Editor Toolbar: Exit | Add component | Save ("Keymap is saved!") | Share | Import | Configs | Dynamic
 * - Double-Click / Double-Tap anywhere on canvas spawns a Touch component at that exact (X, Y) with instant key-bind listener
 * - Smart WASD Joystick Prompt when W/A/S/D is bound to a newly created Touch component
 * - Multi-Binding (one physical key/mouse button -> multiple screen spots with ×N badge)
 * - 2x4 Dark-Blue Add Component Grid Modal (Touch, Swipe, Mouse Scroll, Quick Seq, Joystick, FPS View, Free Look, Mouse Pick)
 * - Gear icon on FPS View -> Dedicated FPS View Configuration Modal
 * - Gear icon on any button -> Control Configuration Modal (Press/Tap/Rapid Tap/Sweep to Tap/1D Trigger/Hold + Smart Adjust + Flags)
 * - Curved Semi-Circular Radial Menu + Draggable Glowing Blue FAB
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MappingEditorScreen(
    editorState: MappingEditorState,
    officialKeymaps: List<KeymapProfile>,
    allProfiles: List<KeymapProfile>,
    engineSnapshot: InputEngineSnapshot,
    inputEngine: InputEngineCoordinator,
    cursorStyle: MouseCursorStyle,
    cursorScale: Float,
    crosshairConfig: CrosshairConfig,
    hudProConfig: HudProConfig,
    fpsViewConfig: FpsViewConfig,
    onExit: () -> Unit,
    onHome: () -> Unit,
    onSelectOfficialKeymap: (KeymapProfile) -> Unit,
    onSelectProfile: (KeymapProfile) -> Unit,
    onDeleteProfile: (KeymapProfile) -> Unit,
    onCreateStarterProfile: () -> Unit,
    onAddControl: (ControlType, String?) -> ControlMapping?,
    onAddControlAt: (ControlType, Float, Float, String?, String?) -> ControlMapping?,
    onConvertToJoystick: (String) -> Unit,
    onSelectControl: (String?) -> Unit,
    onSetActiveScene: (String) -> Unit,
    onAddCustomScene: (String) -> Unit,
    onNudgeControl: (String, Float, Float) -> Unit,
    onUpdateFpsViewConfig: (FpsViewConfig) -> Unit,
    onUpdateCrosshairConfig: (CrosshairConfig) -> Unit,
    onUpdateHudProConfig: (HudProConfig) -> Unit,
    onOpenCrosshairStudio: () -> Unit,
    onOpenProSettings: () -> Unit,
    onOpenCalibration: () -> Unit,
    onOpenCpsStats: () -> Unit,
    onBeginDrag: () -> Unit,
    onMoveControl: (String, Float, Float) -> Unit,
    onUpdateControl: (ControlMapping) -> Unit,
    onDeleteControl: (String) -> Unit,
    onToggleSnap: () -> Unit,
    onToggleOrientation: () -> Unit,
    onSetZoom: (Float) -> Unit,
    onSetReferenceImage: (String?) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onResetLayout: () -> Unit,
    onSave: () -> Unit,
    onClearSavedToast: () -> Unit,
    onExportJson: () -> String?,
    onImportJson: (String) -> Unit,
    onResolveConflict: (ImportConflictStrategy?) -> Unit,
    onDismissMessages: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    var showAddPalette by remember { mutableStateOf(false) }
    var showDynamicScenePopup by remember { mutableStateOf(false) }
    var showAddSceneDialog by remember { mutableStateOf(false) }
    var newSceneNameInput by remember { mutableStateOf("") }
    var showConfigsDrawer by remember { mutableStateOf(false) }
    var showInspectorSheet by remember { mutableStateOf(false) }
    var showFpsConfigDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showRadialMenu by remember { mutableStateOf(false) }
    var isKeyboardTypingMode by remember { mutableStateOf(false) }
    var isFpsCursorHidden by remember { mutableStateOf(false) }
    var ioStatusNote by remember { mutableStateOf<String?>(null) }
    var exportPayloadOverride by remember { mutableStateOf<String?>(null) }

    // Quick double-click spawn -> immediate key listener & Smart WASD Joystick prompt
    var pendingBindControlId by remember { mutableStateOf<String?>(null) }
    var wasdPromptControlId by remember { mutableStateOf<String?>(null) }

    val canvasFocusRequester = remember { FocusRequester() }
    LaunchedEffect(pendingBindControlId) {
        if (pendingBindControlId != null) {
            runCatching { canvasFocusRequester.requestFocus() }
        }
    }

    // Auto-dismiss vivid green "Keymap is saved!" toast after 2.4s
    LaunchedEffect(editorState.showSavedToast) {
        if (editorState.showSavedToast) {
            delay(2400L)
            onClearSavedToast()
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri != null) {
            val payload = exportPayloadOverride ?: onExportJson()
            exportPayloadOverride = null
            if (payload != null) {
                val res = runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                    }
                }
                ioStatusNote = if (res.isSuccess) "Exported profile JSON (v1 contract)." else "Export failed."
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (content != null) {
                onImportJson(content)
            } else {
                ioStatusNote = "Could not read selected JSON file."
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            onSetReferenceImage(uri.toString())
        }
    }

    val draft = editorState.draft
    val selectedControl = draft?.controls?.firstOrNull { it.id == editorState.selectedControlId }

    // Count occurrences of each bound key for Multi-Binding badge indicators (One Key -> Multiple Spots)
    val multiBindCounts = remember(draft?.controls) {
        draft?.controls
            ?.filter { it.inputCode.isNotBlank() && !it.inputCode.equals("UNBOUND", ignoreCase = true) }
            ?.groupingBy { it.inputCode.uppercase(Locale.US) }
            ?.eachCount()
            .orEmpty()
    }

    fun applyQuickBind(controlId: String, keyLabel: String, sourceType: InputSourceType) {
        val target = draft?.controls?.firstOrNull { it.id == controlId } ?: return
        val normalized = keyLabel.uppercase(Locale.US)
        onUpdateControl(
            target.copy(
                inputCode = keyLabel,
                inputDevice = sourceType,
                name = if (target.name.startsWith("Tap Point") || target.name == "Touch") "Key $keyLabel" else target.name,
            ),
        )
        pendingBindControlId = null
        // Smart WASD Joystick Prompt when W, A, S, or D is bound to a newly created Touch component
        if (sourceType == InputSourceType.KEYBOARD &&
            target.type == ControlType.TAP_POINT &&
            normalized in setOf("W", "A", "S", "D")
        ) {
            wasdPromptControlId = controlId
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF070C18))
            .focusRequester(canvasFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                val native = keyEvent.nativeKeyEvent
                if (native.action == KeyEvent.ACTION_DOWN) {
                    val label = KeyEvent.keyCodeToString(native.keyCode).removePrefix("KEYCODE_")
                    val pendingId = pendingBindControlId
                    if (pendingId != null) {
                        applyQuickBind(pendingId, label, InputSourceType.KEYBOARD)
                        true
                    } else if (label.equals(fpsViewConfig.switchViewHotkey, ignoreCase = true)) {
                        // Interactive Switch (Show/Hide) View hotkey preview inside Editor
                        isFpsCursorHidden = !isFpsCursorHidden
                        ioStatusNote = if (isFpsCursorHidden) {
                            "FPS View Preview: Cursor Hidden (Press ${fpsViewConfig.switchViewHotkey} to show)"
                        } else {
                            "FPS View Preview: Cursor Shown (${fpsViewConfig.mouseDisplayPosition.label})"
                        }
                        true
                    } else {
                        false
                    }
                } else {
                    false
                }
            }
            .testTag("mapping_editor_screen"),
    ) {
        // 1. Full-Screen Dark Tech Tactical HUD Canvas with Double-Click / Double-Tap Key Creation
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .testTag("mapper_canvas"),
        ) {
            val canvasWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
            val canvasHeightPx = with(LocalDensity.current) { maxHeight.toPx() }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(canvasWidthPx, canvasHeightPx) {
                        detectTapGestures(
                            onDoubleTap = { offset ->
                                val nx = CoordinateNormalizer.toNormalized(offset.x, canvasWidthPx)
                                val ny = CoordinateNormalizer.toNormalized(offset.y, canvasHeightPx)
                                val created = onAddControlAt(ControlType.TAP_POINT, nx, ny, "Touch", "?")
                                if (created != null) {
                                    pendingBindControlId = created.id
                                    showAddPalette = false
                                    showDynamicScenePopup = false
                                }
                            },
                            onTap = { offset ->
                                if (showAddPalette || showDynamicScenePopup) {
                                    showAddPalette = false
                                    showDynamicScenePopup = false
                                } else {
                                    // GG Mouse Pro style: clicking/tapping empty space immediately spawns a new key
                                    val nx = CoordinateNormalizer.toNormalized(offset.x, canvasWidthPx)
                                    val ny = CoordinateNormalizer.toNormalized(offset.y, canvasHeightPx)
                                    val created = onAddControlAt(ControlType.TAP_POINT, nx, ny, "Touch", "?")
                                    if (created != null) {
                                        pendingBindControlId = created.id
                                    }
                                }
                            },
                        )
                    },
            ) {
                if (!draft?.referenceImageUri.isNullOrBlank()) {
                    AsyncImage(
                        model = draft?.referenceImageUri,
                        contentDescription = "Game HUD reference screenshot",
                        contentScale = ContentScale.Crop,
                        alpha = 0.58f,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    listOf(Color(0xFF101D38), Color(0xFF060B16)),
                                ),
                            ),
                    )
                }

                // Subtle Tech-Blue Alignment Grid
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cols = 12
                    val rows = 8
                    for (i in 1 until cols) {
                        val x = size.width * (i / cols.toFloat())
                        drawLine(EditorTechCyan.copy(alpha = 0.08f), Offset(x, 0f), Offset(x, size.height), 1f)
                    }
                    for (j in 1 until rows) {
                        val y = size.height * (j / rows.toFloat())
                        drawLine(EditorTechCyan.copy(alpha = 0.08f), Offset(0f, y), Offset(size.width, y), 1f)
                    }
                }
            }

            // Center Custom Crosshair Reticle + Virtual Mouse Cursor preview (toggled by Switch View hotkey!)
            if (crosshairConfig.enabled) {
                NovaCrosshairReticle(
                    config = crosshairConfig,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (!isFpsCursorHidden) {
                NovaMouseCursorGraphic(
                    style = cursorStyle,
                    scale = cursorScale,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(44.dp),
                )
            }

            // Draggable Circular HUD Key Badges + Floating Gear Icon on selected node
            val activeScene = editorState.activeScene
            draft?.controls?.forEach { control ->
                val matchesActiveScene = activeScene == MappingEditorState.SCENE_ALL ||
                    control.groupId.isNullOrBlank() ||
                    control.groupId.equals(activeScene, ignoreCase = true)
                val sceneAlpha = if (matchesActiveScene) hudProConfig.hudButtonOpacity else (hudProConfig.hudButtonOpacity * 0.25f)

                val assessment = inputEngine.assessControl(control, engineSnapshot)
                val isSelected = control.id == editorState.selectedControlId
                val isPendingBind = control.id == pendingBindControlId
                val isJoystick = control.type == ControlType.WASD_MOVEMENT || control.type == ControlType.JOYSTICK_REGION
                val isFpsView = control.type == ControlType.CAMERA_LOOK_EXPERIMENTAL
                val bindCount = multiBindCounts[control.inputCode.uppercase(Locale.US)] ?: 1

                val nodePx = (minOf(canvasWidthPx, canvasHeightPx) * control.width * editorState.zoomScale)
                    .coerceIn(if (isJoystick) 144f else 88f, if (isJoystick) 280f else 176f)
                val nodeDp = with(LocalDensity.current) { nodePx.toDp() }
                val centerX = CoordinateNormalizer.toPixel(control.x, canvasWidthPx)
                val centerY = CoordinateNormalizer.toPixel(control.y, canvasHeightPx)

                var dragX by remember(control.id, control.x) { mutableStateOf(centerX) }
                var dragY by remember(control.id, control.y) { mutableStateOf(centerY) }

                val ringColor = when {
                    isPendingBind -> Color(0xFFFFD600)
                    isSelected -> EditorTechCyan
                    isFpsView -> Color(0xFF38BDF8).copy(alpha = sceneAlpha)
                    assessment.state == CapabilityState.VERIFIED -> Color(0xFF22E54B).copy(alpha = sceneAlpha)
                    else -> Color(0xFF3B82F6).copy(alpha = sceneAlpha)
                }

                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (dragX - nodePx / 2f).roundToInt(),
                                (dragY - nodePx / 2f).roundToInt(),
                            )
                        }
                        .size(nodeDp + 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    // Main circular key badge
                    Box(
                        modifier = Modifier
                            .size(nodeDp)
                            .clip(CircleShape)
                            .background(
                                if (isFpsView) Color(0x991D4ED8).copy(alpha = 0.65f * sceneAlpha)
                                else Color(0xB3091224).copy(alpha = 0.72f * sceneAlpha),
                            )
                            .pointerInput(control.id, canvasWidthPx, canvasHeightPx) {
                                detectDragGestures(
                                    onDragStart = {
                                        onSelectControl(control.id)
                                        onBeginDrag()
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragX = (dragX + dragAmount.x).coerceIn(0f, canvasWidthPx)
                                        dragY = (dragY + dragAmount.y).coerceIn(0f, canvasHeightPx)
                                        onMoveControl(
                                            control.id,
                                            CoordinateNormalizer.toNormalized(dragX, canvasWidthPx),
                                            CoordinateNormalizer.toNormalized(dragY, canvasHeightPx),
                                        )
                                    },
                                )
                            }
                            .clickable {
                                onSelectControl(control.id)
                                if (isFpsView) {
                                    showFpsConfigDialog = true
                                } else {
                                    showInspectorSheet = true
                                }
                            }
                            .testTag("canvas_control_${control.id}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            shape = CircleShape,
                            color = Color.Transparent,
                            border = BorderStroke(if (isSelected || isPendingBind) 2.5.dp else 1.5.dp, ringColor),
                        ) {
                            if (isJoystick) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("W", color = Color.White.copy(alpha = sceneAlpha), style = NovaMonoSmall, modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp))
                                    Text("S", color = Color.White.copy(alpha = sceneAlpha), style = NovaMonoSmall, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp))
                                    Text("A", color = Color.White.copy(alpha = sceneAlpha), style = NovaMonoSmall, modifier = Modifier.align(Alignment.CenterStart).padding(start = 8.dp))
                                    Text("D", color = Color.White.copy(alpha = sceneAlpha), style = NovaMonoSmall, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 8.dp))
                                    Icon(Icons.Outlined.ControlCamera, contentDescription = null, tint = ringColor, modifier = Modifier.size(22.dp))
                                }
                            } else if (isFpsView) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Icon(Icons.Outlined.Visibility, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = if (control.name.contains("Free", ignoreCase = true)) "Free" else fpsViewConfig.switchViewHotkey.take(6),
                                        style = NovaMonoSmall.copy(fontWeight = FontWeight.Bold),
                                        color = EditorTechCyan,
                                        maxLines = 1,
                                    )
                                }
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = control.inputCode.removePrefix("KEY_").take(7),
                                        style = NovaMonoSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isPendingBind) Color(0xFFFFD600) else Color.White.copy(alpha = sceneAlpha),
                                        maxLines = 1,
                                        textAlign = TextAlign.Center,
                                    )
                                    if (!control.groupId.isNullOrBlank()) {
                                        Text(
                                            text = control.groupId.take(6),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EditorTechCyan.copy(alpha = sceneAlpha),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Multi-Binding count indicator badge (×2, ×3) when same key maps to multiple screen spots
                    if (bindCount > 1 && !isFpsView && !isJoystick) {
                        Surface(
                            modifier = Modifier.align(Alignment.TopStart),
                            shape = RoundedCornerShape(50),
                            color = Color(0xFF0284C7),
                            border = BorderStroke(1.dp, Color.White),
                        ) {
                            Text(
                                text = "×$bindCount",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }

                    // Red ✕ Close/Delete button directly on top-right corner of EVERY keymap icon (GG Mouse Pro style)
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEF4444))
                            .clickable {
                                if (pendingBindControlId == control.id) pendingBindControlId = null
                                onDeleteControl(control.id)
                            }
                            .testTag("control_close_${control.id}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Delete ${control.name}",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                    }

                    // Floating Gear Icon (⚙) on bottom-right corner of selected component to configure
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1D64F2))
                                .clickable {
                                    if (isFpsView) {
                                        showFpsConfigDialog = true
                                    } else {
                                        showInspectorSheet = true
                                    }
                                }
                                .testTag("control_gear_${control.id}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Configure ${control.name}",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
        }

        // 2. Floating Top Keymap Editor Toolbar (Dark Tech Blue & Translucent Black)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp, start = 6.dp, end = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = EditorTechBlueBar,
                border = BorderStroke(1.dp, EditorTechCyan.copy(alpha = 0.55f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HudBarAction(
                        icon = Icons.AutoMirrored.Outlined.ExitToApp,
                        label = "Exit",
                        onClick = onExit,
                        testTag = "hud_bar_exit",
                    )
                    HudBarAction(
                        icon = Icons.Outlined.AddCircleOutline,
                        label = "Add",
                        onClick = {
                            showDynamicScenePopup = false
                            showAddPalette = !showAddPalette
                        },
                        testTag = "mapper_add_control_button",
                    )
                    HudBarAction(
                        icon = Icons.Outlined.Save,
                        label = "Save",
                        onClick = onSave,
                        testTag = "mapper_save_button",
                    )
                    HudBarAction(
                        icon = Icons.Outlined.Share,
                        label = "Share",
                        onClick = {
                            val name = draft?.profileId ?: "nova_keymap"
                            exportPayloadOverride = null
                            exportLauncher.launch("$name.json")
                        },
                        testTag = "hud_bar_share",
                    )
                    HudBarAction(
                        icon = Icons.Outlined.FileDownload,
                        label = "Import",
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/*")) },
                        testTag = "hud_bar_import",
                    )
                    HudBarAction(
                        icon = Icons.Outlined.Layers,
                        label = "Configs",
                        onClick = {
                            showAddPalette = false
                            showDynamicScenePopup = false
                            showConfigsDrawer = true
                        },
                        testTag = "hud_bar_configs",
                    )
                    HudBarAction(
                        icon = Icons.Outlined.AutoAwesomeMotion,
                        label = if (editorState.activeScene == MappingEditorState.SCENE_ALL) "Scene" else editorState.activeScene.take(6),
                        onClick = {
                            showAddPalette = false
                            showDynamicScenePopup = !showDynamicScenePopup
                        },
                        testTag = "hud_bar_dynamic_keymap",
                    )
                }
            }

            // Vivid Green Toast: "Keymap is saved!"
            AnimatedVisibility(
                visible = editorState.showSavedToast,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Surface(
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .testTag("keymap_saved_green_toast"),
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF16A34A),
                    border = BorderStroke(1.dp, Color(0xFF86EFAC)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Keymap is saved!",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }

            // Quick Key Bind Listener Bar (appears right after Double-Click / Double-Tap spawn!)
            AnimatedVisibility(visible = pendingBindControlId != null) {
                val bindId = pendingBindControlId
                Surface(
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .testTag("quick_bind_banner"),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xF20B1732),
                    border = BorderStroke(1.5.dp, Color(0xFFFFD600)),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Press any physical key (R, 1, 2, F, C, Space, W/A/S/D) or tap quick bind:",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFFD600),
                            textAlign = TextAlign.Center,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("W", "Mouse-L", "Mouse-R", "R", "F", "C", "Space", "T", "1", "2")) { key ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        if (bindId != null) {
                                            val src = if (key.startsWith("Mouse")) InputSourceType.MOUSE else InputSourceType.KEYBOARD
                                            applyQuickBind(bindId, key, src)
                                        }
                                    },
                                    label = { Text(key) },
                                )
                            }
                            item {
                                TextButton(onClick = { pendingBindControlId = null }) {
                                    Text("Done", color = Color.White)
                                }
                            }
                        }
                    }
                }
            }

            // Dynamic Keymap Scene Selector Popup
            AnimatedVisibility(visible = showDynamicScenePopup) {
                Surface(
                    modifier = Modifier.padding(top = 6.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xF00E2252),
                    border = BorderStroke(1.dp, EditorTechCyan.copy(alpha = 0.55f)),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Dynamic Keymap Scenes",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                            )
                            TextButton(
                                onClick = {
                                    newSceneNameInput = ""
                                    showAddSceneDialog = true
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text("+ New Scene", color = EditorTechCyan, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(editorState.availableScenes) { scene ->
                                val count = if (scene == MappingEditorState.SCENE_ALL) {
                                    draft?.controls?.size ?: 0
                                } else {
                                    draft?.controls?.count { it.groupId.equals(scene, ignoreCase = true) } ?: 0
                                }
                                FilterChip(
                                    selected = editorState.activeScene == scene,
                                    onClick = {
                                        onSetActiveScene(scene)
                                        showDynamicScenePopup = false
                                    },
                                    label = { Text("$scene ($count)") },
                                )
                            }
                        }
                    }
                }
            }

            // 3. 2x4 Dark-Blue Add Component Grid Modal (8 specialized components)
            AnimatedVisibility(visible = showAddPalette) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xF20F265C),
                        border = BorderStroke(1.5.dp, EditorTechCyan.copy(alpha = 0.6f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PaletteComponentTile(Icons.Outlined.TouchApp, "Touch", "add_touch") {
                                    val c = onAddControl(ControlType.TAP_POINT, "Touch")
                                    if (c != null) pendingBindControlId = c.id
                                    showAddPalette = false
                                }
                                PaletteComponentTile(Icons.Outlined.Swipe, "Swipe", "add_swipe") {
                                    onAddControl(ControlType.SWIPE_PATH, "Swipe")
                                    showAddPalette = false
                                }
                                PaletteComponentTile(Icons.Outlined.Mouse, "Mouse Scroll", "add_scroll") {
                                    onAddControl(ControlType.SCROLL_BINDING, "Mouse Scroll")
                                    showAddPalette = false
                                }
                                PaletteComponentTile(Icons.Outlined.Tune, "Macro / Combo", "add_macro") {
                                    onAddControl(ControlType.MACRO_COMBO, "Macro Combo")
                                    showAddPalette = false
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PaletteComponentTile(Icons.Outlined.Gamepad, "Joystick", "add_joystick") {
                                    onAddControl(ControlType.WASD_MOVEMENT, "WASD Joystick")
                                    showAddPalette = false
                                }
                                PaletteComponentTile(Icons.Outlined.Visibility, "FPS Aim", "add_fps_view") {
                                    onAddControl(ControlType.CAMERA_LOOK_EXPERIMENTAL, "FPS Aim")
                                    showAddPalette = false
                                }
                                PaletteComponentTile(Icons.Outlined.RemoveRedEye, "Free Look", "add_free_look") {
                                    onAddControlAt(ControlType.CAMERA_LOOK_EXPERIMENTAL, 0.78f, 0.30f, "Free Look", "KEY_ALT_LEFT")
                                    showAddPalette = false
                                }
                                PaletteComponentTile(Icons.Outlined.Widgets, "Fire / LMB", "add_mouse_pick") {
                                    onAddControl(ControlType.MOUSE_BUTTON, "Fire")
                                    showAddPalette = false
                                }
                            }
                        }
                    }

                    // Red collapse handle pill
                    Surface(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .width(68.dp)
                            .height(26.dp)
                            .clip(RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp, topStart = 4.dp, topEnd = 4.dp))
                            .clickable { showAddPalette = false },
                        color = NovaHudCollapseRed,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.KeyboardArrowUp,
                                contentDescription = "Collapse add menu",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }

        // 4. Bottom Compact Status + Double-Click Hint + Undo/Redo/Background/Pro Tools Bar
        if (!showConfigsDrawer) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(10.dp),
                shape = RoundedCornerShape(14.dp),
                color = EditorTechDarkSurface,
                border = BorderStroke(1.dp, EditorTechCyan.copy(alpha = 0.35f)),
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    if (editorState.importErrors.isNotEmpty()) {
                        NovaWarningBanner(
                            title = "JSON Import Error",
                            message = editorState.importErrors.joinToString("\n"),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    val statusMsg = ioStatusNote ?: editorState.message
                    if (statusMsg != null) {
                        Text(
                            text = statusMsg,
                            style = NovaMonoSmall,
                            color = EditorTechCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = draft?.let { "${it.profileName} (${it.controls.size} components)" } ?: "No Profile Loaded",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = selectedControl?.let {
                                    "${it.name} [${it.inputCode}] · (${String.format(Locale.US, "%.2f", it.x)}, ${String.format(Locale.US, "%.2f", it.y)}) · Tap empty space to add"
                                } ?: "Tap empty space anywhere to add a key · Tap × on any icon to remove",
                                style = NovaMonoSmall,
                                color = Color(0xFF94A3B8),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onUndo, enabled = editorState.canUndo, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo", tint = Color.White)
                            }
                            IconButton(onClick = onRedo, enabled = editorState.canRedo, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "Redo", tint = Color.White)
                            }
                            IconButton(
                                onClick = {
                                    photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(Icons.Outlined.Image, contentDescription = "Pick game HUD background", tint = EditorTechCyan)
                            }
                            IconButton(
                                onClick = onOpenCrosshairStudio,
                                modifier = Modifier
                                    .size(34.dp)
                                    .testTag("mapper_crosshair_shortcut"),
                            ) {
                                Icon(
                                    Icons.Outlined.CenterFocusStrong,
                                    contentDescription = "Crosshair Studio",
                                    tint = if (crosshairConfig.enabled) Color(0xFF22E54B) else Color.White,
                                )
                            }
                            IconButton(
                                onClick = onOpenProSettings,
                                modifier = Modifier
                                    .size(34.dp)
                                    .testTag("mapper_pro_settings_shortcut"),
                            ) {
                                Icon(Icons.Outlined.Settings, contentDescription = "Smart Mode & Pointer Curves", tint = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // 5. Draggable Glowing Tech-Blue FAB + Curved Semi-Circular Radial Menu
        if (!showConfigsDrawer) {
            CurvedRadialHudOverlay(
                isMenuOpen = showRadialMenu,
                keyboardTypingMode = isKeyboardTypingMode,
                crosshairEnabled = crosshairConfig.enabled,
                keepScreenOn = hudProConfig.keepScreenOn,
                deviceInfoMonitorOn = hudProConfig.showDeviceInfoMonitor,
                cpsMonitorOn = hudProConfig.showCpsMonitor,
                onToggleMenu = { showRadialMenu = !showRadialMenu },
                onHome = onHome,
                onSettings = onOpenProSettings,
                onOpenConfigs = {
                    showRadialMenu = false
                    showConfigsDrawer = true
                },
                onEditKeymap = {
                    showRadialMenu = false
                    showAddPalette = true
                },
                onKeymapSettings = {
                    showRadialMenu = false
                    onOpenProSettings()
                },
                onToggleKeyboardTyping = {
                    isKeyboardTypingMode = !isKeyboardTypingMode
                    ioStatusNote = if (isKeyboardTypingMode) "Keyboard Typing Mode: ON" else "Keyboard Typing Mode: OFF"
                },
                onOpenDynamicScenes = {
                    showRadialMenu = false
                    showDynamicScenePopup = true
                },
                onOpenAimCurves = {
                    showRadialMenu = false
                    showFpsConfigDialog = true
                },
                onToggleKeepScreenOn = {
                    val next = !hudProConfig.keepScreenOn
                    onUpdateHudProConfig(hudProConfig.copy(keepScreenOn = next))
                    ioStatusNote = if (next) "Screen hang off (Keep Awake): ON" else "Screen hang off: OFF"
                },
                onToggleCrosshair = {
                    val next = !crosshairConfig.enabled
                    onUpdateCrosshairConfig(crosshairConfig.copy(enabled = next))
                    ioStatusNote = if (next) "Virtual Crosshair: ON" else "Virtual Crosshair: OFF"
                },
                onOpenDoNotDisturb = {
                    showRadialMenu = false
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                },
                onToggleDeviceInfoMonitor = {
                    val next = !hudProConfig.showDeviceInfoMonitor
                    onUpdateHudProConfig(hudProConfig.copy(showDeviceInfoMonitor = next))
                    ioStatusNote = if (next) "Device Info Monitor: ON" else "Device Info Monitor: OFF"
                },
                onOpenResolution = {
                    showRadialMenu = false
                    onOpenCalibration()
                },
                onToggleScreenStretch = {
                    showRadialMenu = false
                    onToggleOrientation()
                },
                onToggleCpsStats = {
                    showRadialMenu = false
                    onOpenCpsStats()
                },
            )
        }

        // 6. Dark Tech Blue Keymap Configs Manager Modal
        if (showConfigsDrawer) {
            ConfigsDrawerPanel(
                officialKeymaps = officialKeymaps,
                myKeymaps = allProfiles,
                activeProfileId = draft?.profileId,
                onSelectOfficial = { template ->
                    onSelectOfficialKeymap(template)
                    showConfigsDrawer = false
                },
                onSelectMyKeymap = { profile ->
                    onSelectProfile(profile)
                    showConfigsDrawer = false
                },
                onDeleteMyKeymap = onDeleteProfile,
                onExportMyKeymap = { profile ->
                    exportPayloadOverride = com.example.core.serialization.ProfileJsonCodec.encode(profile)
                    exportLauncher.launch("${profile.profileId}.json")
                },
                onCreateNew = {
                    onCreateStarterProfile()
                    showConfigsDrawer = false
                },
                onImportJson = {
                    importLauncher.launch(arrayOf("application/json", "text/*"))
                },
                onDone = { showConfigsDrawer = false },
            )
        }
    }

    // Smart WASD Joystick Prompt Dialog (triggered when W, A, S, or D is bound to a newly created Touch component!)
    if (wasdPromptControlId != null) {
        val targetId = wasdPromptControlId!!
        AlertDialog(
            onDismissRequest = { wasdPromptControlId = null },
            containerColor = Color(0xFF0D172B),
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Smart Component Prompt", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Please select the component type you want.\n\nChoose Joystick Component to create a 360° WASD virtual movement ring, or Touch Component for a single key tap.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onConvertToJoystick(targetId)
                        wasdPromptControlId = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D64F2)),
                    modifier = Modifier.testTag("wasd_prompt_joystick_btn"),
                ) {
                    Text("Joystick Component")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { wasdPromptControlId = null },
                    border = BorderStroke(1.dp, EditorTechCyan),
                    modifier = Modifier.testTag("wasd_prompt_touch_btn"),
                ) {
                    Text("Touch Component", color = EditorTechCyan)
                }
            },
        )
    }

    // Dedicated FPS View Configuration Modal (Gear on FPS View component)
    if (showFpsConfigDialog) {
        FpsViewConfigDialog(
            config = fpsViewConfig,
            onDismiss = { showFpsConfigDialog = false },
            onSave = { updated ->
                onUpdateFpsViewConfig(updated)
                ioStatusNote = "FPS View updated (Switch: ${updated.switchViewHotkey}, H:${String.format(Locale.US, "%.1f", updated.horizontalSensitivity)} V:${String.format(Locale.US, "%.1f", updated.verticalSensitivity)})"
                showFpsConfigDialog = false
            },
            onDeleteComponent = {
                selectedControl?.let { onDeleteControl(it.id) }
                showFpsConfigDialog = false
            },
        )
    }

    // Individual Key / Component Configuration Modal (Gear on any placed control)
    if (showInspectorSheet && selectedControl != null) {
        val assessment = inputEngine.assessControl(selectedControl, engineSnapshot)
        val sameKeySiblings = draft?.controls
            ?.filter {
                it.id != selectedControl.id &&
                    it.inputCode.equals(selectedControl.inputCode, ignoreCase = true) &&
                    !it.inputCode.equals("UNBOUND", ignoreCase = true)
            }
            .orEmpty()

        ControlInspectorSheet(
            control = selectedControl,
            sameKeySiblings = sameKeySiblings,
            availableScenes = editorState.availableScenes.filterNot { it == MappingEditorState.SCENE_ALL },
            assessmentReason = assessment.reason,
            assessmentState = assessment.state,
            onNudge = { dx, dy -> onNudgeControl(selectedControl.id, dx, dy) },
            onDismiss = { showInspectorSheet = false },
            onSaveControl = { updated ->
                onUpdateControl(updated)
                showInspectorSheet = false
            },
            onDeleteControl = {
                onDeleteControl(selectedControl.id)
                showInspectorSheet = false
            },
        )
    }

    if (showAddSceneDialog) {
        AlertDialog(
            onDismissRequest = { showAddSceneDialog = false },
            title = { Text("New Dynamic Keymap Scene") },
            text = {
                OutlinedTextField(
                    value = newSceneNameInput,
                    onValueChange = { newSceneNameInput = it },
                    label = { Text("Scene name (e.g. Driving, Sniping)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    onAddCustomScene(newSceneNameInput)
                    showAddSceneDialog = false
                    showDynamicScenePopup = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showAddSceneDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset Keymap?") },
            text = { Text("Clear all control components on the canvas? You can tap Undo before saving.") },
            confirmButton = {
                Button(onClick = {
                    onResetLayout()
                    showResetConfirm = false
                }) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
            },
        )
    }

    editorState.pendingConflict?.let { conflict ->
        AlertDialog(
            onDismissRequest = { onResolveConflict(null) },
            title = { Text("Profile ID Conflict") },
            text = {
                Text("A profile with ID '${conflict.incomingProfile.profileId}' already exists. Keep both or replace?")
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onResolveConflict(ImportConflictStrategy.KEEP_BOTH) }) {
                        Text("Keep Both")
                    }
                    Button(onClick = { onResolveConflict(ImportConflictStrategy.REPLACE) }) {
                        Text("Replace")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { onResolveConflict(null) }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun HudBarAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(18.dp))
        Text(label, color = Color.White, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun PaletteComponentTile(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(68.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = label, tint = EditorTechCyan, modifier = Modifier.size(24.dp))
        Text(
            text = label,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ControlInspectorSheet(
    control: ControlMapping,
    sameKeySiblings: List<ControlMapping>,
    availableScenes: List<String>,
    assessmentReason: String,
    assessmentState: CapabilityState,
    onNudge: (Float, Float) -> Unit,
    onDismiss: () -> Unit,
    onSaveControl: (ControlMapping) -> Unit,
    onDeleteControl: () -> Unit,
) {
    val novaColors = LocalNovaColors.current
    var name by remember(control.id) { mutableStateOf(control.name) }
    var inputCode by remember(control.id) { mutableStateOf(control.inputCode) }
    var inputDevice by remember(control.id) { mutableStateOf(control.inputDevice) }
    var actionType by remember(control.id) { mutableStateOf(control.actionType) }
    var behaviorSpec by remember(control.id) { mutableStateOf(ControlBehaviorSpec.decode(control.holdBehavior)) }
    var recoilSpeed by remember(control.id) {
        mutableStateOf(
            control.holdBehavior.split("|")
                .firstOrNull { it.startsWith("recoil=") }
                ?.removePrefix("recoil=")
                ?.toFloatOrNull() ?: 0f,
        )
    }
    var recoilDelayMs by remember(control.id) {
        mutableStateOf(
            control.holdBehavior.split("|")
                .firstOrNull { it.startsWith("recoilDelay=") }
                ?.removePrefix("recoilDelay=")
                ?.toIntOrNull() ?: 80,
        )
    }
    var macroSteps by remember(control.id) {
        mutableStateOf(
            control.holdBehavior.split("|")
                .firstOrNull { it.startsWith("macro=") }
                ?.removePrefix("macro=")
                ?.split(";")
                ?.filter { it.isNotBlank() }
                .orEmpty()
                .ifEmpty {
                    if (control.type == ControlType.MACRO_COMBO) {
                        listOf("${String.format(Locale.US, "%.2f", control.x)},${String.format(Locale.US, "%.2f", control.y)},60,55")
                    } else {
                        emptyList()
                    }
                },
        )
    }
    var sceneTag by remember(control.id) { mutableStateOf(control.groupId.orEmpty()) }
    var size by remember(control.id) { mutableStateOf(control.width) }
    var sensMult by remember(control.id) { mutableStateOf(control.sensitivityMultiplier) }
    var enabled by remember(control.id) { mutableStateOf(control.enabled) }
    var showKeyCaptureDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("control_inspector_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 28.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Key Configuration", style = MaterialTheme.typography.headlineSmall)
                    CapabilityBadge(state = assessmentState)
                }
            }
            item {
                NovaWarningBanner(
                    title = "Runtime Capability",
                    message = assessmentReason,
                    isInfo = assessmentState == CapabilityState.VERIFIED,
                )
            }
            // Multi-Binding Summary (One Key -> Multiple Screen Spots)
            if (sameKeySiblings.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0x1A0284C7),
                        border = BorderStroke(1.dp, Color(0xFF0284C7)),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                NovaBadge(text = "MULTI-BIND ×${sameKeySiblings.size + 1}", tint = Color(0xFF0284C7))
                                Text("Shared key '${control.inputCode}'", style = MaterialTheme.typography.titleSmall)
                            }
                            Text(
                                text = "Also mapped to: ${sameKeySiblings.joinToString { "${it.name} (${String.format(Locale.US, "%.2f", it.x)}, ${String.format(Locale.US, "%.2f", it.y)})" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = novaColors.textSecondary,
                            )
                        }
                    }
                }
            }
            // Hotkey + Modify Button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = inputCode,
                        onValueChange = { inputCode = it },
                        label = { Text("Hotkey (Multi-Bind Supported)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = { showKeyCaptureDialog = true },
                        modifier = Modifier.testTag("inspector_capture_key_button"),
                    ) { Text("Modify") }
                }
            }
            // Types Selector: Press, Tap, Rapid Tap, Sweep to Tap, 1D Trigger, Hold
            item {
                Text("Types", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ControlTriggerType.entries) { type ->
                        FilterChip(
                            selected = behaviorSpec.triggerType == type,
                            onClick = { behaviorSpec = behaviorSpec.copy(triggerType = type) },
                            label = { Text(type.label) },
                            modifier = Modifier.testTag("trigger_type_${type.wire}"),
                        )
                    }
                }
            }
            // Ergonomic Tap Duration & Interval sliders when Rapid Tap is selected
            if (behaviorSpec.triggerType == ControlTriggerType.RAPID_TAP) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = novaColors.surfaceElevated,
                        border = BorderStroke(1.dp, novaColors.border),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("Rapid Tap Ergonomic Timing", style = MaterialTheme.typography.titleSmall)
                            Text("Tap Duration: ${behaviorSpec.tapDurationMs} ms", style = MaterialTheme.typography.bodySmall)
                            Slider(
                                value = behaviorSpec.tapDurationMs.toFloat(),
                                onValueChange = { behaviorSpec = behaviorSpec.copy(tapDurationMs = it.roundToInt()) },
                                valueRange = ControlBehaviorSpec.MIN_SAFE_MS.toFloat()..300f,
                            )
                            Text("Tap Interval: ${behaviorSpec.tapIntervalMs} ms", style = MaterialTheme.typography.bodySmall)
                            Slider(
                                value = behaviorSpec.tapIntervalMs.toFloat(),
                                onValueChange = { behaviorSpec = behaviorSpec.copy(tapIntervalMs = it.roundToInt()) },
                                valueRange = ControlBehaviorSpec.MIN_SAFE_MS.toFloat()..400f,
                            )
                            Text(
                                text = "Minimum ${ControlBehaviorSpec.MIN_SAFE_MS} ms ergonomic floor enforced for OS stability and fair play.",
                                style = MaterialTheme.typography.labelSmall,
                                color = novaColors.textSecondary,
                            )
                        }
                    }
                }
            }
            // Additional Flags: Reset Controlling View Finger, Reset Joystick, Switch Mouse Display State
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = novaColors.surfaceElevated,
                    border = BorderStroke(1.dp, novaColors.border),
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text("Additional Flags", style = MaterialTheme.typography.titleSmall)
                        InspectorSwitchRow("Reset Controlling View Finger", behaviorSpec.resetViewFinger) {
                            behaviorSpec = behaviorSpec.copy(resetViewFinger = it)
                        }
                        InspectorSwitchRow("Reset Joystick", behaviorSpec.resetJoystick) {
                            behaviorSpec = behaviorSpec.copy(resetJoystick = it)
                        }
                        InspectorSwitchRow("Switch Mouse Display State", behaviorSpec.switchMouseDisplay) {
                            behaviorSpec = behaviorSpec.copy(switchMouseDisplay = it)
                        }
                    }
                }
            }
            // Smart Recoil Compensation (Fire / Left-Click Node)
            if (control.type == ControlType.MOUSE_BUTTON || actionType == ActionType.MOUSE_CLICK) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = novaColors.surfaceElevated,
                        border = BorderStroke(1.dp, novaColors.border),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("Smart Recoil Compensation (Fire Node)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Downward Drag Speed: ${recoilSpeed.roundToInt()} px/s ${if (recoilSpeed < 1f) "(OFF)" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Slider(
                                value = recoilSpeed,
                                onValueChange = { recoilSpeed = it },
                                valueRange = 0f..600f,
                            )
                            Text("Activation Delay: $recoilDelayMs ms", style = MaterialTheme.typography.bodySmall)
                            Slider(
                                value = recoilDelayMs.toFloat(),
                                onValueChange = { recoilDelayMs = it.roundToInt() },
                                valueRange = 0f..350f,
                            )
                        }
                    }
                }
            }
            // Macro / Combo Multi-Step Builder
            if (control.type == ControlType.MACRO_COMBO || actionType == ActionType.MACRO_COMBO) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = novaColors.surfaceElevated,
                        border = BorderStroke(1.dp, novaColors.border),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Macro / Combo Steps (${macroSteps.size})", style = MaterialTheme.typography.titleSmall)
                                TextButton(
                                    onClick = {
                                        val nextX = (control.x + (macroSteps.size * 0.03f)).coerceIn(0.05f, 0.95f)
                                        val nextY = (control.y - (macroSteps.size * 0.02f)).coerceIn(0.05f, 0.95f)
                                        macroSteps = macroSteps + "${String.format(Locale.US, "%.2f", nextX)},${String.format(Locale.US, "%.2f", nextY)},75,55"
                                    },
                                ) { Text("+ Add Step") }
                            }
                            macroSteps.forEachIndexed { idx, step ->
                                val parts = step.split(",")
                                val sx = parts.getOrNull(0) ?: "0.50"
                                val sy = parts.getOrNull(1) ?: "0.50"
                                val delayMs = parts.getOrNull(2) ?: "60"
                                val holdMs = parts.getOrNull(3) ?: "55"
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "#${idx + 1}: Tap($sx, $sy) · Wait ${delayMs}ms · Hold ${holdMs}ms",
                                        style = NovaMonoSmall,
                                        color = novaColors.cyan,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (macroSteps.size > 1) {
                                        IconButton(
                                            onClick = {
                                                macroSteps = macroSteps.filterIndexed { i, _ -> i != idx }
                                            },
                                            modifier = Modifier.size(28.dp),
                                        ) {
                                            Icon(Icons.Outlined.Delete, contentDescription = "Remove step", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            // Smart Cast / MOBA Skill Info
            if (control.type == ControlType.MOBA_SMART_CAST || actionType == ActionType.MOBA_SMART_CAST) {
                item {
                    NovaWarningBanner(
                        title = "MOBA Smart Cast Active",
                        message = "Pressing '${inputCode}' holds this skill button and drags outward along your live mouse cursor direction using the Button Size slider as cast radius.",
                        isInfo = true,
                    )
                }
            }
            // Smart Adjust 4-way Micro-Nudge Bar (0.005 precision)
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = novaColors.surfaceElevated,
                    border = BorderStroke(1.dp, novaColors.border),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Smart Adjust Position", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "X: ${String.format(Locale.US, "%.3f", control.x)} · Y: ${String.format(Locale.US, "%.3f", control.y)}",
                                style = NovaMonoSmall,
                                color = novaColors.textSecondary,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            OutlinedButton(onClick = { onNudge(-0.005f, 0f) }) {
                                Icon(Icons.Outlined.KeyboardArrowLeft, contentDescription = "Move left")
                            }
                            OutlinedButton(onClick = { onNudge(0f, -0.005f) }) {
                                Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Move up")
                            }
                            OutlinedButton(onClick = { onNudge(0f, 0.005f) }) {
                                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Move down")
                            }
                            OutlinedButton(onClick = { onNudge(0.005f, 0f) }) {
                                Icon(Icons.Outlined.KeyboardArrowRight, contentDescription = "Move right")
                            }
                        }
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            // Dynamic Keymap Scene Tag
            item {
                Text("Dynamic Keymap Scene", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = sceneTag.isBlank(),
                            onClick = { sceneTag = "" },
                            label = { Text("Always (All)") },
                        )
                    }
                    items(availableScenes) { scene ->
                        FilterChip(
                            selected = sceneTag.equals(scene, ignoreCase = true),
                            onClick = { sceneTag = scene },
                            label = { Text(scene) },
                        )
                    }
                }
            }
            item {
                Text("Action Type", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ActionType.entries) { act ->
                        FilterChip(
                            selected = actionType == act,
                            onClick = { actionType = act },
                            label = { Text(act.label) },
                        )
                    }
                }
            }
            item {
                Column {
                    Text("Button Size: ${(size * 100).roundToInt()}%", style = MaterialTheme.typography.bodySmall)
                    Slider(value = size, onValueChange = { size = it }, valueRange = 0.04f..0.30f)
                }
            }
            item {
                Column {
                    Text("Sensitivity: ${String.format(Locale.US, "%.2fx", sensMult)}", style = MaterialTheme.typography.bodySmall)
                    Slider(value = sensMult, onValueChange = { sensMult = it }, valueRange = 0.2f..3.0f)
                }
            }
            item {
                InspectorSwitchRow("Enabled", enabled) { enabled = it }
            }
            item {
                HorizontalDivider(color = novaColors.border.copy(alpha = 0.6f))
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(onClick = onDeleteControl, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Delete, contentDescription = null, tint = novaColors.error, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete", color = novaColors.error)
                    }
                    Button(
                        onClick = {
                            val encodedBehavior = buildString {
                                append(behaviorSpec.encode())
                                if (recoilSpeed >= 1f) {
                                    append("|recoil=${recoilSpeed.roundToInt()}|recoilDelay=$recoilDelayMs")
                                }
                                if (macroSteps.isNotEmpty() && (control.type == ControlType.MACRO_COMBO || actionType == ActionType.MACRO_COMBO)) {
                                    append("|macro=${macroSteps.joinToString(";")}")
                                }
                            }
                            onSaveControl(
                                control.copy(
                                    name = name.trim().ifBlank { control.name },
                                    inputCode = inputCode.trim().ifBlank { "UNBOUND" },
                                    inputDevice = inputDevice,
                                    actionType = actionType,
                                    holdBehavior = encodedBehavior,
                                    groupId = sceneTag.trim().ifBlank { null },
                                    width = size,
                                    height = size,
                                    sensitivityMultiplier = sensMult,
                                    enabled = enabled,
                                ),
                            )
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("Apply") }
                }
            }
        }
    }

    if (showKeyCaptureDialog) {
        val focusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
        AlertDialog(
            onDismissRequest = { showKeyCaptureDialog = false },
            title = { Text("Press a Physical Key") },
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
                                inputCode = label
                                inputDevice = InputSourceType.KEYBOARD
                                showKeyCaptureDialog = false
                                true
                            } else {
                                false
                            }
                        },
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Press any key on your USB/Bluetooth keyboard now, or choose a mouse button below. You can bind the same key to multiple screen spots.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("Mouse-L", "Mouse-R", "Mouse-M", "Scroll-Up", "Scroll-Dn", "View")) { preset ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        inputCode = preset
                                        inputDevice = InputSourceType.MOUSE
                                        showKeyCaptureDialog = false
                                    },
                                    label = { Text(preset) },
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showKeyCaptureDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun InspectorSwitchRow(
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
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
