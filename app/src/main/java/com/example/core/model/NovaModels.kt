package com.example.core.model

import kotlin.math.roundToInt

/** Shared status vocabulary (Master Spec Section 14) */
enum class SystemStatus {
    NOT_INSTALLED,
    NOT_CONNECTED,
    UNAUTHORIZED,
    OFFLINE,
    PERMISSION_REQUIRED,
    RUNNING,
    READY,
    LIMITED,
    UNAVAILABLE,
    NOT_TESTED,
    FAILED,
}

/** Input backend capability states (Master Spec Section 7.2) */
enum class CapabilityState {
    VERIFIED,
    LIMITED,
    UNAVAILABLE,
    NOT_TESTED,
    PERMISSION_REQUIRED,
}

enum class InputSourceType(val wireValue: String, val label: String) {
    KEYBOARD("keyboard", "Keyboard"),
    MOUSE("mouse", "Mouse"),
    GAMEPAD("gamepad", "Gamepad"),
    UNKNOWN("unknown", "Unknown");

    companion object {
        fun fromWire(value: String): InputSourceType =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: UNKNOWN
    }
}

enum class ControlType(
    val wireValue: String,
    val displayName: String,
    val defaultAction: ActionType,
    val defaultRequirement: String,
    val defaultSize: Float,
) {
    TAP_POINT("tap_or_hold", "Tap Point", ActionType.TAP, "accessibility_gesture_or_verified_backend", 0.075f),
    HOLD_POINT("hold_point", "Hold Point", ActionType.HOLD, "accessibility_gesture_or_verified_backend", 0.075f),
    JOYSTICK_REGION("joystick_region", "D-Pad / Joystick", ActionType.JOYSTICK, "verified_backend", 0.18f),
    WASD_MOVEMENT("wasd_movement", "WASD Movement", ActionType.JOYSTICK, "verified_backend", 0.18f),
    ACTION_BUTTON("action_button", "Action Button", ActionType.TAP, "accessibility_gesture_or_verified_backend", 0.08f),
    MOUSE_BUTTON("mouse_button", "Mouse Click", ActionType.MOUSE_CLICK, "verified_backend", 0.075f),
    SCROLL_BINDING("scroll_binding", "Mouse Scroll", ActionType.MOUSE_SCROLL, "verified_backend", 0.08f),
    SWIPE_PATH("swipe_path", "Swipe Path", ActionType.SWIPE, "accessibility_gesture_or_verified_backend", 0.14f),
    CAMERA_LOOK_EXPERIMENTAL("camera_look_experimental", "Aim / Camera", ActionType.CAMERA_LOOK_EXPERIMENTAL, "uid2000_daemon_or_verified_backend", 0.16f),
    MACRO_COMBO("macro_combo", "Macro / Combo", ActionType.MACRO_COMBO, "uid2000_daemon_or_accessibility", 0.085f),
    MOBA_SMART_CAST("moba_smart_cast", "MOBA Smart Cast", ActionType.MOBA_SMART_CAST, "uid2000_daemon_or_verified_backend", 0.14f),
    KEYBOARD_SHORTCUT("keyboard_shortcut", "Key Shortcut", ActionType.KEYBOARD_SHORTCUT, "accessibility_gesture_or_verified_backend", 0.08f);

    companion object {
        fun fromWire(value: String): ControlType? =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
    }
}

enum class ActionType(
    val wireValue: String,
    val label: String,
    val targetWire: String,
) {
    TAP("tap", "Tap", "touch_point"),
    HOLD("hold", "Hold", "touch_point"),
    SWIPE("swipe", "Swipe", "touch_path"),
    JOYSTICK("joystick", "Joystick", "touch_region"),
    MOUSE_CLICK("mouse_click", "Mouse Click", "touch_point"),
    MOUSE_SCROLL("mouse_scroll", "Mouse Scroll", "scroll_region"),
    CAMERA_LOOK_EXPERIMENTAL("camera_look_experimental", "Aim / Camera Lock", "camera_look"),
    MACRO_COMBO("macro_combo", "Macro Sequence", "macro_sequence"),
    MOBA_SMART_CAST("moba_smart_cast", "MOBA Smart Cast", "directional_cast"),
    KEYBOARD_SHORTCUT("keyboard_shortcut", "Keyboard Shortcut", "touch_point");

    companion object {
        fun fromWire(value: String): ActionType? =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
    }
}

