package com.example.service.overlay

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.NovaApplication
import com.example.R
import com.example.adb.PairingResult
import com.example.core.datastore.CrosshairConfig
import com.example.core.datastore.CrosshairStyle
import com.example.core.model.ControlMapping
import com.example.core.model.ControlType
import com.example.core.model.InputSourceType
import com.example.core.model.KeymapProfile
import com.example.core.serialization.ProfileJsonCodec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

/**
 * GG Mouse Pro–style WindowManager Overlay Service (`SYSTEM_ALERT_WINDOW`, Foreground Service `specialUse`):
 *
 * 1. **Game-Only Auto-Show / Auto-Hide**: By default (`gameOnlyOverlayMode = true`), the floating
 *    app-icon FAB and keymaps appear ONLY while a launched game is in the foreground and auto-hide
 *    immediately when returning to Home, Recents, or Nova Keymapper.
 * 2. **Live Edit Mode over Any Game**:
 *    - **Tap any empty space** on the screen to spawn a new key right at that exact `(X, Y)` coordinate
 *      and immediately bind a physical key/mouse button (with Smart `WASD -> Joystick vs Touch` prompt).
 *    - **Direct Red `✕` Close Badge** on every keymap icon for 1-tap instant deletion, plus a cyan `⚙`
 *      config badge on the bottom-right corner for live key rebinding, resizing, and recoil tuning.
 * 3. **Curved Radial Sidebar Menu**: Core Controls (`Edit Overlay`, `Barrel Control`, `Pointer Lock`,
 *    `Keyboard Typing / Suspend`, `Hide Keys`, `Save Profile`), Utility Page (`Screen hang off`,
 *    `Virtual crosshair`, `Do Not Disturb`, `Device monitor`, `Resolution`, `CPS Stats`, `1-Click Daemon`),
 *    plus live Overlay Opacity Slider.
 * 4. **Barrel Control (Recoil Compensation Studio)**: Live floating recoil presets (`Off`, `AR Spray`,
 *    `SMG Close`, `DMR Burst`) + vertical pull speed & delay sliders pushed straight to UID 2000 daemon.
 * 5. **First-Time Wireless Pairing Helper Card**: Compact floating input card over Developer Options.
 */
