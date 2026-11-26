package com.example.service.overlay

import android.app.ActivityManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.example.MainActivity
import com.example.core.datastore.CrosshairConfig
import com.example.core.datastore.CrosshairStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

/**
 * Dark Tech Blue & Translucent Black WindowManager Overlay Service:
 * 1. Draggable circular glowing tech-blue Floating Trigger FAB pinned on top of apps.
 * 2. Curved Semi-Circular Radial Main Menu anchored to the left edge with a glowing
 *    dotted circular arc border, Home/Settings header, and 2 pages (Core Controls & Utilities).
 * 3. Optional click-through (FLAG_NOT_TOUCHABLE) Virtual Crosshair Reticle overlay.
 * 4. Optional live Device Info Monitor pill (Available RAM & Battery) + Keep Screen Awake toggle.
 *
 * Requires user-granted SYSTEM_ALERT_WINDOW permission.
 * Draws only visual overlay elements — never intercepts or injects other-app input events.
 */
class FloatingToolbarService : Service() {

    private var windowManager: WindowManager? = null
    private var fabView: View? = null
    private var fabParams: WindowManager.LayoutParams? = null

    private var radialView: View? = null
    private var radialParams: WindowManager.LayoutParams? = null

    private var crosshairView: FloatingCrosshairView? = null
    private var crosshairParams: WindowManager.LayoutParams? = null

    private var infoPillView: TextView? = null
    private var infoPillParams: WindowManager.LayoutParams? = null

    private var isRadialOpen = false
    private var radialPage = 0 // 0 = Core Controls, 1 = Utility Page
    private var isKeyboardTypingMode = false
    private var isSmartModeActive = true
    private var keepScreenOn = false
    private var showDeviceInfoMonitor = false
    private var activeProfileName = "Nova HUD"
    private var backendStatusLabel = "LIMITED"
    private var crosshairConfig = CrosshairConfig()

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

        activeProfileName = intent?.getStringExtra(EXTRA_PROFILE_NAME)?.ifBlank { "Nova HUD" } ?: activeProfileName
        backendStatusLabel = intent?.getStringExtra(EXTRA_BACKEND_STATUS)?.ifBlank { "LIMITED" } ?: backendStatusLabel
        if (intent != null && intent.hasExtra(EXTRA_SMART_ENABLED)) {
            isSmartModeActive = intent.getBooleanExtra(EXTRA_SMART_ENABLED, isSmartModeActive)
        }
        if (intent != null && intent.hasExtra(EXTRA_SHOW_PERF)) {
            showDeviceInfoMonitor = intent.getBooleanExtra(EXTRA_SHOW_PERF, showDeviceInfoMonitor)
        }
        if (intent != null && intent.hasExtra(EXTRA_KEEP_SCREEN_ON)) {
            keepScreenOn = intent.getBooleanExtra(EXTRA_KEEP_SCREEN_ON, keepScreenOn)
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

        if (fabView == null) {
            attachFloatingFab()
        } else {
            updateFabWindowFlags()
        }
        syncCrosshairOverlay()
        syncDeviceInfoPill()
        if (isRadialOpen) {
            rebuildRadialMenu()
        }
        _isRunning.value = true
        return START_NOT_STICKY
    }

    private fun overlayWindowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun baseOverlayFlags(): Int {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        if (keepScreenOn) {
            flags = flags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        }
        return flags
    }