data class ControlMapping(
    val id: String,
    val name: String,
    val type: ControlType,
    val inputDevice: InputSourceType,
    val inputCode: String,
    val actionType: ActionType,
    val x: Float,
    val y: Float,
    val width: Float = type.defaultSize,
    val height: Float = type.defaultSize,
    val enabled: Boolean = true,
    val holdBehavior: String = "while_pressed",
    val sensitivityMultiplier: Float = 1.0f,
    val groupId: String? = null,
    val runtimeRequirement: String = type.defaultRequirement,
)

data class SensitivitySettings(
    val x: Float = 1.0f,
    val y: Float = 1.0f,
    val invertX: Boolean = false,
    val invertY: Boolean = false,
    val smoothing: Float = 0.0f, // Default OFF per Spec 6.5 (latency trade-off)
)

data class DisplayReference(
    val orientation: String = "landscape",
    val width: Int = 2400,
    val height: Int = 1080,
    val coordinateSpace: String = "normalized",
)

data class GameInfo(
    val packageName: String,
    val name: String,
    val isGameCategory: Boolean = false,
    val versionName: String = "",
    val profileCount: Int = 0,
    val lastEditedAt: String? = null,
)

data class KeymapProfile(
    val schemaVersion: Int = 1,
    val profileId: String,
    val profileName: String,
    val createdAt: String,
    val updatedAt: String,
    val gameName: String,
    val gamePackageName: String,
    val displayReference: DisplayReference = DisplayReference(),
    val preferredBackend: String = "auto",
    val sensitivity: SensitivitySettings = SensitivitySettings(),
    val controls: List<ControlMapping> = emptyList(),
    val isDefault: Boolean = false,
    val appVersion: String = "1.0.0",
    val notes: String = "",
    val referenceImageUri: String? = null,
)

data class InputDeviceInfo(
    val runtimeDeviceId: Int,
    val name: String,
    val descriptorHash: String,
    val isExternal: Boolean,
    val isVirtual: Boolean,
    val hasKeyboard: Boolean,
    val hasAlphaNumericKeyboard: Boolean,
    val hasMouse: Boolean,
    val hasRelativeMouse: Boolean,
    val hasTouchpad: Boolean,
    val hasGamepad: Boolean,
    val hasScrollAxes: Boolean,
    val sourceFlags: List<String>,
    val vendorId: Int,
    val productId: Int,
)

data class ObservedKeyEvent(
    val timestampMs: Long,
    val action: String, // DOWN / UP
    val keyCode: Int,
    val keyName: String,
    val scanCode: Int,
    val unicodeChar: String,
    val repeatCount: Int,
    val deviceName: String,
    val runtimeDeviceId: Int,
)

data class ObservedMouseEvent(
    val timestampMs: Long,
    val eventType: String, // MOVE / PRESS / RELEASE / SCROLL
    val x: Float,
    val y: Float,
    val deltaX: Float,
    val deltaY: Float,
    val scrollX: Float,
    val scrollY: Float,
    val buttonsPressed: Set<String>,
    val sourceSummary: String,
)

data class CalibrationSnapshot(
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val densityDpi: Int = 0,
    val orientation: String = "portrait",
    val safeInsetTopPx: Int = 0,
    val safeInsetBottomPx: Int = 0,
    val safeInsetLeftPx: Int = 0,
    val safeInsetRightPx: Int = 0,
    val calibratedAtIso: String = "",
)

/**
 * Pure normalized [0.0, 1.0] <-> pixel coordinate conversion utilities (Spec Section 11 & 16.1).
 */
object CoordinateNormalizer {
    fun toNormalized(px: Float, dimensionPx: Float): Float {
        if (!px.isFinite() || !dimensionPx.isFinite() || dimensionPx <= 0f) return 0f
        return (px / dimensionPx).coerceIn(0f, 1f)
    }

    fun toPixel(normalized: Float, dimensionPx: Float): Float {
        if (!normalized.isFinite() || !dimensionPx.isFinite() || dimensionPx <= 0f) return 0f
        return normalized.coerceIn(0f, 1f) * dimensionPx
    }

    fun snapNormalized(value: Float, gridDivisions: Int = 20): Float {
        if (!value.isFinite() || gridDivisions <= 1) return value.coerceIn(0f, 1f)
        val step = 1f / gridDivisions.toFloat()
        val snapped = (value / step).roundToInt() * step
        return snapped.coerceIn(0f, 1f)
    }

    fun clampSize(size: Float): Float {
        if (!size.isFinite()) return 0.08f
        return size.coerceIn(0.03f, 0.45f)
    }
}
