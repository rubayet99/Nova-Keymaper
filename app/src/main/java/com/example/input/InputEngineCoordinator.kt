package com.example.input

import android.content.Context
import android.provider.Settings
import com.example.core.model.ActionType
import com.example.core.model.CapabilityState
import com.example.core.model.ControlMapping
import com.example.core.model.InputDeviceInfo
import com.example.core.model.SystemStatus
import com.example.input.api.BackendCapabilities
import com.example.input.api.ControlCapabilityAssessment
import com.example.input.api.DispatchResult
import com.example.input.api.MappedAction
import com.example.input.backends.AccessibilityGestureBackend
import com.example.input.backends.NativeInputMonitor
import com.example.input.backends.RootBackend
import com.example.input.backends.RootDiagnosticInfo
import com.example.input.backends.ShizukuBackend
import com.example.input.backends.ShizukuDiagnosticInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class InputEngineSnapshot(
    val backends: List<BackendCapabilities> = emptyList(),
    val shizukuInfo: ShizukuDiagnosticInfo? = null,
    val rootInfo: RootDiagnosticInfo? = null,
    val accessibilityEnabled: Boolean = false,
    val accessibilityBound: Boolean = false,
    val overlayPermissionGranted: Boolean = false,
    val keyboardStatus: SystemStatus = SystemStatus.NOT_CONNECTED,
    val mouseStatus: SystemStatus = SystemStatus.NOT_CONNECTED,
    val activeBackendName: String = "Native Input Monitor (Read-Only)",
    val activeBackendState: CapabilityState = CapabilityState.LIMITED,
    val connectedDevices: List<InputDeviceInfo> = emptyList(),
    val lastRefreshedMs: Long = 0L,
)

/**
 * Coordinates capability inspection across all input backends and gates every action
 * against truthful runtime support.
 */
