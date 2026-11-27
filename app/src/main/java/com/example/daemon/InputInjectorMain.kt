package com.example.daemon

import android.net.LocalServerSocket
import android.net.LocalSocket
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.view.InputDevice
import android.view.InputEvent
import android.view.MotionEvent
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.lang.reflect.Method
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Privileged UID 2000 (shell) Input Injection Daemon spawned from the app's own APK via `app_process`.
 *
 * Capabilities:
 * 1. Auto-grants `android.permission.WRITE_SECURE_SETTINGS` to the host app on first boot so future
 *    1-click activations can automatically toggle `adb_wifi_enabled` without leaving the dashboard.
 * 2. Resolves `InputManager` / `InputManagerGlobal` (Android 14+) `injectInputEvent(InputEvent, int)`.
 * 3. Manages a 10-slot concurrent multi-touch pointer pool (`MultiTouchPointerEngine`).
 * 4. Translates physical keyboard + relative mouse events into:
 *    - Single Tap / Hold keys
 *    - 360° WASD / D-Pad Analog Joystick with Sprint/Walk modifier
 *    - FPS Aim / Camera Crosshair Lock (360° drag with X/Y sensitivity, smoothing, deadzone, auto-recenter)
 *    - Fire / Left-Click with optional Smart Recoil Compensation (vertical downward drag speed & delay)
 *    - Macro / Combo multi-step tap & swipe sequences with millisecond delays
 *    - Smart Cast / MOBA Skill directional casting aimed toward cursor vector
 */
object InputInjectorMain {

    const val SOCKET_NAME = "nova_keymapper_daemon_v1"
    private const val INJECT_MODE_ASYNC = 0

    private val running = AtomicBoolean(true)
    private val scheduler: ScheduledExecutorService = Executors.newScheduledThreadPool(2)

    @JvmStatic
    fun main(args: Array<String>) {
        val hostPackage = args.getOrNull(0).orEmpty()
        val authToken = args.getOrNull(1).orEmpty()

        // 1. Auto-grant WRITE_SECURE_SETTINGS to the host app on boot (strict package regex validation)
        val grantedSecureSettings = if (hostPackage.matches(Regex("^[a-zA-Z0-9._]+$"))) {
            autoGrantWriteSecureSettings(hostPackage)
        } else {
            false
        }

        // 2. Resolve hidden InputManager.injectInputEvent handle
        val injector = ReflectionInputInjector()
        val engine = MultiTouchMappingEngine(injector, scheduler)

        // 3. Bind authenticated abstract UNIX LocalServerSocket
        val server = runCatching { LocalServerSocket(SOCKET_NAME) }.getOrNull() ?: return
        val bootTimeMs = System.currentTimeMillis()

        while (running.get()) {
            val client = runCatching { server.accept() }.getOrNull() ?: continue
            scheduler.execute {
                handleClient(
                    client = client,
                    expectedToken = authToken,
                    injector = injector,
                    engine = engine,
                    grantedSecureSettings = grantedSecureSettings,
                    bootTimeMs = bootTimeMs,
                )
            }
        }
        runCatching { server.close() }
        scheduler.shutdownNow()
    }

    private fun autoGrantWriteSecureSettings(packageName: String): Boolean {
        return runCatching {
            val proc = ProcessBuilder(
                "pm",
                "grant",
                packageName,
                "android.permission.WRITE_SECURE_SETTINGS",
            ).redirectErrorStream(true).start()
            proc.waitFor(4, TimeUnit.SECONDS) && proc.exitValue() == 0
        }.getOrDefault(false)
    }

    private fun handleClient(
        client: LocalSocket,
        expectedToken: String,
        injector: ReflectionInputInjector,
        engine: MultiTouchMappingEngine,
        grantedSecureSettings: Boolean,
        bootTimeMs: Long,
    ) {
        client.use { socket ->
            val reader = BufferedReader(InputStreamReader(socket.inputStream, Charsets.UTF_8))
            val writer = BufferedWriter(OutputStreamWriter(socket.outputStream, Charsets.UTF_8))
            while (running.get()) {
                val line = reader.readLine() ?: break
                val response = processJsonCommand(
                    rawLine = line,
                    expectedToken = expectedToken,
                    injector = injector,
                    engine = engine,
                    grantedSecureSettings = grantedSecureSettings,
                    bootTimeMs = bootTimeMs,
                )
                writer.write(response.toString())
                writer.newLine()
                writer.flush()
            }
        }
    }