    private fun attachFloatingFab() {
        val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        windowManager = wm

        val fabSizePx = dp(50)
        val params = WindowManager.LayoutParams(
            fabSizePx,
            fabSizePx,
            overlayWindowType(),
            baseOverlayFlags(),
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
        params.flags = baseOverlayFlags()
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

        val widthPx = dp(284)
        val heightPx = dp(430)
        val params = WindowManager.LayoutParams(
            widthPx,
            heightPx,
            overlayWindowType(),
            baseOverlayFlags(),
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            x = 0
            y = 0
        }
        radialParams = params

        val root = FrameLayout(this)

        // Custom curved translucent dark backdrop with glowing dotted circular arc border
        root.addView(
            CurvedArcBackgroundView(this),
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(22), dp(34), dp(20))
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
        val spacer = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        }
        header.addView(spacer)
        header.addView(makeChipButton(if (radialPage == 0) "Utilities ▶" else "◀ Core") {
            radialPage = if (radialPage == 0) 1 else 0
            rebuildRadialMenu()
        })
        content.addView(header)

        // Page title
        val sectionTitle = TextView(this).apply {
            text = if (radialPage == 0) "CORE CONTROLS · $activeProfileName" else "UTILITY PAGE ($backendStatusLabel)"
            setTextColor(Color.parseColor("#FF00D2FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setPadding(dp(2), dp(10), dp(2), dp(8))
        }
        content.addView(sectionTitle)

        // 2-column circular tech-blue button grid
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
                Triple("▤", "Keymap Configs") { openFromRadial("configs") },
                Triple("✎", "Edit keymap") { openFromRadial("mapper") },
                Triple("⚙", "Keymap Settings") { openFromRadial("pro_pointer") },
                Triple(if (isKeyboardTypingMode) "⌨✓" else "⌨", "Keyboard Typing") {
                    isKeyboardTypingMode = !isKeyboardTypingMode
                    _isMappingPaused.value = isKeyboardTypingMode
                    rebuildRadialMenu()
                },
                Triple("◈", "Multi-Scene") { openFromRadial("mapper") },
                Triple("◎", "Aim Control") { openFromRadial("pro_pointer") },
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
                Triple("⤢", "Screen stretch") { openFromRadial("calibration") },
                Triple("⚡", "CPS Statistics") { openFromRadial("cps_stats") },
            )
        }

        items.forEach { (symbol, label, action) ->
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(4), dp(4), dp(4))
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
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                val sizePx = dp(42)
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
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                maxLines = 2
                setPadding(0, dp(3), 0, 0)
            }
            cell.addView(circle)
            cell.addView(caption)
            grid.addView(cell)
        }
        content.addView(grid)

        // Footer: Close Menu | Stop Overlay
        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, 0)
        }
        footer.addView(makeChipButton("Hide Menu") {
            isRadialOpen = false
            detachRadialMenu()
        })
        val fSpacer = View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(8), 1) }
        footer.addView(fSpacer)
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
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
        setPadding(dp(10), dp(5), dp(10), dp(5))
        background = GradientDrawable().apply {
            setColor(Color.parseColor("#4400D2FF"))
            cornerRadius = dp(14).toFloat()
            setStroke(dp(1), Color.parseColor("#8800D2FF"))
        }
        setOnClickListener { onClick() }
    }

    private fun syncDeviceInfoPill() {
        val wm = windowManager ?: return
        if (!showDeviceInfoMonitor) {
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
            if (keepScreenOn) append(" · AWAKE")
        }

        val existing = infoPillView
        if (existing != null) {
            existing.text = label
            return
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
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
        if (!crosshairConfig.showInOverlay) {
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
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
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
        const val ACTION_STOP = "com.example.nova.action.STOP_TOOLBAR"
        const val EXTRA_PROFILE_NAME = "extra_profile_name"
        const val EXTRA_BACKEND_STATUS = "extra_backend_status"
        const val EXTRA_NAV_TARGET = "extra_nav_target"
        const val EXTRA_SMART_ENABLED = "extra_smart_enabled"
        const val EXTRA_SHOW_PERF = "extra_show_perf"
        const val EXTRA_KEEP_SCREEN_ON = "extra_keep_screen_on"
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
        ) {
            val intent = Intent(context, FloatingToolbarService::class.java).apply {
                putExtra(EXTRA_PROFILE_NAME, profileName)
                putExtra(EXTRA_BACKEND_STATUS, backendStatus)
                putExtra(EXTRA_SMART_ENABLED, smartModeEnabled)
                putExtra(EXTRA_SHOW_PERF, showPerfOverlay)
                putExtra(EXTRA_KEEP_SCREEN_ON, keepScreenOn)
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
            runCatching { context.startService(intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingToolbarService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.stopService(intent) }
        }
    }
}