class InputEngineCoordinator(
    private val context: Context,
    val nativeMonitor: NativeInputMonitor,
    val accessibilityBackend: AccessibilityGestureBackend,
    val shizukuBackend: ShizukuBackend,
    val rootBackend: RootBackend,
) {
    private val _snapshot = MutableStateFlow(InputEngineSnapshot())
    val snapshot: StateFlow<InputEngineSnapshot> = _snapshot.asStateFlow()

    val connectedDevices: StateFlow<List<InputDeviceInfo>> = nativeMonitor.devices
    val lastHotplugEvent: StateFlow<String> = nativeMonitor.lastHotplugEvent

    fun start() {
        nativeMonitor.startMonitoring()
    }

    suspend fun refreshAll(): InputEngineSnapshot {
        val nativeCap = nativeMonitor.inspectCapabilities()
        val accCap = accessibilityBackend.inspectCapabilities()
        val shizukuCap = shizukuBackend.inspectCapabilities()
        val rootCap = rootBackend.inspectCapabilities()
        val shizukuInfo = shizukuBackend.inspectShizuku()
        val rootInfo = rootBackend.inspectRootEnvironment()
        val overlayGranted = runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)

        val keyboards = nativeMonitor.externalKeyboards()
        val mice = nativeMonitor.externalMice()

        val (activeName, activeState) = when {
            accCap.canDispatchAccessibilityGestures ->
                "Accessibility Gesture Service" to accCap.state
            else ->
                "Native Input Monitor (Test & Config Only)" to CapabilityState.LIMITED
        }

        val updated = InputEngineSnapshot(
            backends = listOf(nativeCap, accCap, shizukuCap, rootCap),
            shizukuInfo = shizukuInfo,
            rootInfo = rootInfo,
            accessibilityEnabled = accessibilityBackend.isEnabledInSettings(),
            accessibilityBound = accessibilityBackend.isServiceBound(),
            overlayPermissionGranted = overlayGranted,
            keyboardStatus = if (keyboards.isNotEmpty()) SystemStatus.READY else SystemStatus.NOT_CONNECTED,
            mouseStatus = if (mice.isNotEmpty()) SystemStatus.READY else SystemStatus.NOT_CONNECTED,
            activeBackendName = activeName,
            activeBackendState = activeState,
            connectedDevices = nativeMonitor.devices.value,
            lastRefreshedMs = System.currentTimeMillis(),
        )
        _snapshot.value = updated
        return updated
    }

    /**
     * Evaluates whether a specific control configuration can actually be executed
     * by any verified backend on the current device.
     */
    fun assessControl(control: ControlMapping, current: InputEngineSnapshot = _snapshot.value): ControlCapabilityAssessment {
        val accBackend = current.backends.firstOrNull { it.backendId == accessibilityBackend.id }
        val accReady = accBackend?.canDispatchAccessibilityGestures == true

        return when (control.actionType) {
            ActionType.TAP, ActionType.HOLD, ActionType.SWIPE, ActionType.KEYBOARD_SHORTCUT -> {
                if (accReady) {
                    ControlCapabilityAssessment(
                        control = control,
                        state = accBackend?.state ?: CapabilityState.LIMITED,
                        executableBackendId = accessibilityBackend.id,
                        reason = "Supported via Accessibility dispatchGesture() for user-triggered gestures (subject to Android gesture cancellation rules).",
                    )
                } else {
                    ControlCapabilityAssessment(
                        control = control,
                        state = CapabilityState.PERMISSION_REQUIRED,
                        executableBackendId = null,
                        reason = "Saved in layout. Enable Accessibility Gesture Service in Activation Center for controlled gesture dispatch.",
                    )
                }
            }
            ActionType.JOYSTICK, ActionType.MOUSE_CLICK, ActionType.MOUSE_SCROLL -> {
                ControlCapabilityAssessment(
                    control = control,
                    state = CapabilityState.UNAVAILABLE,
                    executableBackendId = null,
                    reason = "Configuration only. Sustained multi-touch joystick or cross-app mouse dispatch requires a verified privileged input backend not active on stock Android.",
                )
            }
            ActionType.CAMERA_LOOK_EXPERIMENTAL -> {
                ControlCapabilityAssessment(
                    control = control,
                    state = CapabilityState.LIMITED,
                    executableBackendId = "adb_uid2000_daemon",
                    reason = "Requires UID 2000 Wireless Debugging Daemon (1-Click Activate) for 360-degree relative pointer camera rotation.",
                )
            }
            ActionType.MACRO_COMBO -> {
                ControlCapabilityAssessment(
                    control = control,
                    state = if (accReady) CapabilityState.VERIFIED else CapabilityState.LIMITED,
                    executableBackendId = if (accReady) accessibilityBackend.id else "adb_uid2000_daemon",
                    reason = "Multi-step macro/combo sequence executed via UID 2000 Daemon or Accessibility gesture dispatch.",
                )
            }
            ActionType.MOBA_SMART_CAST -> {
                ControlCapabilityAssessment(
                    control = control,
                    state = CapabilityState.LIMITED,
                    executableBackendId = "adb_uid2000_daemon",
                    reason = "Directional MOBA skill casting aimed toward live mouse cursor vector via UID 2000 Daemon.",
                )
            }
        }
    }

    suspend fun dispatchControlledTestAction(action: MappedAction): DispatchResult {
        val accCaps = accessibilityBackend.inspectCapabilities()
        return if (accCaps.canDispatchAccessibilityGestures) {
            accessibilityBackend.dispatch(action)
        } else {
            DispatchResult.Unsupported(
                backendId = accessibilityBackend.id,
                reason = "Enable Nova Keymapper Gesture Service in Android Accessibility Settings to run controlled gesture tests.",
            )
        }
    }

    suspend fun shutdown() {
        nativeMonitor.shutdown()
        accessibilityBackend.shutdown()
        shizukuBackend.shutdown()
        rootBackend.shutdown()
    }
}