    private fun processJsonCommand(
        rawLine: String,
        expectedToken: String,
        injector: ReflectionInputInjector,
        engine: MultiTouchMappingEngine,
        grantedSecureSettings: Boolean,
        bootTimeMs: Long,
    ): JSONObject {
        val req = runCatching { JSONObject(rawLine) }.getOrNull()
            ?: return JSONObject().put("ok", false).put("error", "malformed_json")

        val cmd = req.optString("cmd")
        val suppliedToken = req.optString("token")
        if (expectedToken.isNotBlank() && suppliedToken != expectedToken && cmd != "PING") {
            return JSONObject().put("ok", false).put("error", "unauthorized")
        }

        return when (cmd) {
            "PING" -> JSONObject()
                .put("ok", true)
                .put("uid", Process.myUid())
                .put("pid", Process.myPid())
                .put("injectorReady", injector.isReady)
                .put("writeSecureSettingsGranted", grantedSecureSettings)
                .put("pointerLocked", engine.isPointerLocked())
                .put("activePointers", engine.activePointerCount())
                .put("uptimeMs", System.currentTimeMillis() - bootTimeMs)

            "LOAD_PROFILE" -> {
                engine.loadProfileJson(req.optJSONObject("profile"))
                JSONObject().put("ok", true).put("nodes", engine.loadedNodeCount())
            }

            "TOGGLE_POINTER_LOCK" -> {
                val locked = if (req.has("locked")) req.optBoolean("locked") else !engine.isPointerLocked()
                engine.setPointerLocked(locked)
                JSONObject().put("ok", true).put("pointerLocked", engine.isPointerLocked())
            }

            "KEY_EVENT" -> {
                val keyCode = req.optString("keyCode")
                val down = req.optBoolean("down")
                engine.onKeyEvent(keyCode, down)
                JSONObject().put("ok", true)
            }

            "MOUSE_DELTA" -> {
                val dx = req.optDouble("dx", 0.0).toFloat()
                val dy = req.optDouble("dy", 0.0).toFloat()
                engine.onMouseRelativeDelta(dx, dy)
                JSONObject().put("ok", true)
            }

            "MOUSE_BUTTON" -> {
                val button = req.optString("button")
                val down = req.optBoolean("down")
                engine.onMouseButton(button, down)
                JSONObject().put("ok", true)
            }

            "TAP" -> {
                val x = req.optDouble("x", 0.0).toFloat()
                val y = req.optDouble("y", 0.0).toFloat()
                val dur = req.optLong("durationMs", 55L).coerceIn(20L, 1500L)
                engine.dispatchOneShotTap(x, y, dur)
                JSONObject().put("ok", true)
            }

            "SWIPE" -> {
                val x1 = req.optDouble("x1", 0.0).toFloat()
                val y1 = req.optDouble("y1", 0.0).toFloat()
                val x2 = req.optDouble("x2", 0.0).toFloat()
                val y2 = req.optDouble("y2", 0.0).toFloat()
                val dur = req.optLong("durationMs", 220L).coerceIn(40L, 2000L)
                engine.dispatchOneShotSwipe(x1, y1, x2, y2, dur)
                JSONObject().put("ok", true)
            }

            "GET_FOREGROUND_PKG" -> {
                val pkg = queryForegroundPackage()
                JSONObject().put("ok", true).put("packageName", pkg.orEmpty())
            }

            "UPDATE_BARREL_CONTROL" -> {
                val speed = req.optDouble("recoilSpeed", 0.0).toFloat().coerceIn(0f, 1200f)
                val delayMs = req.optLong("recoilDelayMs", 80L).coerceIn(0L, 1000L)
                engine.updateBarrelControl(speed, delayMs)
                JSONObject().put("ok", true)
            }

            "STOP" -> {
                engine.releaseAllPointers()
                running.set(false)
                JSONObject().put("ok", true)
            }

            else -> JSONObject().put("ok", false).put("error", "unknown_cmd")
        }
    }

    private val foregroundPkgRegex = Regex("""(?:topResumedActivity|mResumedActivity|mCurrentFocus)=[^\n]*?\s([a-zA-Z0-9._]+)/[a-zA-Z0-9.${'$'}_]+""")

