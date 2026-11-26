package com.example.input.backends

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import com.example.core.model.ActionType
import com.example.core.model.CapabilityState
import com.example.core.model.SystemStatus
import com.example.input.api.BackendCapabilities
import com.example.input.api.BackendResult
import com.example.input.api.DispatchResult
import com.example.input.api.InputBackend
import com.example.input.api.MappedAction
import com.example.service.accessibility.NovaAccessibilityService

/**
 * Accessibility gesture backend using official Android dispatchGesture() API.
 * Honestly reports LIMITED capability even when enabled, because Accessibility gestures
 * can cancel active user gestures and cannot provide unrestricted global mouse-look.
 */
class AccessibilityGestureBackend(private val context: Context) : InputBackend {

    override val id: String = "accessibility_gesture"

    fun isEnabledInSettings(): Boolean {
        val enabledServices = runCatching {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            )
        }.getOrNull().orEmpty()
        if (enabledServices.isBlank()) return false
        val expected = ComponentName(context, NovaAccessibilityService::class.java)
        return enabledServices.split(':').any { entry ->
            val component = ComponentName.unflattenFromString(entry)
            component == expected
        }
    }

    fun isServiceBound(): Boolean = NovaAccessibilityService.instance != null

    override suspend fun inspectCapabilities(): BackendCapabilities {
        val bound = isServiceBound()
        val enabledInSettings = isEnabledInSettings()
        val verifiedRuns = NovaAccessibilityService.verifiedGestureCount.value

        return when {
            bound -> BackendCapabilities(
                backendId = id,
                displayName = "Accessibility Gesture Service",
                canObserveAppFocusedKeyboard = false,
                canObserveAppFocusedMouse = false,
                canDispatchAccessibilityGestures = true,
                canPerformPrivilegedInputInjection = false,
                supportedActions = setOf(ActionType.TAP, ActionType.HOLD, ActionType.SWIPE, ActionType.KEYBOARD_SHORTCUT),
                state = if (verifiedRuns > 0) CapabilityState.VERIFIED else CapabilityState.LIMITED,
                systemStatus = SystemStatus.RUNNING,
                explanation = if (verifiedRuns > 0) {
                    "Service connected and $verifiedRuns test gesture(s) completed. Supports user-triggered tap, hold, and swipe gestures within Android Accessibility limits."
                } else {
                    "Service connected. Run the controlled Gesture Test to verify on this device. Limited to Accessibility gesture API."
                },
                limitations = listOf(
                    "dispatchGesture() can cancel touch gestures already in progress.",
                    "Does not support unrestricted low-level input injection or universal 3D camera mouse-look.",
                    "Does not read screen content or intercept keystrokes in other apps.",
                ),
            )
            enabledInSettings -> BackendCapabilities(
                backendId = id,
                displayName = "Accessibility Gesture Service",
                canObserveAppFocusedKeyboard = false,
                canObserveAppFocusedMouse = false,
                canDispatchAccessibilityGestures = false,
                canPerformPrivilegedInputInjection = false,
                supportedActions = emptySet(),
                state = CapabilityState.LIMITED,
                systemStatus = SystemStatus.OFFLINE,
                explanation = "Enabled in Android Settings, but service binder is not currently connected. Toggle the service off and back on in Accessibility Settings.",
                limitations = listOf("Service is not bound to the current process."),
            )
            else -> BackendCapabilities(
                backendId = id,
                displayName = "Accessibility Gesture Service",
                canObserveAppFocusedKeyboard = false,
                canObserveAppFocusedMouse = false,
                canDispatchAccessibilityGestures = false,
                canPerformPrivilegedInputInjection = false,
                supportedActions = emptySet(),
                state = CapabilityState.PERMISSION_REQUIRED,
                systemStatus = SystemStatus.PERMISSION_REQUIRED,
                explanation = "User must manually enable Nova Keymapper Gesture Service in Android Accessibility Settings after reviewing the disclosure.",
                limitations = listOf(
                    "Android never allows apps to silently enable Accessibility Services.",
                    "Even when enabled, only controlled tap/hold/swipe gestures are supported.",
                ),
            )
        }
    }

    override suspend fun initialize(): BackendResult {
        val service = NovaAccessibilityService.instance
        return if (service != null) {
            BackendResult.Ready("NovaAccessibilityService is connected.")
        } else {
            BackendResult.Unavailable(
                reason = "Accessibility Service is not enabled or not connected.",
                status = SystemStatus.PERMISSION_REQUIRED,
            )
        }
    }

    override suspend fun dispatch(action: MappedAction): DispatchResult {
        val service = NovaAccessibilityService.instance
            ?: return DispatchResult.Unsupported(
                backendId = id,
                reason = "NovaAccessibilityService is not enabled.",
            )
        val record = when (action) {
            is MappedAction.Tap -> service.performTapGesture(action.xPx, action.yPx, action.durationMs)
            is MappedAction.Hold -> service.performTapGesture(action.xPx, action.yPx, action.durationMs)
            is MappedAction.Swipe -> service.performSwipeGesture(
                action.startXPx,
                action.startYPx,
                action.endXPx,
                action.endYPx,
                action.durationMs,
            )
        }
        return when (record.outcome) {
            "COMPLETED" -> DispatchResult.Dispatched(id, record.description)
            "CANCELLED" -> DispatchResult.Cancelled(id, "${record.description} cancelled by system/user touch.")
            else -> DispatchResult.Failed(id, "Gesture dispatch rejected by Android (${record.outcome}).")
        }
    }

    override suspend fun shutdown() {
        // Lifecycle managed by Android AccessibilityService framework.
    }
}
