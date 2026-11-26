package com.example.input.backends

import android.content.Context
import android.hardware.input.InputManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.MotionEvent
import com.example.core.model.ActionType
import com.example.core.model.CapabilityState
import com.example.core.model.InputDeviceInfo
import com.example.core.model.SystemStatus
import com.example.input.api.BackendCapabilities
import com.example.input.api.BackendResult
import com.example.input.api.DispatchResult
import com.example.input.api.InputBackend
import com.example.input.api.MappedAction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest

/**
 * Monitors real Android InputManager devices and focused-window input capabilities.
 * Never claims global cross-app input interception.
 */
class NativeInputMonitor(private val context: Context) : InputBackend {

    override val id: String = "native_input_monitor"

    private val inputManager: InputManager? =
        context.getSystemService(Context.INPUT_SERVICE) as? InputManager

    private val _devices = MutableStateFlow<List<InputDeviceInfo>>(emptyList())
    val devices: StateFlow<List<InputDeviceInfo>> = _devices.asStateFlow()

    private val _lastHotplugEvent = MutableStateFlow("No device hotplug events observed yet.")
    val lastHotplugEvent: StateFlow<String> = _lastHotplugEvent.asStateFlow()

    private var listenerRegistered = false

    private val deviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) {
            val name = InputDevice.getDevice(deviceId)?.name ?: "Device #$deviceId"
            _lastHotplugEvent.value = "Connected: $name"
            refreshDevices()
        }

        override fun onInputDeviceRemoved(deviceId: Int) {
            _lastHotplugEvent.value = "Disconnected: runtime device #$deviceId"
            refreshDevices()
        }

        override fun onInputDeviceChanged(deviceId: Int) {
            val name = InputDevice.getDevice(deviceId)?.name ?: "Device #$deviceId"
            _lastHotplugEvent.value = "Changed: $name"
            refreshDevices()
        }
    }

    fun startMonitoring() {
        refreshDevices()
        val manager = inputManager ?: return
        if (!listenerRegistered) {
            runCatching {
                manager.registerInputDeviceListener(deviceListener, Handler(Looper.getMainLooper()))
                listenerRegistered = true
            }
        }
    }

    fun stopMonitoring() {
        val manager = inputManager ?: return
        if (listenerRegistered) {
            runCatching { manager.unregisterInputDeviceListener(deviceListener) }
            listenerRegistered = false
        }
    }

    fun refreshDevices(): List<InputDeviceInfo> {
        val manager = inputManager
        val ids = runCatching { manager?.inputDeviceIds ?: InputDevice.getDeviceIds() }
            .getOrElse { IntArray(0) }
        val found = ids.toList().mapNotNull { id ->
            runCatching { InputDevice.getDevice(id) }.getOrNull()?.toDeviceInfo()
        }.sortedWith(compareByDescending<InputDeviceInfo> { it.isExternal }.thenBy { it.name })
        _devices.value = found
        return found
    }

    fun externalKeyboards(): List<InputDeviceInfo> =
        _devices.value.filter { it.hasKeyboard && !it.isVirtual && (it.isExternal || it.hasAlphaNumericKeyboard) }

    fun externalMice(): List<InputDeviceInfo> =
        _devices.value.filter { (it.hasMouse || it.hasRelativeMouse || it.hasTouchpad) && !it.isVirtual }

    override suspend fun inspectCapabilities(): BackendCapabilities {
        val list = refreshDevices()
        val kbCount = list.count { it.hasKeyboard && !it.isVirtual && (it.isExternal || it.hasAlphaNumericKeyboard) }
        val mouseCount = list.count { (it.hasMouse || it.hasRelativeMouse) && !it.isVirtual }
        return BackendCapabilities(
            backendId = id,
            displayName = "Native Input Monitor",
            canObserveAppFocusedKeyboard = true,
            canObserveAppFocusedMouse = true,
            canDispatchAccessibilityGestures = false,
            canPerformPrivilegedInputInjection = false,
            supportedActions = emptySet(),
            state = CapabilityState.VERIFIED,
            systemStatus = SystemStatus.READY,
            explanation = "Observes InputDevice hardware ($kbCount keyboard, $mouseCount mouse detected) and receives key/pointer events inside Nova Keymapper's own focused screens.",
            limitations = listOf(
                "Android routes keyboard/mouse events only to the currently focused window.",
                "Native InputManager cannot globally intercept or inject events into third-party games.",
            ),
        )
    }

    override suspend fun initialize(): BackendResult {
        startMonitoring()
        return BackendResult.Ready("Native InputManager listener active.")
    }

    override suspend fun dispatch(action: MappedAction): DispatchResult =
        DispatchResult.Unsupported(
            backendId = id,
            reason = "NativeInputMonitor is read-only for device discovery and focused-window tests; it cannot inject touch events.",
        )

    override suspend fun shutdown() {
        stopMonitoring()
    }

    private fun InputDevice.toDeviceInfo(): InputDeviceInfo {
        val src = sources
        val flags = buildList {
            if (src and InputDevice.SOURCE_KEYBOARD == InputDevice.SOURCE_KEYBOARD) add("KEYBOARD")
            if (src and InputDevice.SOURCE_MOUSE == InputDevice.SOURCE_MOUSE) add("MOUSE")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                src and InputDevice.SOURCE_MOUSE_RELATIVE == InputDevice.SOURCE_MOUSE_RELATIVE
            ) {
                add("MOUSE_RELATIVE")
            }
            if (src and InputDevice.SOURCE_TOUCHPAD == InputDevice.SOURCE_TOUCHPAD) add("TOUCHPAD")
            if (src and InputDevice.SOURCE_TOUCHSCREEN == InputDevice.SOURCE_TOUCHSCREEN) add("TOUCHSCREEN")
            if (src and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD) add("GAMEPAD")
            if (src and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK) add("JOYSTICK")
            if (src and InputDevice.SOURCE_DPAD == InputDevice.SOURCE_DPAD) add("DPAD")
            if (src and InputDevice.SOURCE_STYLUS == InputDevice.SOURCE_STYLUS) add("STYLUS")
        }
        val hasVScroll = getMotionRange(MotionEvent.AXIS_VSCROLL) != null
        val hasHScroll = getMotionRange(MotionEvent.AXIS_HSCROLL) != null
        val externalFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            isExternal
        } else {
            !isVirtual && (src and InputDevice.SOURCE_MOUSE == InputDevice.SOURCE_MOUSE ||
                keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC)
        }
        val rawDesc = "${descriptor.orEmpty()}|${name.orEmpty()}|$vendorId|$productId"
        return InputDeviceInfo(
            runtimeDeviceId = id,
            name = name.orEmpty().ifBlank { "Unnamed Input Device" },
            descriptorHash = sha256Short(rawDesc),
            isExternal = externalFlag,
            isVirtual = isVirtual,
            hasKeyboard = (src and InputDevice.SOURCE_KEYBOARD == InputDevice.SOURCE_KEYBOARD),
            hasAlphaNumericKeyboard = keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC,
            hasMouse = (src and InputDevice.SOURCE_MOUSE == InputDevice.SOURCE_MOUSE),
            hasRelativeMouse = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                (src and InputDevice.SOURCE_MOUSE_RELATIVE == InputDevice.SOURCE_MOUSE_RELATIVE),
            hasTouchpad = (src and InputDevice.SOURCE_TOUCHPAD == InputDevice.SOURCE_TOUCHPAD),
            hasGamepad = (src and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD) ||
                (src and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK),
            hasScrollAxes = hasVScroll || hasHScroll,
            sourceFlags = flags.ifEmpty { listOf("OTHER(0x${src.toString(16)})") },
            vendorId = vendorId,
            productId = productId,
        )
    }

    private fun sha256Short(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.take(8).joinToString("") { "%02x".format(it) }
    }
}