class FloatingToolbarService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var windowManager: WindowManager? = null
    private var fabView: View? = null
    private var fabParams: WindowManager.LayoutParams? = null

    private var radialView: View? = null
    private var radialParams: WindowManager.LayoutParams? = null

    private var editBackdropView: View? = null
    private var editBackdropParams: WindowManager.LayoutParams? = null

    private var editBarView: View? = null
    private var editBarParams: WindowManager.LayoutParams? = null

    private var keyBindBarView: View? = null
    private var keyBindBarParams: WindowManager.LayoutParams? = null

    private var nodeConfigView: View? = null
    private var nodeConfigParams: WindowManager.LayoutParams? = null

    private var barrelPanelView: View? = null
    private var barrelPanelParams: WindowManager.LayoutParams? = null

    private var pairingHelperView: View? = null
    private var pairingHelperParams: WindowManager.LayoutParams? = null

    private var crosshairView: FloatingCrosshairView? = null
    private var crosshairParams: WindowManager.LayoutParams? = null

    private var infoPillView: TextView? = null
    private var infoPillParams: WindowManager.LayoutParams? = null

    private data class AttachedNodeView(
        val controlId: String,
        val view: View,
        val params: WindowManager.LayoutParams,
    )

    private val nodeViews = mutableListOf<AttachedNodeView>()
    private var loadedProfile: KeymapProfile? = null
    private var selectedNodeId: String? = null
    private var pendingBindNodeId: String? = null

    // GG Mouse Pro Game-Only Visibility State
    private var gameOnlyOverlayMode = true
    private var targetGamePackage: String? = null
    private val allowedGamePackages = mutableSetOf<String>()
    private var isOverlayCurrentlyVisible = true
    private var userPressedHomeOrRecents = false
    private var visibilityWatcherJob: Job? = null
    private var hostForegroundCollectorJob: Job? = null
    private var systemDialogReceiverRegistered = false

    private var isRadialOpen = false
    private var isEditMode = false
    private var hideKeysInGameplay = false
    private var overlayOpacity: Float = 0.72f
    private var radialPage = 0
    private var isKeyboardTypingMode = false
    private var isPointerLocked = false
    private var keepScreenOn = false
    private var showDeviceInfoMonitor = false
    private var barrelRecoilSpeedPxPerSec: Float = 0f
    private var barrelRecoilDelayMs: Int = 80
    private var activeProfileName = "Nova HUD"
    private var backendStatusLabel = "LIMITED"
    private var crosshairConfig = CrosshairConfig()

    private val systemDialogsReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_CLOSE_SYSTEM_DIALOGS && gameOnlyOverlayMode) {
                val reason = intent.getStringExtra("reason").orEmpty()
                if (reason == "homekey" || reason == "recentapps" || reason == "fs_gesture") {
                    userPressedHomeOrRecents = true
                    setOverlayVisible(false)
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            _isRunning.value = false
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundSafely()
        windowManager = windowManager ?: (getSystemService(Context.WINDOW_SERVICE) as? WindowManager)

        if (intent?.action == ACTION_SHOW_PAIRING_HELPER) {
            showFloatingPairingHelper()
            _isRunning.value = true
            return START_NOT_STICKY
        }

        activeProfileName = intent?.getStringExtra(EXTRA_PROFILE_NAME)?.ifBlank { "Nova HUD" } ?: activeProfileName
        backendStatusLabel = intent?.getStringExtra(EXTRA_BACKEND_STATUS)?.ifBlank { "LIMITED" } ?: backendStatusLabel
        if (intent != null && intent.hasExtra(EXTRA_OVERLAY_OPACITY)) {
            overlayOpacity = intent.getFloatExtra(EXTRA_OVERLAY_OPACITY, overlayOpacity).coerceIn(0f, 1f)
        }
        if (intent != null && intent.hasExtra(EXTRA_SHOW_PERF)) {
            showDeviceInfoMonitor = intent.getBooleanExtra(EXTRA_SHOW_PERF, showDeviceInfoMonitor)
        }
        if (intent != null && intent.hasExtra(EXTRA_KEEP_SCREEN_ON)) {
            keepScreenOn = intent.getBooleanExtra(EXTRA_KEEP_SCREEN_ON, keepScreenOn)
        }
        if (intent != null && intent.hasExtra(EXTRA_GAME_ONLY_MODE)) {
            gameOnlyOverlayMode = intent.getBooleanExtra(EXTRA_GAME_ONLY_MODE, true)
        }
        if (intent != null && intent.hasExtra(EXTRA_BARREL_SPEED)) {
            barrelRecoilSpeedPxPerSec = intent.getFloatExtra(EXTRA_BARREL_SPEED, barrelRecoilSpeedPxPerSec).coerceIn(0f, 1200f)
        }
        if (intent != null && intent.hasExtra(EXTRA_BARREL_DELAY_MS)) {
            barrelRecoilDelayMs = intent.getIntExtra(EXTRA_BARREL_DELAY_MS, barrelRecoilDelayMs).coerceIn(0, 1000)
        }

        val incomingTargetPkg = intent?.getStringExtra(EXTRA_TARGET_GAME_PACKAGE)?.trim()
        if (!incomingTargetPkg.isNullOrBlank()) {
            targetGamePackage = incomingTargetPkg
            allowedGamePackages.add(incomingTargetPkg)
            userPressedHomeOrRecents = false
        }
        val incomingAllowed = intent?.getStringArrayListExtra(EXTRA_ALLOWED_GAME_PACKAGES)
        if (!incomingAllowed.isNullOrEmpty()) {
            allowedGamePackages.clear()
            allowedGamePackages.addAll(incomingAllowed.filter { it.isNotBlank() })
            targetGamePackage?.let { allowedGamePackages.add(it) }
        }

        if (intent != null && intent.hasExtra(EXTRA_CROSSHAIR_ENABLED)) {
            val styleName = intent.getStringExtra(EXTRA_CROSSHAIR_STYLE) ?: crosshairConfig.style.name
            val style = runCatching { CrosshairStyle.valueOf(styleName) }.getOrDefault(CrosshairStyle.CIRCLE_DOT)
            crosshairConfig = CrosshairConfig(
                enabled = intent.getBooleanExtra(EXTRA_CROSSHAIR_ENABLED, false),
                showInOverlay = intent.getBooleanExtra(EXTRA_CROSSHAIR_ENABLED, false),
                style = style,
                colorArgb = intent.getLongExtra(EXTRA_CROSSHAIR_COLOR, 0xFF00D2FF),
                sizeDp = intent.getFloatExtra(EXTRA_CROSSHAIR_SIZE, 24f),
                thicknessDp = intent.getFloatExtra(EXTRA_CROSSHAIR_THICKNESS, 2.2f),
                gapDp = intent.getFloatExtra(EXTRA_CROSSHAIR_GAP, 4f),
                opacity = intent.getFloatExtra(EXTRA_CROSSHAIR_OPACITY, 0.90f),
                offsetX = intent.getIntExtra(EXTRA_CROSSHAIR_OFFSET_X, 0),
                offsetY = intent.getIntExtra(EXTRA_CROSSHAIR_OFFSET_Y, 0),
            )
        }

        val rawProfileJson = intent?.getStringExtra(EXTRA_PROFILE_JSON)
        if (!rawProfileJson.isNullOrBlank()) {
            val decoded = ProfileJsonCodec.decode(rawProfileJson)
            if (decoded is ProfileJsonCodec.ParseResult.Success) {
                loadedProfile = decoded.profile
            }
        }

        if (fabView == null) {
            attachFloatingFab()
        } else {
            updateFabWindowFlags()
        }

        registerSystemDialogReceiverIfNeeded()
        startGameVisibilityWatchers()

        // Immediately evaluate visibility so overlay never lingers inside Nova Keymapper when game-only mode is ON
        val initialVisible = !gameOnlyOverlayMode ||
            (!NovaApplication.isHostAppInForeground.value && !userPressedHomeOrRecents && targetGamePackage != null)
        setOverlayVisible(initialVisible)

        if (isOverlayCurrentlyVisible) {
            rebuildMappedNodesOverlay()
            syncCrosshairOverlay()
            syncDeviceInfoPill()
            if (isRadialOpen) rebuildRadialMenu()
        }

        _isRunning.value = true
        return START_NOT_STICKY
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // Game-Only Auto-Show & Auto-Hide Engine (Matches GG Mouse Pro)
    // ─────────────────────────────────────────────────────────────────────────────

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    private fun registerSystemDialogReceiverIfNeeded() {
        if (systemDialogReceiverRegistered) return
        val filter = IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(systemDialogsReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                registerReceiver(systemDialogsReceiver, filter)
            }
            systemDialogReceiverRegistered = true
        }
    }

    private fun startGameVisibilityWatchers() {
        if (hostForegroundCollectorJob == null) {
            hostForegroundCollectorJob = serviceScope.launch {
                NovaApplication.isHostAppInForeground.collect { hostInForeground ->
                    if (!gameOnlyOverlayMode) {
                        setOverlayVisible(true)
                    } else if (hostInForeground) {
                        setOverlayVisible(false)
                    } else if (!userPressedHomeOrRecents && targetGamePackage != null) {
                        // Left Nova Keymapper straight into a launched game
                        setOverlayVisible(true)
                    }
                }
            }
        }

        if (visibilityWatcherJob == null) {
            visibilityWatcherJob = serviceScope.launch {
                val app = application as? NovaApplication
                while (isActive) {
                    if (!gameOnlyOverlayMode) {
                        setOverlayVisible(true)
                    } else {
                        val hostInFg = NovaApplication.isHostAppInForeground.value
                        if (hostInFg) {
                            setOverlayVisible(false)
                        } else {
                            val daemonFgPkg = withContext(Dispatchers.IO) {
                                app?.container?.adbActivator?.daemonClient?.getForegroundPackage()
                            }
                            if (!daemonFgPkg.isNullOrBlank()) {
                                val isTargetGame = daemonFgPkg != packageName &&
                                    (daemonFgPkg == targetGamePackage || daemonFgPkg in allowedGamePackages)
                                if (isTargetGame) {
                                    userPressedHomeOrRecents = false
                                    setOverlayVisible(true)
                                } else {
                                    setOverlayVisible(false)
                                }
                            } else {
                                // Fallback when UID 2000 daemon isn't active: show only when game was launched and Home wasn't pressed
                                val shouldShow = !userPressedHomeOrRecents && targetGamePackage != null
                                setOverlayVisible(shouldShow)
                            }
                        }
                    }
                    delay(800L)
                }
            }
        }
    }

    private fun setOverlayVisible(visible: Boolean) {
        if (isOverlayCurrentlyVisible == visible && fabView?.visibility == (if (visible) View.VISIBLE else View.GONE)) {
            return
        }
        isOverlayCurrentlyVisible = visible
        val vis = if (visible) View.VISIBLE else View.GONE
        fabView?.visibility = vis
        crosshairView?.visibility = vis
        infoPillView?.visibility = vis
        nodeViews.forEach { it.view.visibility = vis }

        if (!visible) {
            // Close any expanded edit/menu/config windows cleanly when leaving the game
            if (isEditMode) {
                isEditMode = false
                detachEditBackdrop()
                detachLiveEditBar()
                detachKeyBindBar()
                detachNodeConfig()
            }
            if (isRadialOpen) {
                isRadialOpen = false
                detachRadialMenu()
            }
            detachBarrelPanel()
        } else {
            rebuildMappedNodesOverlay()
            syncCrosshairOverlay()
            syncDeviceInfoPill()
        }
    }

    private fun startForegroundSafely() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                FGS_CHANNEL_ID,
                "Nova Keymapper Floating HUD",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Keeps the floating keymapping HUD ready when games are open."
            }
            nm?.createNotificationChannel(channel)
        }

        val openAppIntent = PendingIntent.getActivity(
            this,
            3001,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            this,
            3002,
            Intent(this, FloatingToolbarService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val modeHint = if (gameOnlyOverlayMode) "Game-Only Auto-Hide" else "Always Visible"
        val notification = NotificationCompat.Builder(this, FGS_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Nova Keymapper HUD · $activeProfileName")
            .setContentText("$modeHint ($backendStatusLabel) · Tap to open dashboard")
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(0, "Stop HUD", stopIntent)
            .build()

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    FGS_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(FGS_NOTIFICATION_ID, notification)
            }
        }
    }

    private fun overlayWindowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun baseOverlayFlags(touchable: Boolean = true, focusable: Boolean = false): Int {
        var flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        if (!focusable) {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        if (!touchable) {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        if (keepScreenOn) {
            flags = flags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        }
        return flags
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // Edit Mode Empty-Space Tap Backdrop (Click Any Empty Space -> Add New Key!)
    // ─────────────────────────────────────────────────────────────────────────────

    private fun detachEditBackdrop() {
        editBackdropView?.let { v -> runCatching { windowManager?.removeView(v) } }
        editBackdropView = null
        editBackdropParams = null
    }

    private fun attachEditBackdrop() {
        val wm = windowManager ?: return
        detachEditBackdrop()

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayWindowType(),
            baseOverlayFlags(touchable = true, focusable = false),
            PixelFormat.TRANSLUCENT,
        )
        editBackdropParams = params

        val backdrop = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#38061024"))
            val hintPill = TextView(this@FloatingToolbarService).apply {
                text = "Tap any empty spot to add a key · Tap ✕ on any icon to remove · Drag to move"
                setTextColor(Color.parseColor("#FF00D2FF"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setPadding(dp(12), dp(6), dp(12), dp(6))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#CC081326"))
                    cornerRadius = dp(16).toFloat()
                    setStroke(dp(1), Color.parseColor("#8800D2FF"))
                }
            }
            addView(
                hintPill,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
                ).apply { bottomMargin = dp(18) },
            )
        }

        var downX = 0f
        var downY = 0f
        backdrop.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val moved = abs(event.rawX - downX) > dp(12) || abs(event.rawY - downY) > dp(12)
                    if (!moved) {
                        val dm = resources.displayMetrics
                        val screenW = dm.widthPixels.toFloat().coerceAtLeast(320f)
                        val screenH = dm.heightPixels.toFloat().coerceAtLeast(320f)
                        val nx = (event.rawX / screenW).coerceIn(0.04f, 0.96f)
                        val ny = (event.rawY / screenH).coerceIn(0.06f, 0.94f)
                        addOverlayNodeAt(ControlType.TAP_POINT, "Touch", "?", nx, ny, promptKeyBind = true)
                    }
                    true
                }
                else -> false
            }
        }

        editBackdropView = backdrop
        runCatching { wm.addView(backdrop, params) }
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // Interactive Mapping Node Layer (Direct Red ✕ Close + ⚙ Config on Every Icon)
    // ─────────────────────────────────────────────────────────────────────────────

    private fun detachMappedNodes() {
        val wm = windowManager ?: return
        nodeViews.forEach { runCatching { wm.removeView(it.view) } }
        nodeViews.clear()
    }

    private fun rebuildMappedNodesOverlay() {
        val wm = windowManager ?: return
        detachMappedNodes()

        if (!isOverlayCurrentlyVisible) return
        val profile = loadedProfile ?: return
        if (!isEditMode && (hideKeysInGameplay || overlayOpacity <= 0.02f)) return

        val dm = resources.displayMetrics
        val screenW = dm.widthPixels.toFloat().coerceAtLeast(320f)
        val screenH = dm.heightPixels.toFloat().coerceAtLeast(320f)

        profile.controls.filter { it.enabled }.forEach { ctrl ->
            val diameterPx = (ctrl.width * screenH).toInt().coerceIn(dp(44), dp(148))
            val badgePaddingPx = if (isEditMode) dp(18) else 0
            val containerPx = diameterPx + badgePaddingPx
            val leftPx = (ctrl.x * screenW - containerPx / 2f).toInt().coerceIn(0, (screenW - containerPx).toInt().coerceAtLeast(0))
            val topPx = (ctrl.y * screenH - containerPx / 2f).toInt().coerceIn(0, (screenH - containerPx).toInt().coerceAtLeast(0))

            // Passthrough gameplay mode uses FLAG_NOT_TOUCHABLE | FLAG_NOT_FOCUSABLE;
            // Edit mode omits FLAG_NOT_TOUCHABLE so every node is draggable + closeable right over the game.
            val params = WindowManager.LayoutParams(
                containerPx,
                containerPx,
                overlayWindowType(),
                baseOverlayFlags(touchable = isEditMode, focusable = false),
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = leftPx
                y = topPx
            }

            val isSelected = isEditMode && ctrl.id == selectedNodeId
            val isPending = isEditMode && ctrl.id == pendingBindNodeId
            val nodeView = createNodeContainerView(
                ctrl = ctrl,
                diameterPx = diameterPx,
                selected = isSelected,
                pendingBind = isPending,
                params = params,
                screenW = screenW,
                screenH = screenH,
                containerPx = containerPx,
            ).apply {
                alpha = if (isEditMode) 0.96f else overlayOpacity
                visibility = if (isOverlayCurrentlyVisible) View.VISIBLE else View.GONE
            }

            runCatching {
                wm.addView(nodeView, params)
                nodeViews.add(AttachedNodeView(ctrl.id, nodeView, params))
            }
        }
    }

    private fun createNodeContainerView(
        ctrl: ControlMapping,
        diameterPx: Int,
        selected: Boolean,
        pendingBind: Boolean,
        params: WindowManager.LayoutParams,
        screenW: Float,
        screenH: Float,
        containerPx: Int,
    ): View {
        val isFreeLook = ctrl.name.contains("Free Look", ignoreCase = true) || ctrl.id.contains("free_look", ignoreCase = true)
        val accentHex = when {
            pendingBind -> "#FFFFD600"
            isFreeLook -> "#FF00E5FF"
            ctrl.type == ControlType.WASD_MOVEMENT || ctrl.type == ControlType.JOYSTICK_REGION -> "#FF00E676"
            ctrl.type == ControlType.CAMERA_LOOK_EXPERIMENTAL -> "#FFFFC400"
            ctrl.type == ControlType.MOUSE_BUTTON -> "#FFFF5252"
            ctrl.type == ControlType.MACRO_COMBO -> "#FFB388FF"
            ctrl.type == ControlType.MOBA_SMART_CAST -> "#FF00E5FF"
            else -> "#FF00D2FF"
        }
        val fillHex = when {
            pendingBind -> "#66FFD600"
            isFreeLook -> "#4400E5FF"
            ctrl.type == ControlType.WASD_MOVEMENT || ctrl.type == ControlType.JOYSTICK_REGION -> "#4400E676"
            ctrl.type == ControlType.CAMERA_LOOK_EXPERIMENTAL -> "#44FFC400"
            ctrl.type == ControlType.MOUSE_BUTTON -> "#55FF5252"
            ctrl.type == ControlType.MACRO_COMBO -> "#55B388FF"
            ctrl.type == ControlType.MOBA_SMART_CAST -> "#4400E5FF"
            else -> "#6612244A"
        }

        val container = FrameLayout(this)

        val circleView = TextView(this).apply {
            text = when {
                isFreeLook -> "👁\n${shortKeyLabel(ctrl.inputCode)}"
                ctrl.type == ControlType.WASD_MOVEMENT || ctrl.type == ControlType.JOYSTICK_REGION -> "W\nA  D\nS"
                ctrl.type == ControlType.CAMERA_LOOK_EXPERIMENTAL -> "⌖\nAIM"
                ctrl.type == ControlType.MOBA_SMART_CAST -> "◎\n${shortKeyLabel(ctrl.inputCode)}"
                ctrl.type == ControlType.MACRO_COMBO -> "⚡\n${shortKeyLabel(ctrl.inputCode)}"
                else -> shortKeyLabel(ctrl.inputCode)
            }
            gravity = Gravity.CENTER
            setTextColor(if (pendingBind) Color.parseColor("#FFFFD600") else Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (ctrl.type == ControlType.WASD_MOVEMENT) 10f else 11.5f)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(fillHex))
                setStroke(
                    dp(if (selected || pendingBind) 3 else 2),
                    if (selected) Color.WHITE else Color.parseColor(accentHex),
                )
            }
        }
        container.addView(
            circleView,
            FrameLayout.LayoutParams(diameterPx, diameterPx, Gravity.CENTER),
        )

        if (isEditMode) {
            attachNodeDragListener(
                dragTarget = circleView,
                windowRoot = container,
                params = params,
                control = ctrl,
                screenW = screenW,
                screenH = screenH,
                containerPx = containerPx,
            )

            // Red ✕ Close/Delete Button directly on top-right corner of EVERY keymap icon (GG Mouse Pro style)
            val closeSize = dp(22)
            val closeBadge = TextView(this).apply {
                text = "✕"
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#FFEF4444"))
                    setStroke(dp(1), Color.WHITE)
                }
                setOnClickListener {
                    deleteOverlayNode(ctrl.id)
                }
            }
            container.addView(
                closeBadge,
                FrameLayout.LayoutParams(closeSize, closeSize, Gravity.TOP or Gravity.END),
            )

            // Blue/Cyan ⚙ Quick Config Button on bottom-right corner
            val gearSize = dp(22)
            val gearBadge = TextView(this).apply {
                text = "⚙"
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#FF1D64F2"))
                    setStroke(dp(1), Color.parseColor("#FF00D2FF"))
                }
                setOnClickListener {
                    selectedNodeId = ctrl.id
                    showFloatingNodeConfig(ctrl)
                }
            }
            container.addView(
                gearBadge,
                FrameLayout.LayoutParams(gearSize, gearSize, Gravity.BOTTOM or Gravity.END),
            )
        }

        return container
    }

    private fun deleteOverlayNode(controlId: String) {
        loadedProfile = loadedProfile?.let { p ->
            p.copy(controls = p.controls.filterNot { it.id == controlId })
        }
        if (selectedNodeId == controlId) selectedNodeId = null
        if (pendingBindNodeId == controlId) {
            pendingBindNodeId = null
            detachKeyBindBar()
        }
        detachNodeConfig()
        rebuildMappedNodesOverlay()
    }

    private fun shortKeyLabel(raw: String): String = raw
        .removePrefix("KEY_")
        .replace("MOUSE_LEFT", "LMB")
        .replace("MOUSE_RIGHT", "RMB")
        .replace("MOUSE_MIDDLE", "MMB")
        .replace("ALT_LEFT", "ALT")
        .replace("SHIFT_LEFT", "SHF")
        .replace("SPACE", "SPC")
        .take(5)
        .ifBlank { "?" }

    private fun attachNodeDragListener(
        dragTarget: View,
        windowRoot: View,
        params: WindowManager.LayoutParams,
        control: ControlMapping,
        screenW: Float,
        screenH: Float,
        containerPx: Int,
    ) {
        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        dragTarget.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    selectedNodeId = control.id
                    initX = params.x
                    initY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 6 || abs(dy) > 6) moved = true
                    params.x = (initX + dx).coerceIn(0, (screenW - containerPx).toInt().coerceAtLeast(0))
                    params.y = (initY + dy).coerceIn(0, (screenH - containerPx).toInt().coerceAtLeast(0))
                    runCatching { windowManager?.updateViewLayout(windowRoot, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) {
                        val normX = ((params.x + containerPx / 2f) / screenW).coerceIn(0.03f, 0.97f)
                        val normY = ((params.y + containerPx / 2f) / screenH).coerceIn(0.05f, 0.95f)
                        loadedProfile = loadedProfile?.let { prof ->
                            prof.copy(
                                controls = prof.controls.map { c ->
                                    if (c.id == control.id) c.copy(x = normX, y = normY) else c
                                },
                            )
                        }
                        rebuildMappedNodesOverlay()
                    } else {
                        // Tapping a node directly opens the live Key Bind bar to quickly assign/change its key
                        showFloatingKeyBindBar(control.id)
                        rebuildMappedNodesOverlay()
                    }
                    true
                }
                else -> false
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // Floating Key Bind Listener Bar + Smart WASD Joystick Prompt (Over Game)
    // ─────────────────────────────────────────────────────────────────────────────

    private fun detachKeyBindBar() {
        keyBindBarView?.let { v -> runCatching { windowManager?.removeView(v) } }
        keyBindBarView = null
        keyBindBarParams = null
    }

    private fun showFloatingKeyBindBar(controlId: String, askWasdJoystick: Boolean = false) {
        val wm = windowManager ?: return
        detachKeyBindBar()
        pendingBindNodeId = controlId

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            baseOverlayFlags(touchable = true, focusable = true),
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(96)
        }
        keyBindBarParams = params

        val bar = object : LinearLayout(this) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    if (event.keyCode == KeyEvent.KEYCODE_BACK || event.keyCode == KeyEvent.KEYCODE_ESCAPE) {
                        pendingBindNodeId = null
                        detachKeyBindBar()
                        rebuildMappedNodesOverlay()
                        return true
                    }
                    val label = KeyEvent.keyCodeToString(event.keyCode).removePrefix("KEYCODE_")
                    if (label.isNotBlank()) {
                        bindKeyToOverlayNode(controlId, "KEY_$label", InputSourceType.KEYBOARD)
                        return true
                    }
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            orientation = LinearLayout.VERTICAL
            isFocusable = true
            isFocusableInTouchMode = true
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F409152B"))
                cornerRadius = dp(14).toFloat()
                setStroke(dp(2), Color.parseColor("#FFFFD600"))
            }
        }

        if (askWasdJoystick) {
            val prompt = TextView(this).apply {
                text = "W/A/S/D detected — Convert to 360° WASD Joystick or keep Single Touch Key?"
                setTextColor(Color.parseColor("#FFFFD600"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(8), 0, 0)
            }
            row.addView(makeChipButton("360° WASD Joystick", Color.parseColor("#FF69F0AE")) {
                convertOverlayNodeToJoystick(controlId)
                pendingBindNodeId = null
                detachKeyBindBar()
            })
            row.addView(spaceH(8))
            row.addView(makeChipButton("Single Touch Key") {
                pendingBindNodeId = null
                detachKeyBindBar()
                rebuildMappedNodesOverlay()
            })
            bar.addView(prompt)
            bar.addView(row)
        } else {
            val prompt = TextView(this).apply {
                text = "Press any physical key on keyboard/mouse, or tap quick-bind:"
                setTextColor(Color.parseColor("#FFFFD600"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            }
            val scroll = HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                setPadding(0, dp(6), 0, 0)
            }
            val chipsRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val quickKeys = listOf(
                "W" to ("KEY_W" to InputSourceType.KEYBOARD),
                "LMB" to ("MOUSE_LEFT" to InputSourceType.MOUSE),
                "RMB" to ("MOUSE_RIGHT" to InputSourceType.MOUSE),
                "Space" to ("KEY_SPACE" to InputSourceType.KEYBOARD),
                "R" to ("KEY_R" to InputSourceType.KEYBOARD),
                "F" to ("KEY_F" to InputSourceType.KEYBOARD),
                "C" to ("KEY_C" to InputSourceType.KEYBOARD),
                "Q" to ("KEY_Q" to InputSourceType.KEYBOARD),
                "E" to ("KEY_E" to InputSourceType.KEYBOARD),
                "Shift" to ("KEY_SHIFT_LEFT" to InputSourceType.KEYBOARD),
                "Tab" to ("KEY_TAB" to InputSourceType.KEYBOARD),
                "Alt" to ("KEY_ALT_LEFT" to InputSourceType.KEYBOARD),
                "1" to ("KEY_1" to InputSourceType.KEYBOARD),
                "2" to ("KEY_2" to InputSourceType.KEYBOARD),
            )
            quickKeys.forEach { (label, pair) ->
                chipsRow.addView(makeChipButton(label) {
                    bindKeyToOverlayNode(controlId, pair.first, pair.second)
                })
                chipsRow.addView(spaceH(4))
            }
            chipsRow.addView(makeChipButton("Done", Color.parseColor("#FFFF8A80")) {
                pendingBindNodeId = null
                detachKeyBindBar()
                rebuildMappedNodesOverlay()
            })
            scroll.addView(chipsRow)
            bar.addView(prompt)
            bar.addView(scroll)
        }

        keyBindBarView = bar
        runCatching {
            wm.addView(bar, params)
            bar.requestFocus()
        }
    }

    private fun bindKeyToOverlayNode(controlId: String, keyCode: String, source: InputSourceType) {
        val target = loadedProfile?.controls?.firstOrNull { it.id == controlId } ?: return
        val normalized = keyCode.removePrefix("KEY_").uppercase(Locale.US)
        loadedProfile = loadedProfile?.let { prof ->
            prof.copy(
                controls = prof.controls.map { c ->
                    if (c.id == controlId) {
                        c.copy(
                            inputCode = keyCode,
                            inputDevice = source,
                            name = if (c.name == "Touch" || c.name.startsWith("Key ")) "Key $normalized" else c.name,
                        )
                    } else {
                        c
                    }
                },
            )
        }

        if (source == InputSourceType.KEYBOARD &&
            target.type == ControlType.TAP_POINT &&
            normalized in setOf("W", "A", "S", "D")
        ) {
            showFloatingKeyBindBar(controlId, askWasdJoystick = true)
        } else {
            pendingBindNodeId = null
            detachKeyBindBar()
        }
        rebuildMappedNodesOverlay()
    }

    private fun convertOverlayNodeToJoystick(controlId: String) {
        loadedProfile = loadedProfile?.let { prof ->
            prof.copy(
                controls = prof.controls.map { c ->
                    if (c.id == controlId) {
                        c.copy(
                            name = "WASD Joystick",
                            type = ControlType.WASD_MOVEMENT,
                            inputCode = "KEY_W/A/S/D",
                            inputDevice = InputSourceType.KEYBOARD,
                            width = ControlType.WASD_MOVEMENT.defaultSize,
                            height = ControlType.WASD_MOVEMENT.defaultSize,
                        )
                    } else {
                        c
                    }
                },
            )
        }
        rebuildMappedNodesOverlay()
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // Floating Node Quick Config Card (⚙ Badge on Every Key Icon)
    // ─────────────────────────────────────────────────────────────────────────────

    private fun detachNodeConfig() {
        nodeConfigView?.let { v -> runCatching { windowManager?.removeView(v) } }
        nodeConfigView = null
        nodeConfigParams = null
    }

    private fun showFloatingNodeConfig(control: ControlMapping) {
        val wm = windowManager ?: return
        detachNodeConfig()

        val params = WindowManager.LayoutParams(
            dp(280),
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            baseOverlayFlags(touchable = true, focusable = false),
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER
        }
        nodeConfigParams = params

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F20A162C"))
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.parseColor("#FF00D2FF"))
            }
        }

        val title = TextView(this).apply {
            text = "Key Settings · ${control.name} [${shortKeyLabel(control.inputCode)}]"
            setTextColor(Color.parseColor("#FF00D2FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        }
        card.addView(title)

        val sizeLabel = TextView(this).apply {
            text = "Icon Size: ${(control.width * 100).toInt()}%"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(0, dp(8), 0, 0)
        }
        val sizeSeek = SeekBar(this).apply {
            max = 26
            progress = ((control.width * 100f).toInt() - 4).coerceIn(0, 26)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    val newW = (progress + 4) / 100f
                    sizeLabel.text = "Icon Size: ${(newW * 100).toInt()}%"
                    loadedProfile = loadedProfile?.let { prof ->
                        prof.copy(
                            controls = prof.controls.map { c ->
                                if (c.id == control.id) c.copy(width = newW, height = newW) else c
                            },
                        )
                    }
                    rebuildMappedNodesOverlay()
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }
        card.addView(sizeLabel)
        card.addView(sizeSeek)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, dp(10), 0, 0)
        }
        btnRow.addView(makeChipButton("Rebind Key") {
            detachNodeConfig()
            showFloatingKeyBindBar(control.id)
        })
        btnRow.addView(spaceH(6))
        btnRow.addView(makeChipButton("Delete ✕", Color.parseColor("#FFFF8A80")) {
            deleteOverlayNode(control.id)
        })
        btnRow.addView(spaceH(6))
        btnRow.addView(makeChipButton("Close") {
            detachNodeConfig()
        })
        card.addView(btnRow)

        nodeConfigView = card
        runCatching { wm.addView(card, params) }
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // Floating Barrel Control Panel (GG Mouse Pro Recoil Compensation Studio)
    // ─────────────────────────────────────────────────────────────────────────────

    private fun detachBarrelPanel() {
        barrelPanelView?.let { v -> runCatching { windowManager?.removeView(v) } }
        barrelPanelView = null
        barrelPanelParams = null
    }

    private fun showFloatingBarrelControlPanel() {
        val wm = windowManager ?: return
        detachBarrelPanel()
        isRadialOpen = false
        detachRadialMenu()

        val params = WindowManager.LayoutParams(
            dp(304),
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            baseOverlayFlags(touchable = true, focusable = false),
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER
        }
        barrelPanelParams = params

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F409152B"))
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.parseColor("#FF00D2FF"))
            }
        }

        val title = TextView(this).apply {
            text = "🎯 Barrel Control (Recoil Compensation)"
            setTextColor(Color.parseColor("#FF00D2FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        }
        val subtitle = TextView(this).apply {
            text = "Counteracts vertical recoil while holding Left-Click Fire"
            setTextColor(Color.parseColor("#B3E2F1FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setPadding(0, dp(2), 0, dp(8))
        }
        card.addView(title)
        card.addView(subtitle)

        val speedLabel = TextView(this).apply {
            text = "Downward Pull Speed: ${barrelRecoilSpeedPxPerSec.toInt()} px/s"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        }
        val delayLabel = TextView(this).apply {
            text = "Activation Delay: ${barrelRecoilDelayMs} ms"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(0, dp(6), 0, 0)
        }

        val speedSeek = SeekBar(this).apply {
            max = 900
            progress = barrelRecoilSpeedPxPerSec.toInt().coerceIn(0, 900)
        }
        val delaySeek = SeekBar(this).apply {
            max = 400
            progress = barrelRecoilDelayMs.coerceIn(0, 400)
        }

        fun applyBarrelLive(speed: Float, delayMs: Int) {
            barrelRecoilSpeedPxPerSec = speed.coerceIn(0f, 900f)
            barrelRecoilDelayMs = delayMs.coerceIn(0, 400)
            speedLabel.text = "Downward Pull Speed: ${barrelRecoilSpeedPxPerSec.toInt()} px/s"
            delayLabel.text = "Activation Delay: $barrelRecoilDelayMs ms"
            speedSeek.progress = barrelRecoilSpeedPxPerSec.toInt()
            delaySeek.progress = barrelRecoilDelayMs
            val app = application as? NovaApplication ?: return
            serviceScope.launch {
                app.container.preferences.setBarrelControl(barrelRecoilSpeedPxPerSec, barrelRecoilDelayMs)
                app.container.adbActivator.daemonClient.updateBarrelControl(
                    barrelRecoilSpeedPxPerSec,
                    barrelRecoilDelayMs.toLong(),
                )
            }
        }

        speedSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) applyBarrelLive(progress.toFloat(), barrelRecoilDelayMs)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
        delaySeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) applyBarrelLive(barrelRecoilSpeedPxPerSec, progress)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })

        // Weapon Presets Row
        val presetRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(8))
        }
        presetRow.addView(makeChipButton("Off") { applyBarrelLive(0f, 80) })
        presetRow.addView(spaceH(4))
        presetRow.addView(makeChipButton("AR Spray", Color.parseColor("#FF69F0AE")) { applyBarrelLive(240f, 65) })
        presetRow.addView(spaceH(4))
        presetRow.addView(makeChipButton("SMG Close") { applyBarrelLive(165f, 45) })
        presetRow.addView(spaceH(4))
        presetRow.addView(makeChipButton("DMR Burst") { applyBarrelLive(340f, 110) })

        card.addView(presetRow)
        card.addView(speedLabel)
        card.addView(speedSeek)
        card.addView(delayLabel)
        card.addView(delaySeek)

        val closeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, dp(8), 0, 0)
        }
        closeRow.addView(makeChipButton("Apply & Close", Color.parseColor("#FF69F0AE")) {
            Toast.makeText(
                this@FloatingToolbarService,
                if (barrelRecoilSpeedPxPerSec > 0f) "Barrel Control active (${barrelRecoilSpeedPxPerSec.toInt()} px/s)" else "Barrel Control OFF",
                Toast.LENGTH_SHORT,
            ).show()
            detachBarrelPanel()
        })
        card.addView(closeRow)

        barrelPanelView = card
        runCatching { wm.addView(card, params) }
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // Floating Top Live Edit Toolbar (Tap Empty Space + Quick Component Buttons)
    // ─────────────────────────────────────────────────────────────────────────────

    private fun setOverlayEditMode(enabled: Boolean) {
        isEditMode = enabled
        if (enabled) {
            isRadialOpen = false
            detachRadialMenu()
            detachBarrelPanel()
            attachEditBackdrop()
            rebuildMappedNodesOverlay()
            attachLiveEditBar()
        } else {
            pendingBindNodeId = null
            detachKeyBindBar()
            detachNodeConfig()
            detachLiveEditBar()
            detachEditBackdrop()
            rebuildMappedNodesOverlay()
        }
    }

    private fun detachLiveEditBar() {
        editBarView?.let { v -> runCatching { windowManager?.removeView(v) } }
        editBarView = null
        editBarParams = null
    }

    private fun attachLiveEditBar() {
        val wm = windowManager ?: return
        detachLiveEditBar()

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            baseOverlayFlags(touchable = true, focusable = false),
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(10)
        }
        editBarParams = params

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EA091428"))
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.parseColor("#BB00D2FF"))
            }
        }

        val row1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row1.addView(makeChipButton("+Tap") { addOverlayNodeAt(ControlType.TAP_POINT, "Touch", "?", 0.5f, 0.5f, promptKeyBind = true) })
        row1.addView(spaceH(4))
        row1.addView(makeChipButton("+WASD") { addOverlayNodeAt(ControlType.WASD_MOVEMENT, "WASD", "KEY_W/A/S/D", 0.18f, 0.72f) })
        row1.addView(spaceH(4))
        row1.addView(makeChipButton("+Aim") { addOverlayNodeAt(ControlType.CAMERA_LOOK_EXPERIMENTAL, "FPS Aim", "MOUSE_MOVE", 0.68f, 0.45f) })
        row1.addView(spaceH(4))
        row1.addView(makeChipButton("+Fire") { addOverlayNodeAt(ControlType.MOUSE_BUTTON, "Fire", "MOUSE_LEFT", 0.85f, 0.72f) })
        row1.addView(spaceH(4))
        row1.addView(makeChipButton("+Eye") { addOverlayNodeAt(ControlType.CAMERA_LOOK_EXPERIMENTAL, "Free Look", "KEY_ALT_LEFT", 0.78f, 0.30f) })
        row1.addView(spaceH(4))
        row1.addView(makeChipButton("+Macro") { addOverlayNodeAt(ControlType.MACRO_COMBO, "Macro", "KEY_G", 0.55f, 0.60f) })
        row1.addView(spaceH(4))
        row1.addView(makeChipButton("+MOBA") { addOverlayNodeAt(ControlType.MOBA_SMART_CAST, "Skill", "KEY_Q", 0.75f, 0.78f) })
        bar.addView(row1)

        val row2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, 0)
        }
        row2.addView(makeChipButton("Save Profile", Color.parseColor("#FF69F0AE")) {
            saveOverlayProfileAndPushToDaemon()
        })
        row2.addView(spaceH(6))
        row2.addView(makeChipButton("Barrel Control") {
            showFloatingBarrelControlPanel()
        })
        row2.addView(spaceH(6))
        row2.addView(makeChipButton("Done (Play)") {
            setOverlayEditMode(false)
        })
        bar.addView(row2)

        editBarView = bar
        runCatching { wm.addView(bar, params) }
    }

    private fun addOverlayNodeAt(
        type: ControlType,
        name: String,
        keyCode: String,
        normX: Float,
        normY: Float,
        promptKeyBind: Boolean = false,
    ) {
        val current = loadedProfile ?: return
        val prefix = if (name.contains("Free Look", ignoreCase = true)) "free_look" else type.wireValue
        val newNode = ControlMapping(
            id = "${prefix}_${UUID.randomUUID().toString().take(4)}",
            name = name,
            type = type,
            inputDevice = if (keyCode.startsWith("MOUSE")) InputSourceType.MOUSE else InputSourceType.KEYBOARD,
            inputCode = keyCode,
            actionType = type.defaultAction,
            x = normX.coerceIn(0.03f, 0.97f),
            y = normY.coerceIn(0.05f, 0.95f),
            width = type.defaultSize,
            height = type.defaultSize,
        )
        loadedProfile = current.copy(controls = current.controls + newNode)
        selectedNodeId = newNode.id
        rebuildMappedNodesOverlay()
        if (promptKeyBind) {
            showFloatingKeyBindBar(newNode.id)
        }
    }

    private fun saveOverlayProfileAndPushToDaemon() {
        val prof = loadedProfile ?: return
        val app = application as? NovaApplication ?: return
        serviceScope.launch {
            app.container.repository.saveProfile(prof)
            val dm = resources.displayMetrics
            app.container.adbActivator.daemonClient.pushProfile(
                profile = prof,
                screenWidthPx = dm.widthPixels,
                screenHeightPx = dm.heightPixels,
                fpsConfig = com.example.core.datastore.FpsViewConfig(),
                pointerPro = com.example.core.datastore.PointerProConfig(),
            )
            if (barrelRecoilSpeedPxPerSec > 0f) {
                app.container.adbActivator.daemonClient.updateBarrelControl(
                    barrelRecoilSpeedPxPerSec,
                    barrelRecoilDelayMs.toLong(),
                )
            }
            Toast.makeText(this@FloatingToolbarService, "Keymap is saved!", Toast.LENGTH_SHORT).show()
            setOverlayEditMode(false)
        }
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // Floating First-Time Wireless Debugging Pairing Helper (Over Developer Options)
    // ─────────────────────────────────────────────────────────────────────────────

    private fun detachPairingHelper() {
        pairingHelperView?.let { v -> runCatching { windowManager?.removeView(v) } }
        pairingHelperView = null
        pairingHelperParams = null
    }

    private fun showFloatingPairingHelper() {
        val wm = windowManager ?: return
        detachPairingHelper()

        val app = application as? NovaApplication ?: return
        app.container.adbActivator.startPortScanner()

        val params = WindowManager.LayoutParams(
            dp(296),
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            baseOverlayFlags(touchable = true, focusable = true),
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(42)
        }
        pairingHelperParams = params

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F20A162C"))
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.parseColor("#FF00D2FF"))
            }
        }

        val title = TextView(this).apply {
            text = "Wireless Debugging · 1-Time Pairing"
            setTextColor(Color.parseColor("#FF00D2FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        }
        val statusText = TextView(this).apply {
            val port = app.container.adbActivator.mdnsDiscovery.discovered.value.pairingPort
            text = if (port != null) {
                "Auto-detected pairing port: $port"
            } else {
                "Open 'Pair device with pairing code' in Developer Options"
            }
            setTextColor(Color.parseColor("#CCE2F1FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(0, dp(4), 0, dp(6))
        }

        val codeInput = EditText(this).apply {
            hint = "6-digit pairing code"
            inputType = InputType.TYPE_CLASS_NUMBER
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#88FFFFFF"))
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#331D64F2"))
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1), Color.parseColor("#8800D2FF"))
            }
        }

        val portInput = EditText(this).apply {
            hint = "Port (auto-detected if blank)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#88FFFFFF"))
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#331D64F2"))
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1), Color.parseColor("#5500D2FF"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(6) }
        }

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, dp(8), 0, 0)
        }

        val closeBtn = Button(this).apply {
            text = "Close"
            setOnClickListener {
                detachPairingHelper()
                if (fabView == null) stopSelf()
            }
        }
        val pairBtn = Button(this).apply {
            text = "Pair & Activate"
            setOnClickListener {
                val code = codeInput.text.toString().trim()
                val manualPort = portInput.text.toString().trim().toIntOrNull()
                statusText.text = "Pairing via SPAKE2+ TLS..."
                serviceScope.launch {
                    val res = app.container.adbActivator.pairOnce(code, manualPort)
                    withContext(Dispatchers.Main) {
                        when (res) {
                            is PairingResult.Success -> {
                                statusText.text = "Paired! Launching UID 2000 daemon..."
                                val ok = app.container.adbActivator.activateOneClick()
                                Toast.makeText(
                                    this@FloatingToolbarService,
                                    if (ok) "Paired & UID 2000 Daemon Active!" else "Paired! Tap Activate in dashboard.",
                                    Toast.LENGTH_LONG,
                                ).show()
                                detachPairingHelper()
                                if (fabView == null) stopSelf()
                            }
                            is PairingResult.Failure -> {
                                statusText.text = res.reason
                            }
                        }
                    }
                }
            }
        }

        btnRow.addView(closeBtn)
        btnRow.addView(spaceH(8))
        btnRow.addView(pairBtn)

        card.addView(title)
        card.addView(statusText)
        card.addView(codeInput)
        card.addView(portInput)
        card.addView(btnRow)

        pairingHelperView = card
        runCatching { wm.addView(card, params) }
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // Floating Trigger FAB & Curved Radial Menu
    // ─────────────────────────────────────────────────────────────────────────────

    private fun attachFloatingFab() {
        val wm = windowManager ?: (getSystemService(Context.WINDOW_SERVICE) as? WindowManager) ?: return
        windowManager = wm

        val fabSizePx = dp(50)
        val params = WindowManager.LayoutParams(
            fabSizePx,
            fabSizePx,
            overlayWindowType(),
            baseOverlayFlags(touchable = true, focusable = false),
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(12)
            y = dp(160)
        }
        fabParams = params

        val badge = TextView(this).apply {
            text = "◆"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#FF00D2FF"), Color.parseColor("#FF1D64F2"), Color.parseColor("#FF0C2466")),
            ).apply {
                shape = GradientDrawable.OVAL
                setStroke(dp(2), Color.parseColor("#E6FFFFFF"))
            }
            elevation = dp(8).toFloat()
            visibility = if (isOverlayCurrentlyVisible) View.VISIBLE else View.GONE
            setOnClickListener {
                toggleRadialMenu()
            }
        }
        attachDragListener(badge, params)
        fabView = badge

        runCatching {
            wm.addView(badge, params)
        }.onFailure {
            fabView = null
            _isRunning.value = false
            stopSelf()
        }
    }

    private fun updateFabWindowFlags() {
        val wm = windowManager ?: return
        val v = fabView ?: return
        val params = fabParams ?: return
        params.flags = baseOverlayFlags(touchable = true, focusable = false)
        runCatching { wm.updateViewLayout(v, params) }
    }

    private fun toggleRadialMenu() {
        isRadialOpen = !isRadialOpen
        if (isRadialOpen) {
            rebuildRadialMenu()
        } else {
            detachRadialMenu()
        }
    }

    private fun detachRadialMenu() {
        radialView?.let { v -> runCatching { windowManager?.removeView(v) } }
        radialView = null
        radialParams = null
    }

    private fun rebuildRadialMenu() {
        val wm = windowManager ?: return
        detachRadialMenu()

        val widthPx = dp(296)
        val heightPx = dp(486)
        val params = WindowManager.LayoutParams(
            widthPx,
            heightPx,
            overlayWindowType(),
            baseOverlayFlags(touchable = true, focusable = false),
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            x = 0
            y = 0
        }
        radialParams = params

        val root = FrameLayout(this)

        root.addView(
            CurvedArcBackgroundView(this),
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(18), dp(34), dp(16))
        }

        // Top Header: Home | Settings | Page Toggle
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(makeSmallHeaderButton("⌂") {
            isRadialOpen = false
            detachRadialMenu()
            openMainApp("home")
        })
        header.addView(makeSmallHeaderButton("⚙") {
            isRadialOpen = false
            detachRadialMenu()
            openMainApp("settings")
        })
        header.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        header.addView(makeChipButton(if (radialPage == 0) "Utilities ▶" else "◀ Core") {
            radialPage = if (radialPage == 0) 1 else 0
            rebuildRadialMenu()
        })
        content.addView(header)

        val sectionTitle = TextView(this).apply {
            text = if (radialPage == 0) "CORE CONTROLS · $activeProfileName" else "UTILITY PAGE ($backendStatusLabel)"
            setTextColor(Color.parseColor("#FF00D2FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setPadding(dp(2), dp(8), dp(2), dp(6))
        }
        content.addView(sectionTitle)

        val grid = GridLayout(this).apply {
            columnCount = 2
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f,
            )
        }

        val items: List<Triple<String, String, () -> Unit>> = if (radialPage == 0) {
            listOf(
                Triple("✎", if (isEditMode) "Exit Edit" else "Edit keymap") {
                    setOverlayEditMode(!isEditMode)
                },
                Triple("🎯", if (barrelRecoilSpeedPxPerSec > 0f) "Barrel ✓" else "Barrel control") {
                    showFloatingBarrelControlPanel()
                },
                Triple(if (isPointerLocked) "🔒✓" else "⌖", "Smart Aim Lock") {
                    isPointerLocked = !isPointerLocked
                    val app = application as? NovaApplication
                    serviceScope.launch {
                        app?.container?.adbActivator?.daemonClient?.togglePointerLock(isPointerLocked)
                    }
                    syncDeviceInfoPill()
                    rebuildRadialMenu()
                },
                Triple(if (isKeyboardTypingMode) "⌨✓" else "⌨", "Keyboard Typing") {
                    isKeyboardTypingMode = !isKeyboardTypingMode
                    _isMappingPaused.value = isKeyboardTypingMode
                    rebuildRadialMenu()
                },
                Triple(if (hideKeysInGameplay) "👁✓" else "👁", if (hideKeysInGameplay) "Show Keys" else "Hide Keys") {
                    hideKeysInGameplay = !hideKeysInGameplay
                    rebuildMappedNodesOverlay()
                    rebuildRadialMenu()
                },
                Triple("▤", "Keymap Configs") { openFromRadial("mapper") },
            )
        } else {
            listOf(
                Triple("🎮", "Game Mode") { openFromRadial("home") },
                Triple(if (keepScreenOn) "☀✓" else "☀", "Screen hang off") {
                    keepScreenOn = !keepScreenOn
                    updateFabWindowFlags()
                    rebuildRadialMenu()
                },
                Triple(if (crosshairConfig.showInOverlay) "⌖✓" else "⌖", "Virtual crosshair") {
                    crosshairConfig = crosshairConfig.copy(
                        enabled = !crosshairConfig.showInOverlay,
                        showInOverlay = !crosshairConfig.showInOverlay,
                    )
                    syncCrosshairOverlay()
                    rebuildRadialMenu()
                },
                Triple("☾", "Do Not Disturb") {
                    isRadialOpen = false
                    detachRadialMenu()
                    runCatching {
                        startActivity(
                            Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                },
                Triple(if (showDeviceInfoMonitor) "▤✓" else "▤", "Device monitor") {
                    showDeviceInfoMonitor = !showDeviceInfoMonitor
                    syncDeviceInfoPill()
                    rebuildRadialMenu()
                },
                Triple("⊞", "Resolution") { openFromRadial("calibration") },
                Triple("⚡", "CPS Statistics") { openFromRadial("cps_stats") },
                Triple("📡", "1-Click Daemon") {
                    val app = application as? NovaApplication
                    serviceScope.launch {
                        val ok = app?.container?.adbActivator?.activateOneClick() == true
                        Toast.makeText(
                            this@FloatingToolbarService,
                            if (ok) "UID 2000 Daemon Active" else "Open Wireless Activation to pair",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
            )
        }

        items.forEach { (symbol, label, action) ->
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(3), dp(4), dp(3))
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setGravity(Gravity.FILL_HORIZONTAL)
                }
                setOnClickListener { action() }
            }
            val circle = TextView(this).apply {
                text = symbol
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
                val sizePx = dp(40)
                layoutParams = LinearLayout.LayoutParams(sizePx, sizePx)
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.parseColor("#DD1D64F2"), Color.parseColor("#DD0F2869")),
                ).apply {
                    shape = GradientDrawable.OVAL
                    setStroke(dp(1), Color.parseColor("#AA00D2FF"))
                }
            }
            val caption = TextView(this).apply {
                text = label
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor("#E6FFFFFF"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.8f)
                maxLines = 2
                setPadding(0, dp(2), 0, 0)
            }
            cell.addView(circle)
            cell.addView(caption)
            grid.addView(cell)
        }
        content.addView(grid)

        // Overlay Opacity Slider (0% Hidden to 100% Visible)
        val opacityLabel = TextView(this).apply {
            text = "Keymap Opacity: ${(overlayOpacity * 100).toInt()}%"
            setTextColor(Color.parseColor("#CCE2F1FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            setPadding(dp(2), dp(4), dp(2), 0)
        }
        val opacitySeek = SeekBar(this).apply {
            max = 100
            progress = (overlayOpacity * 100).toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    overlayOpacity = progress / 100f
                    hideKeysInGameplay = progress == 0
                    opacityLabel.text = "Keymap Opacity: $progress%"
                    rebuildMappedNodesOverlay()
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }
        content.addView(opacityLabel)
        content.addView(opacitySeek)

        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, 0)
        }
        footer.addView(makeChipButton("Hide Menu") {
            isRadialOpen = false
            detachRadialMenu()
        })
        footer.addView(spaceH(8))
        footer.addView(makeChipButton("Stop HUD ✕", Color.parseColor("#FFFF8A80")) {
            stopSelf()
        })
        content.addView(footer)

        root.addView(
            content,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        radialView = root
        runCatching { wm.addView(root, params) }
    }

    private fun spaceH(dpVal: Int): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(dp(dpVal), 1)
    }

    private fun openFromRadial(dest: String) {
        isRadialOpen = false
        detachRadialMenu()
        openMainApp(dest)
    }

    private fun makeSmallHeaderButton(symbol: String, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = symbol
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            val s = dp(34)
            layoutParams = LinearLayout.LayoutParams(s, s).apply { marginEnd = dp(8) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#661D64F2"))
                setStroke(dp(1), Color.parseColor("#AA00D2FF"))
            }
            setOnClickListener { onClick() }
        }

    private fun makeChipButton(
        label: String,
        textColor: Int = Color.parseColor("#FF00D2FF"),
        onClick: () -> Unit,
    ): TextView = TextView(this).apply {
        text = label
        setTextColor(textColor)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
        setPadding(dp(8), dp(5), dp(8), dp(5))
        background = GradientDrawable().apply {
            setColor(Color.parseColor("#4400D2FF"))
            cornerRadius = dp(12).toFloat()
            setStroke(dp(1), Color.parseColor("#8800D2FF"))
        }
        setOnClickListener { onClick() }
    }

    private fun syncDeviceInfoPill() {
        val wm = windowManager ?: return
        if (!showDeviceInfoMonitor || !isOverlayCurrentlyVisible) {
            infoPillView?.let { v -> runCatching { wm.removeView(v) } }
            infoPillView = null
            infoPillParams = null
            return
        }

        val ramMb = queryAvailableRamMb()
        val batteryPct = queryBatteryPercent()
        val label = buildString {
            append("NOVA")
            if (ramMb > 0L) append(" · RAM ${ramMb}MB")
            if (batteryPct >= 0) append(" · BAT ${batteryPct}%")
            if (isPointerLocked) append(" · AIM LOCK")
            if (barrelRecoilSpeedPxPerSec > 0f) append(" · BARREL")
        }

        val existing = infoPillView
        if (existing != null) {
            existing.text = label
            existing.visibility = View.VISIBLE
            return
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            baseOverlayFlags(touchable = false, focusable = false),
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(10)
            y = dp(12)
        }
        infoPillParams = params

        val pill = TextView(this).apply {
            text = label
            setTextColor(Color.parseColor("#FF00D2FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CC080F1E"))
                cornerRadius = dp(12).toFloat()
                setStroke(dp(1), Color.parseColor("#8800D2FF"))
            }
        }
        infoPillView = pill
        runCatching { wm.addView(pill, params) }
    }

    private fun syncCrosshairOverlay() {
        val wm = windowManager ?: return
        if (!crosshairConfig.showInOverlay || !isOverlayCurrentlyVisible) {
            crosshairView?.let { v -> runCatching { wm.removeView(v) } }
            crosshairView = null
            crosshairParams = null
            return
        }

        val boxSizePx = dp(((crosshairConfig.sizeDp * 2f) + 28f).toInt().coerceIn(48, 180))
        val params = crosshairParams ?: WindowManager.LayoutParams(
            boxSizePx,
            boxSizePx,
            overlayWindowType(),
            baseOverlayFlags(touchable = false, focusable = false),
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER
        }
        params.width = boxSizePx
        params.height = boxSizePx
        params.x = dp(crosshairConfig.offsetX)
        params.y = dp(crosshairConfig.offsetY)
        crosshairParams = params

        val existing = crosshairView
        if (existing == null) {
            val view = FloatingCrosshairView(this, crosshairConfig)
            crosshairView = view
            runCatching { wm.addView(view, params) }
        } else {
            existing.updateConfig(crosshairConfig)
            existing.visibility = View.VISIBLE
            runCatching { wm.updateViewLayout(existing, params) }
        }
    }

    private fun queryAvailableRamMb(): Long {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 0L
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return info.availMem / (1024L * 1024L)
    }

    private fun queryBatteryPercent(): Int {
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        return if (level >= 0 && scale > 0) (level * 100) / scale else -1
    }

    private fun attachDragListener(handle: View, params: WindowManager.LayoutParams) {
        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        handle.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) moved = true
                    params.x = (initialX + dx).coerceAtLeast(0)
                    params.y = (initialY + dy).coerceAtLeast(0)
                    runCatching { windowManager?.updateViewLayout(v, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) v.performClick()
                    true
                }
                else -> false
            }
        }
    }

    private fun openMainApp(destination: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(EXTRA_NAV_TARGET, destination)
        }
        runCatching { startActivity(intent) }
    }

    override fun onDestroy() {
        if (systemDialogReceiverRegistered) {
            runCatching { unregisterReceiver(systemDialogsReceiver) }
            systemDialogReceiverRegistered = false
        }
        serviceScope.cancel()
        detachKeyBindBar()
        detachNodeConfig()
        detachBarrelPanel()
        detachMappedNodes()
        detachLiveEditBar()
        detachEditBackdrop()
        detachPairingHelper()
        detachRadialMenu()
        crosshairView?.let { v -> runCatching { windowManager?.removeView(v) } }
        crosshairView = null
        crosshairParams = null
        infoPillView?.let { v -> runCatching { windowManager?.removeView(v) } }
        infoPillView = null
        infoPillParams = null
        fabView?.let { v -> runCatching { windowManager?.removeView(v) } }
        fabView = null
        fabParams = null
        windowManager = null
        _isRunning.value = false
        _isMappingPaused.value = false
        super.onDestroy()
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics,
        ).toInt()

    private class CurvedArcBackgroundView(context: Context) : View(context) {
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.parseColor("#4400D2FF")
            strokeWidth = 10f
        }
        private val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.parseColor("#FF00D2FF")
            strokeWidth = 3.5f
            pathEffect = DashPathEffect(floatArrayOf(12f, 10f), 0f)
        }
        private val arcRect = RectF()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val arcWidth = w * 1.92f
            val arcLeft = -w * 0.92f
            arcRect.set(arcLeft, 4f, arcLeft + arcWidth, h - 4f)

            fillPaint.shader = RadialGradient(
                0f,
                h / 2f,
                w * 1.25f,
                Color.parseColor("#EB0F1F42"),
                Color.parseColor("#E0070D1C"),
                Shader.TileMode.CLAMP,
            )
            canvas.drawArc(arcRect, -90f, 180f, true, fillPaint)
            canvas.drawArc(arcRect, -88f, 176f, false, glowPaint)
            canvas.drawArc(arcRect, -88f, 176f, false, dashPaint)
        }
    }

    private class FloatingCrosshairView(
        context: Context,
        private var config: CrosshairConfig,
    ) : View(context) {
        private val mainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
        private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }

        fun updateConfig(next: CrosshairConfig) {
            config = next
            invalidate()
        }

        private fun dpF(v: Float): Float =
            TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val arm = dpF(config.sizeDp / 2f)
            val gap = dpF(config.gapDp).coerceAtMost(arm * 0.7f)
            val stroke = dpF(config.thicknessDp)
            val alphaInt = (config.opacity * 255f).toInt().coerceIn(25, 255)

            val rawRgb = (config.colorArgb and 0x00FFFFFFL).toInt()
            mainPaint.color = (alphaInt shl 24) or rawRgb
            mainPaint.strokeWidth = stroke
            mainPaint.style = Paint.Style.STROKE

            shadowPaint.color = (((alphaInt * 0.55f).toInt().coerceIn(0, 255)) shl 24)
            shadowPaint.strokeWidth = stroke + 2.5f
            shadowPaint.style = Paint.Style.STROKE

            fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
                canvas.drawLine(x1, y1, x2, y2, shadowPaint)
                canvas.drawLine(x1, y1, x2, y2, mainPaint)
            }

            when (config.style) {
                CrosshairStyle.PLUS -> {
                    line(cx - arm, cy, cx - gap, cy)
                    line(cx + gap, cy, cx + arm, cy)
                    line(cx, cy - arm, cx, cy - gap)
                    line(cx, cy + gap, cx, cy + arm)
                }
                CrosshairStyle.DOT -> {
                    val r = (stroke * 1.45f).coerceAtLeast(3f)
                    shadowPaint.style = Paint.Style.FILL
                    mainPaint.style = Paint.Style.FILL
                    canvas.drawCircle(cx, cy, r + 1.5f, shadowPaint)
                    canvas.drawCircle(cx, cy, r, mainPaint)
                }
                CrosshairStyle.CIRCLE_DOT -> {
                    canvas.drawCircle(cx, cy, arm, shadowPaint)
                    canvas.drawCircle(cx, cy, arm, mainPaint)
                    mainPaint.style = Paint.Style.FILL
                    canvas.drawCircle(cx, cy, (stroke * 1.15f).coerceAtLeast(2.5f), mainPaint)
                }
                CrosshairStyle.BRACKETS -> {
                    val h = arm * 0.65f
                    line(cx - arm, cy - h, cx - arm, cy + h)
                    line(cx - arm, cy - h, cx - arm + h * 0.45f, cy - h)
                    line(cx - arm, cy + h, cx - arm + h * 0.45f, cy + h)

                    line(cx + arm, cy - h, cx + arm, cy + h)
                    line(cx + arm, cy - h, cx + arm - h * 0.45f, cy - h)
                    line(cx + arm, cy + h, cx + arm - h * 0.45f, cy + h)
                    mainPaint.style = Paint.Style.FILL
                    canvas.drawCircle(cx, cy, (stroke * 1.1f).coerceAtLeast(2.5f), mainPaint)
                }
                CrosshairStyle.T_CROSS -> {
                    line(cx - arm, cy, cx - gap, cy)
                    line(cx + gap, cy, cx + arm, cy)
                    line(cx, cy + gap, cx, cy + arm)
                    mainPaint.style = Paint.Style.FILL
                    canvas.drawCircle(cx, cy, (stroke * 0.9f).coerceAtLeast(2f), mainPaint)
                }
            }
        }
    }

    companion object {
        const val FGS_CHANNEL_ID = "nova_overlay_fgs_channel"
        const val FGS_NOTIFICATION_ID = 4410

        const val ACTION_STOP = "com.example.nova.action.STOP_TOOLBAR"
        const val ACTION_SHOW_PAIRING_HELPER = "com.example.nova.action.SHOW_PAIRING_HELPER"

        const val EXTRA_PROFILE_NAME = "extra_profile_name"
        const val EXTRA_PROFILE_JSON = "extra_profile_json"
        const val EXTRA_OVERLAY_OPACITY = "extra_overlay_opacity"
        const val EXTRA_BACKEND_STATUS = "extra_backend_status"
        const val EXTRA_NAV_TARGET = "extra_nav_target"
        const val EXTRA_SMART_ENABLED = "extra_smart_enabled"
        const val EXTRA_SHOW_PERF = "extra_show_perf"
        const val EXTRA_KEEP_SCREEN_ON = "extra_keep_screen_on"
        const val EXTRA_GAME_ONLY_MODE = "extra_game_only_mode"
        const val EXTRA_TARGET_GAME_PACKAGE = "extra_target_game_package"
        const val EXTRA_ALLOWED_GAME_PACKAGES = "extra_allowed_game_packages"
        const val EXTRA_BARREL_SPEED = "extra_barrel_speed"
        const val EXTRA_BARREL_DELAY_MS = "extra_barrel_delay_ms"
        const val EXTRA_CROSSHAIR_ENABLED = "extra_crosshair_enabled"
        const val EXTRA_CROSSHAIR_STYLE = "extra_crosshair_style"
        const val EXTRA_CROSSHAIR_COLOR = "extra_crosshair_color"
        const val EXTRA_CROSSHAIR_SIZE = "extra_crosshair_size"
        const val EXTRA_CROSSHAIR_THICKNESS = "extra_crosshair_thickness"
        const val EXTRA_CROSSHAIR_GAP = "extra_crosshair_gap"
        const val EXTRA_CROSSHAIR_OPACITY = "extra_crosshair_opacity"
        const val EXTRA_CROSSHAIR_OFFSET_X = "extra_crosshair_offset_x"
        const val EXTRA_CROSSHAIR_OFFSET_Y = "extra_crosshair_offset_y"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _isMappingPaused = MutableStateFlow(false)
        val isMappingPaused: StateFlow<Boolean> = _isMappingPaused.asStateFlow()

        fun start(
            context: Context,
            profileName: String,
            backendStatus: String,
            crosshair: CrosshairConfig = CrosshairConfig(),
            smartModeEnabled: Boolean = true,
            showPerfOverlay: Boolean = true,
            keepScreenOn: Boolean = false,
            profileJson: String? = null,
            overlayOpacity: Float = 0.72f,
            gameOnlyMode: Boolean = true,
            targetGamePackage: String? = null,
            allowedGamePackages: Set<String> = emptySet(),
            barrelRecoilSpeed: Float = 0f,
            barrelRecoilDelayMs: Int = 80,
        ) {
            val intent = Intent(context, FloatingToolbarService::class.java).apply {
                putExtra(EXTRA_PROFILE_NAME, profileName)
                putExtra(EXTRA_PROFILE_JSON, profileJson)
                putExtra(EXTRA_OVERLAY_OPACITY, overlayOpacity)
                putExtra(EXTRA_BACKEND_STATUS, backendStatus)
                putExtra(EXTRA_SMART_ENABLED, smartModeEnabled)
                putExtra(EXTRA_SHOW_PERF, showPerfOverlay)
                putExtra(EXTRA_KEEP_SCREEN_ON, keepScreenOn)
                putExtra(EXTRA_GAME_ONLY_MODE, gameOnlyMode)
                putExtra(EXTRA_TARGET_GAME_PACKAGE, targetGamePackage.orEmpty())
                putStringArrayListExtra(EXTRA_ALLOWED_GAME_PACKAGES, ArrayList(allowedGamePackages))
                putExtra(EXTRA_BARREL_SPEED, barrelRecoilSpeed)
                putExtra(EXTRA_BARREL_DELAY_MS, barrelRecoilDelayMs)
                putExtra(EXTRA_CROSSHAIR_ENABLED, crosshair.showInOverlay)
                putExtra(EXTRA_CROSSHAIR_STYLE, crosshair.style.name)
                putExtra(EXTRA_CROSSHAIR_COLOR, crosshair.colorArgb)
                putExtra(EXTRA_CROSSHAIR_SIZE, crosshair.sizeDp)
                putExtra(EXTRA_CROSSHAIR_THICKNESS, crosshair.thicknessDp)
                putExtra(EXTRA_CROSSHAIR_GAP, crosshair.gapDp)
                putExtra(EXTRA_CROSSHAIR_OPACITY, crosshair.opacity)
                putExtra(EXTRA_CROSSHAIR_OFFSET_X, crosshair.offsetX)
                putExtra(EXTRA_CROSSHAIR_OFFSET_Y, crosshair.offsetY)
            }
            startCompat(context, intent)
        }

        fun showPairingHelperOverlay(context: Context) {
            val intent = Intent(context, FloatingToolbarService::class.java).apply {
                action = ACTION_SHOW_PAIRING_HELPER
            }
            startCompat(context, intent)
        }

        private fun startCompat(context: Context, intent: Intent) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingToolbarService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.stopService(intent) }
        }
    }
}