    private fun queryForegroundPackage(): String? {
        val commands = listOf(
            listOf("dumpsys", "activity", "activities"),
            listOf("dumpsys", "window", "displays"),
        )
        for (cmd in commands) {
            val found = runCatching {
                val proc = ProcessBuilder(cmd).redirectErrorStream(true).start()
                val text = BufferedReader(InputStreamReader(proc.inputStream, Charsets.UTF_8)).use { reader ->
                    val sb = StringBuilder()
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        val l = line!!
                        if (l.contains("topResumedActivity") || l.contains("mResumedActivity") || l.contains("mCurrentFocus")) {
                            sb.appendLine(l)
                        }
                    }
                    sb.toString()
                }
                proc.waitFor(2, TimeUnit.SECONDS)
                foregroundPkgRegex.find(text)?.groupValues?.getOrNull(1)
            }.getOrNull()
            if (!found.isNullOrBlank()) return found
        }
        return null
    }

    /**
     * Resolves Android's internal InputManager.injectInputEvent across Android 11–16 (API 30–36),
     * supporting both `android.hardware.input.InputManagerGlobal` (Android 14+) and `InputManager.getInstance()`.
     */
    private class ReflectionInputInjector {
        private var targetInstance: Any? = null
        private var injectMethod: Method? = null

        val isReady: Boolean
            get() = targetInstance != null && injectMethod != null

        init {
            val candidates = if (Build.VERSION.SDK_INT >= 34) {
                listOf(
                    "android.hardware.input.InputManagerGlobal",
                    "android.hardware.input.InputManager",
                )
            } else {
                listOf(
                    "android.hardware.input.InputManager",
                    "android.hardware.input.InputManagerGlobal",
                )
            }
            for (clsName in candidates) {
                val resolved = runCatching {
                    val cls = Class.forName(clsName)
                    val getInstance = cls.getMethod("getInstance")
                    val inst = getInstance.invoke(null)
                    val inject = cls.getMethod(
                        "injectInputEvent",
                        InputEvent::class.java,
                        Int::class.javaPrimitiveType,
                    )
                    inst to inject
                }.getOrNull()
                if (resolved != null && resolved.first != null) {
                    targetInstance = resolved.first
                    injectMethod = resolved.second
                    break
                }
            }
        }

        fun inject(event: InputEvent): Boolean {
            val inst = targetInstance ?: return false
            val method = injectMethod ?: return false
            return runCatching {
                method.invoke(inst, event, INJECT_MODE_ASYNC) as? Boolean ?: false
            }.getOrDefault(false)
        }
    }

    /**
     * 10-slot Multi-Touch Virtual Finger Pool & Keymap Runtime Engine.
     */
    private class MultiTouchMappingEngine(
        private val injector: ReflectionInputInjector,
        private val scheduler: ScheduledExecutorService,
    ) {
        private data class ActivePointer(
            val id: Int,
            val tag: String,
            var x: Float,
            var y: Float,
        )

        private data class RuntimeNode(
            val id: String,
            val name: String,
            val type: String,
            val keyCode: String,
            val xPx: Float,
            val yPx: Float,
            val radiusPx: Float,
            val sensX: Float,
            val sensY: Float,
            val recoilSpeedPxPerSec: Float,
            val recoilDelayMs: Long,
            val macroSteps: List<MacroRuntimeStep>,
        )

        private data class MacroRuntimeStep(
            val xPx: Float,
            val yPx: Float,
            val endXPx: Float?,
            val endYPx: Float?,
            val delayBeforeMs: Long,
            val holdMs: Long,
        )

        private val lock = Any()
        private val pointers = mutableListOf<ActivePointer>()
        private var gestureDownTimeMs: Long = 0L
        private var nodes: List<RuntimeNode> = emptyList()
        private var screenWidthPx: Float = 2400f
        private var screenHeightPx: Float = 1080f

        // Aim / FPS Camera state
        private var pointerLocked = false
        private var aimCurX = 1600f
        private var aimCurY = 540f
        private var aimSmoothX = 0f
        private var aimSmoothY = 0f
        private var aimSmoothing = 0.0f
        private var aimDeadzone = 0.02f

        // Cursor position for MOBA Smart Cast
        private var cursorX = 1200f
        private var cursorY = 540f

        // WASD Joystick state
        private val pressedWasd = mutableSetOf<String>()
        private var sprintModifierHeld = false

        // Smart Recoil / Barrel Control loop
        private var recoilTask: ScheduledFuture<*>? = null
        private var globalBarrelSpeedPxPerSec: Float = 0f
        private var globalBarrelDelayMs: Long = 80L

        // Free Look ("Eye" camera pan while Alt or configured key is held)
        private var freeLookHeld = false
        private var freeLookCurX = 1400f
        private var freeLookCurY = 380f

        fun isPointerLocked(): Boolean = synchronized(lock) { pointerLocked }
        fun activePointerCount(): Int = synchronized(lock) { pointers.size }
        fun loadedNodeCount(): Int = synchronized(lock) { nodes.size }

        fun updateBarrelControl(speedPxPerSec: Float, delayMs: Long) {
            synchronized(lock) {
                globalBarrelSpeedPxPerSec = speedPxPerSec.coerceIn(0f, 1200f)
                globalBarrelDelayMs = delayMs.coerceIn(0L, 1000L)
            }
        }

        fun setPointerLocked(locked: Boolean) {
            synchronized(lock) {
                pointerLocked = locked
                if (!locked) {
                    pointerUpLocked("fps_aim")
                }
            }
        }

        fun loadProfileJson(profileJson: JSONObject?) {
            if (profileJson == null) return
            synchronized(lock) {
                releaseAllPointersLocked()
                screenWidthPx = profileJson.optDouble("screenWidth", 2400.0).toFloat().coerceAtLeast(320f)
                screenHeightPx = profileJson.optDouble("screenHeight", 1080.0).toFloat().coerceAtLeast(320f)
                aimSmoothing = profileJson.optDouble("smoothing", 0.0).toFloat().coerceIn(0f, 0.9f)
                aimDeadzone = profileJson.optDouble("deadzone", 0.02).toFloat().coerceIn(0f, 0.25f)

                val arr = profileJson.optJSONArray("controls") ?: JSONArray()
                val parsed = mutableListOf<RuntimeNode>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val nx = obj.optDouble("x", 0.5).toFloat().coerceIn(0f, 1f)
                    val ny = obj.optDouble("y", 0.5).toFloat().coerceIn(0f, 1f)
                    val nw = obj.optDouble("width", 0.08).toFloat().coerceIn(0.03f, 0.45f)
                    val stepsArr = obj.optJSONArray("macroSteps")
                    val steps = buildList {
                        if (stepsArr != null) {
                            for (s in 0 until stepsArr.length()) {
                                val st = stepsArr.optJSONObject(s) ?: continue
                                add(
                                    MacroRuntimeStep(
                                        xPx = st.optDouble("x", nx.toDouble()).toFloat() * screenWidthPx,
                                        yPx = st.optDouble("y", ny.toDouble()).toFloat() * screenHeightPx,
                                        endXPx = if (st.has("endX")) st.optDouble("endX").toFloat() * screenWidthPx else null,
                                        endYPx = if (st.has("endY")) st.optDouble("endY").toFloat() * screenHeightPx else null,
                                        delayBeforeMs = st.optLong("delayMs", 60L).coerceAtLeast(15L),
                                        holdMs = st.optLong("holdMs", 50L).coerceAtLeast(20L),
                                    ),
                                )
                            }
                        }
                    }
                    parsed += RuntimeNode(
                        id = obj.optString("id", "node_$i"),
                        name = obj.optString("name", ""),
                        type = obj.optString("type", "tap_or_hold"),
                        keyCode = obj.optString("inputCode", ""),
                        xPx = nx * screenWidthPx,
                        yPx = ny * screenHeightPx,
                        radiusPx = (nw * screenHeightPx * 0.5f).coerceIn(36f, 260f),
                        sensX = obj.optDouble("sensX", 1.0).toFloat().coerceIn(0.1f, 5.0f),
                        sensY = obj.optDouble("sensY", 1.0).toFloat().coerceIn(0.1f, 5.0f),
                        recoilSpeedPxPerSec = obj.optDouble("recoilSpeed", 0.0).toFloat().coerceIn(0f, 1200f),
                        recoilDelayMs = obj.optLong("recoilDelayMs", 80L).coerceIn(0L, 1000L),
                        macroSteps = steps,
                    )
                }
                nodes = parsed
            }
        }

        fun onKeyEvent(keyCode: String, down: Boolean) {
            synchronized(lock) {
                if (keyCode == "KEY_F1" && down) {
                    pointerLocked = !pointerLocked
                    if (!pointerLocked) pointerUpLocked("fps_aim")
                    return
                }
                if (keyCode == "KEY_SHIFT_LEFT" || keyCode == "KEY_CTRL_LEFT") {
                    sprintModifierHeld = down
                    updateWasdJoystickLocked()
                    return
                }
                if (keyCode in setOf("KEY_W", "KEY_A", "KEY_S", "KEY_D")) {
                    val hasJoystick = nodes.any { it.type == "wasd_movement" || it.type == "joystick_region" }
                    if (hasJoystick) {
                        if (down) pressedWasd.add(keyCode) else pressedWasd.remove(keyCode)
                        updateWasdJoystickLocked()
                        return
                    }
                }

                // Free Look ("Eye" button) hold check
                val freeLookNode = nodes.firstOrNull {
                    it.name.contains("Free Look", ignoreCase = true) ||
                        it.id.contains("free_look", ignoreCase = true)
                }
                if (freeLookNode != null && (keyCode.equals(freeLookNode.keyCode, ignoreCase = true) || keyCode == "KEY_ALT_LEFT")) {
                    freeLookHeld = down
                    if (down) {
                        freeLookCurX = freeLookNode.xPx
                        freeLookCurY = freeLookNode.yPx
                        pointerDownLocked("free_look_eye", freeLookCurX, freeLookCurY)
                    } else {
                        pointerUpLocked("free_look_eye")
                    }
                    return
                }

                // Multi-binding support: trigger EVERY node bound to this keyCode
                val matching = nodes.filter { it.keyCode.equals(keyCode, ignoreCase = true) }
                matching.forEach { node ->
                    when (node.type) {
                        "macro_combo" -> if (down) runMacroSequence(node)
                        "moba_smart_cast" -> handleMobaSmartCastLocked(node, down)
                        else -> {
                            val tag = "key_${node.id}"
                            if (down) pointerDownLocked(tag, node.xPx, node.yPx) else pointerUpLocked(tag)
                        }
                    }
                }
            }
        }

        fun onMouseButton(button: String, down: Boolean) {
            synchronized(lock) {
                if (button == "MOUSE_MIDDLE" && down) {
                    pointerLocked = !pointerLocked
                    if (!pointerLocked) pointerUpLocked("fps_aim")
                    return
                }
                val matching = nodes.filter { it.keyCode.equals(button, ignoreCase = true) }
                matching.forEach { node ->
                    val tag = "mouse_${node.id}"
                    if (down) {
                        pointerDownLocked(tag, node.xPx, node.yPx)
                        val effectiveRecoil = maxOf(node.recoilSpeedPxPerSec, globalBarrelSpeedPxPerSec)
                        val effectiveDelay = if (node.recoilSpeedPxPerSec > 1f) node.recoilDelayMs else globalBarrelDelayMs
                        if (button == "MOUSE_LEFT" && effectiveRecoil > 1f) {
                            startRecoilCompensationLocked(node, effectiveRecoil, effectiveDelay)
                        }
                    } else {
                        if (button == "MOUSE_LEFT") {
                            stopRecoilCompensationLocked()
                        }
                        pointerUpLocked(tag)
                    }
                }
            }
        }

        fun onMouseRelativeDelta(rawDx: Float, rawDy: Float) {
            synchronized(lock) {
                if (freeLookHeld && pointers.any { it.tag == "free_look_eye" }) {
                    freeLookCurX = (freeLookCurX + rawDx * 1.15f).coerceIn(24f, screenWidthPx - 24f)
                    freeLookCurY = (freeLookCurY + rawDy * 1.15f).coerceIn(24f, screenHeightPx - 24f)
                    pointerMoveLocked("free_look_eye", freeLookCurX, freeLookCurY)
                    return
                }
                if (!pointerLocked) {
                    cursorX = (cursorX + rawDx).coerceIn(0f, screenWidthPx)
                    cursorY = (cursorY + rawDy).coerceIn(0f, screenHeightPx)
                    return
                }
                val aimNode = nodes.firstOrNull {
                    it.type == "camera_look_experimental" && !it.name.contains("Free Look", ignoreCase = true)
                } ?: nodes.firstOrNull { it.type == "camera_look_experimental" } ?: return
                val mag = hypot(rawDx.toDouble(), rawDy.toDouble()).toFloat()
                if (mag < aimDeadzone * 25f) return

                val alpha = 1f - aimSmoothing
                aimSmoothX = aimSmoothX * aimSmoothing + rawDx * aimNode.sensX * alpha
                aimSmoothY = aimSmoothY * aimSmoothing + rawDy * aimNode.sensY * alpha

                if (pointers.none { it.tag == "fps_aim" }) {
                    aimCurX = aimNode.xPx
                    aimCurY = aimNode.yPx
                    pointerDownLocked("fps_aim", aimCurX, aimCurY)
                }

                val nextX = aimCurX + aimSmoothX
                val nextY = aimCurY + aimSmoothY
                val margin = 48f
                if (nextX < margin || nextX > screenWidthPx - margin || nextY < margin || nextY > screenHeightPx - margin) {
                    // Edge recenter to sustain infinite 360-degree camera rotation
                    pointerUpLocked("fps_aim")
                    aimCurX = aimNode.xPx
                    aimCurY = aimNode.yPx
                    pointerDownLocked("fps_aim", aimCurX, aimCurY)
                } else {
                    aimCurX = nextX
                    aimCurY = nextY
                    pointerMoveLocked("fps_aim", aimCurX, aimCurY)
                }
            }
        }

        private fun updateWasdJoystickLocked() {
            val joy = nodes.firstOrNull { it.type == "wasd_movement" || it.type == "joystick_region" } ?: return
            var vx = 0f
            var vy = 0f
            if ("KEY_A" in pressedWasd) vx -= 1f
            if ("KEY_D" in pressedWasd) vx += 1f
            if ("KEY_W" in pressedWasd) vy -= 1f
            if ("KEY_S" in pressedWasd) vy += 1f

            if (vx == 0f && vy == 0f) {
                pointerUpLocked("wasd_joy")
                return
            }

            val len = hypot(vx.toDouble(), vy.toDouble()).toFloat().coerceAtLeast(1f)
            val modifierScale = if (sprintModifierHeld) 0.55f else 1.0f
            val targetX = (joy.xPx + (vx / len) * joy.radiusPx * modifierScale).coerceIn(1f, screenWidthPx - 1f)
            val targetY = (joy.yPx + (vy / len) * joy.radiusPx * modifierScale).coerceIn(1f, screenHeightPx - 1f)

            if (pointers.none { it.tag == "wasd_joy" }) {
                pointerDownLocked("wasd_joy", joy.xPx, joy.yPx)
            }
            pointerMoveLocked("wasd_joy", targetX, targetY)
        }

        private fun handleMobaSmartCastLocked(node: RuntimeNode, down: Boolean) {
            val tag = "moba_${node.id}"
            if (down) {
                val dx = cursorX - (screenWidthPx * 0.5f)
                val dy = cursorY - (screenHeightPx * 0.5f)
                val angle = kotlin.math.atan2(dy.toDouble(), dx.toDouble())
                val castX = (node.xPx + cos(angle).toFloat() * node.radiusPx).coerceIn(1f, screenWidthPx - 1f)
                val castY = (node.yPx + sin(angle).toFloat() * node.radiusPx).coerceIn(1f, screenHeightPx - 1f)
                pointerDownLocked(tag, node.xPx, node.yPx)
                pointerMoveLocked(tag, castX, castY)
            } else {
                pointerUpLocked(tag)
            }
        }

        private fun startRecoilCompensationLocked(
            fireNode: RuntimeNode,
            recoilSpeedPxPerSec: Float,
            recoilDelayMs: Long,
        ) {
            stopRecoilCompensationLocked()
            val stepPx = recoilSpeedPxPerSec / 60f // 60Hz vertical pull
            recoilTask = scheduler.scheduleAtFixedRate(
                {
                    synchronized(lock) {
                        if (pointers.any { it.tag == "mouse_${fireNode.id}" }) {
                            onMouseRelativeDelta(0f, stepPx)
                        } else {
                            stopRecoilCompensationLocked()
                        }
                    }
                },
                recoilDelayMs,
                16L,
                TimeUnit.MILLISECONDS,
            )
        }

        private fun stopRecoilCompensationLocked() {
            recoilTask?.cancel(false)
            recoilTask = null
        }

        private fun runMacroSequence(node: RuntimeNode) {
            val steps = node.macroSteps.ifEmpty {
                listOf(MacroRuntimeStep(node.xPx, node.yPx, null, null, 20L, 55L))
            }
            scheduler.execute {
                steps.forEach { step ->
                    runCatching { Thread.sleep(step.delayBeforeMs) }
                    if (step.endXPx != null && step.endYPx != null) {
                        dispatchOneShotSwipe(step.xPx, step.yPx, step.endXPx, step.endYPx, step.holdMs)
                    } else {
                        dispatchOneShotTap(step.xPx, step.yPx, step.holdMs)
                    }
                }
            }
        }

        fun dispatchOneShotTap(x: Float, y: Float, durationMs: Long) {
            val tag = "tap_${System.nanoTime()}"
            synchronized(lock) { pointerDownLocked(tag, x, y) }
            scheduler.schedule(
                { synchronized(lock) { pointerUpLocked(tag) } },
                durationMs,
                TimeUnit.MILLISECONDS,
            )
        }

        fun dispatchOneShotSwipe(x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Long) {
            val tag = "swipe_${System.nanoTime()}"
            val frames = (durationMs / 16L).toInt().coerceIn(3, 60)
            scheduler.execute {
                synchronized(lock) { pointerDownLocked(tag, x1, y1) }
                for (i in 1..frames) {
                    runCatching { Thread.sleep(durationMs / frames) }
                    val t = i.toFloat() / frames.toFloat()
                    synchronized(lock) {
                        pointerMoveLocked(tag, x1 + (x2 - x1) * t, y1 + (y2 - y1) * t)
                    }
                }
                synchronized(lock) { pointerUpLocked(tag) }
            }
        }

        fun releaseAllPointers() {
            synchronized(lock) { releaseAllPointersLocked() }
        }

        private fun releaseAllPointersLocked() {
            stopRecoilCompensationLocked()
            val tags = pointers.map { it.tag }
            tags.forEach { pointerUpLocked(it) }
        }

        private fun pointerDownLocked(tag: String, x: Float, y: Float) {
            if (pointers.size >= MAX_POINTERS) return
            if (pointers.any { it.tag == tag }) {
                pointerMoveLocked(tag, x, y)
                return
            }
            val usedIds = pointers.map { it.id }.toSet()
            val freeId = (0 until MAX_POINTERS).firstOrNull { it !in usedIds } ?: return
            val now = SystemClock.uptimeMillis()
            if (pointers.isEmpty()) {
                gestureDownTimeMs = now
            }
            pointers.add(ActivePointer(freeId, tag, x, y))
            val index = pointers.lastIndex
            val action = if (pointers.size == 1) {
                MotionEvent.ACTION_DOWN
            } else {
                MotionEvent.ACTION_POINTER_DOWN or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
            }
            emitMotionEventLocked(action, now)
        }

        private fun pointerMoveLocked(tag: String, x: Float, y: Float) {
            val ptr = pointers.firstOrNull { it.tag == tag } ?: return
            ptr.x = x
            ptr.y = y
            emitMotionEventLocked(MotionEvent.ACTION_MOVE, SystemClock.uptimeMillis())
        }

        private fun pointerUpLocked(tag: String) {
            val index = pointers.indexOfFirst { it.tag == tag }
            if (index < 0) return
            val now = SystemClock.uptimeMillis()
            val action = if (pointers.size == 1) {
                MotionEvent.ACTION_UP
            } else {
                MotionEvent.ACTION_POINTER_UP or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
            }
            emitMotionEventLocked(action, now)
            pointers.removeAt(index)
        }

        private fun emitMotionEventLocked(action: Int, eventTimeMs: Long) {
            val count = pointers.size
            if (count == 0) return
            val props = Array(count) { i ->
                MotionEvent.PointerProperties().apply {
                    id = pointers[i].id
                    toolType = MotionEvent.TOOL_TYPE_FINGER
                }
            }
            val coords = Array(count) { i ->
                MotionEvent.PointerCoords().apply {
                    x = pointers[i].x
                    y = pointers[i].y
                    pressure = 1.0f
                    size = 0.05f
                }
            }
            val event = MotionEvent.obtain(
                gestureDownTimeMs,
                eventTimeMs,
                action,
                count,
                props,
                coords,
                0,
                0,
                1.0f,
                1.0f,
                0,
                0,
                InputDevice.SOURCE_TOUCHSCREEN,
                0,
            )
            try {
                injector.inject(event)
            } finally {
                event.recycle()
            }
        }

        companion object {
            private const val MAX_POINTERS = 10
        }
    }
}
