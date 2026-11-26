# NOVA KEYMAPPER — Phase 0 Technical Feasibility & Capability Report

**Product:** NOVA KEYMAPPER (Android)  
**Version:** 1.0.0  
**Scope:** Native Android Kotlin + Jetpack Compose application (Windows WPF companion is built separately in a .NET environment per Master Spec Section 0).

---

## 1. Implemented Architecture & Real Android APIs

| Component | Android API / Technology Used | Scope & Truthful Status |
|---|---|---|
| **NativeInputMonitor** | `android.hardware.input.InputManager`, `InputDevice`, `InputDeviceListener` | **VERIFIED** for device enumeration, hotplug detection, and focused-window key/pointer observation inside Nova Keymapper. Does **not** intercept global input from other apps. |
| **Keyboard Test Screen** | Compose `Modifier.onPreviewKeyEvent`, `android.view.KeyEvent`, `InputDevice.getDevice()` | **VERIFIED** for focused-window key-down/key-up observation. Never generates synthetic or fake key events. |
| **Mouse Test Screen** | Compose `Modifier.pointerInput`, `PointerEventType.Move/Press/Release/Scroll`, button state flags | **VERIFIED** for focused-window pointer position, left/right/middle click, and scroll wheel events. Does not claim global mouse capture or universal 3D camera-look. |
| **Game Library** | `PackageManager.queryIntentActivities` with targeted `<queries>` (`ACTION_MAIN` / `CATEGORY_LAUNCHER`) | **VERIFIED** privacy-conscious app discovery without `QUERY_ALL_PACKAGES`. Manual package verification confirms installation before adding. |
| **Mapping Editor & Persistence** | Jetpack Compose Canvas + drag gestures, Room (`NovaDatabase`), DataStore (`AppPreferencesRepository`), SAF (`CreateDocument` / `OpenDocument`), Android Photo Picker (`PickVisualMedia`) | **VERIFIED** normalized `[0.0, 1.0]` layout editing, Undo/Redo, Control Inspector, physical key-binding capture, conflict-resolved JSON v1 import/export, and local backup restore. |
| **AccessibilityGestureBackend** | `AccessibilityService.dispatchGesture()` (`canRetrieveWindowContent="false"`) | **LIMITED / PERMISSION_REQUIRED** until manually enabled by the user in Android Accessibility Settings after disclosure. Supports controlled tap/hold/swipe gestures only; subject to Android gesture cancellation rules. |
| **ShizukuBackend** | `PackageManager.getPackageInfo("moe.shizuku.privileged.api")` + safe ContentProvider binder reachability check | **UNAVAILABLE / PERMISSION_REQUIRED** depending on physical device setup. Truthfully reports `NOT_INSTALLED`, `OFFLINE`, or `PERMISSION_REQUIRED`. Never claims `INJECT_EVENTS` is automatically granted. |
| **RootBackend (Optional)** | Read-only check for standard `su` paths | **UNAVAILABLE / NOT_TESTED**. Isolated, optional, never runs silent shell commands or boot-persistent modifications. |
| **FloatingToolbarService** | `WindowManager` (`TYPE_APPLICATION_OVERLAY`), `Settings.canDrawOverlays()` | **PERMISSION_REQUIRED / READY** when granted by user. Overlay UI only — never claims input capture or injection. |

---

## 2. Platform Limitations Clearly Surfaced in UI

1. **No Global Cross-App Input Interception:** Standard Android apps receive keyboard and mouse events only when their own window is focused.
2. **No Fake `INJECT_EVENTS`:** `INJECT_EVENTS` is a signature/privileged permission and cannot be granted via an app manifest.
3. **Accessibility Trade-offs:** `dispatchGesture()` can cancel concurrent user touch gestures and cannot provide unrestricted low-level multi-touch joystick or relative 3D camera mouse-look across games.
4. **Hardware Validation Required:** USB OTG keyboards/mice, Bluetooth HID devices, Wireless Debugging Shizuku startup, and Accessibility gesture timing require testing on physical Android devices (Android 10–16+).

---

## 3. Shared Profile Contract v1 Verification

`ProfileJsonCodec` enforces all Section 11 rules:
- `schemaVersion == 1` required.
- Maximum file size 2 MB and maximum 500 controls.
- Finite normalized `[0.0, 1.0]` coordinates and bounded sensitivity `[0.1, 10.0]`.
- Duplicate control IDs rejected.
- Security scan rejects any executable/script/shell payload fields.
- Conflict resolution modal (`Keep Both`, `Replace`, `Cancel`) prevents silent overwrites.
