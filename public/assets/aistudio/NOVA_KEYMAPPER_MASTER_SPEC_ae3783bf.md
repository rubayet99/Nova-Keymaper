# NOVA KEYMAPPER — Complete Product & Development Specification

**Document type:** Master Product Requirements + System Architecture + AI Build Instructions  
**Product:** NOVA KEYMAPPER  
**Version:** 1.0  
**Prepared:** 23 November 2026  
**Target platforms:** Android APK + Windows Companion Software  
**Primary purpose:** External keyboard/mouse configuration and supported game-control mapping on Android, with a Windows utility for ADB device management, activation assistance, diagnostics, and profile exchange.

---

## 0. IMPORTANT — HOW TO USE THIS DOCUMENT

This file is the single source of truth for the NOVA KEYMAPPER project. Read it before changing the code. Do not treat it as a request to produce a static mockup. Implement real features in small, testable phases and report anything that cannot be implemented using public Android APIs or the current development environment.

### Recommended workflow

1. Open **Google AI Studio → Build → Android** for the Android application.
2. Attach this Markdown file to the project or paste its contents into the project context.
3. Send the **Android Master Build Prompt** in Section 20. Ask the agent to begin with Phase 0 (technical feasibility), then continue through the Android phases.
4. Build and test the Android project in the available emulator and on at least one physical Android phone. Mouse/keyboard and privileged input features must be tested on physical hardware.
5. Download/export the Android source project and continue advanced native/system-level work in Android Studio or another local Android development environment when required.
6. Create the Windows companion application separately using **Google Antigravity, Visual Studio, or another Windows .NET development environment**, using the Windows specification and prompt in Section 21.
7. Keep both projects in the monorepo structure in Section 5. Use the shared JSON profile contract in Section 11.

### Important platform boundary

Google AI Studio's Android Build mode is intended to create native Android applications using Kotlin and Jetpack Compose. It is the correct place to build the Android APK. It is **not** the target environment for compiling and packaging a native Windows WPF desktop executable. Build the Windows companion in a Windows-capable .NET environment. Do not put WPF code inside the Android project and do not create a web app as a substitute for either native product.

### Do not promise impossible functionality

A prompt cannot remove Android platform restrictions. A normal third-party Android app cannot automatically capture every input event from every other app or inject arbitrary touch events into every game. Shizuku, Accessibility, overlay permission, ADB, and root are different mechanisms with different privileges. The agent must implement only operations that the current device, Android version, backend, permissions, and target application actually support.

If a capability is not available, show **Not supported**, **Permission required**, **Limited**, or **Not tested**. Never show a fake “Activated” or “Working” state. The project is successful when it provides honest capability detection and reliably implements the subset that can actually be supported.

---

# 1. PRODUCT VISION

## 1.1 Product definition

NOVA KEYMAPPER is an original Android gaming input configuration ecosystem consisting of two applications:

- **NOVA KEYMAPPER Android:** Native Android app for game discovery, control-profile management, visual mapping layout editing, external device testing, activation diagnostics, and supported input dispatch.
- **NOVA KEYMAPPER PC:** Native Windows desktop companion for USB/ADB device management, Wireless Debugging assistance, supported Shizuku startup guidance, APK installation, device diagnostics, log viewing, and profile import/export.

The Android application owns runtime mapping and game-session features. The Windows application is a setup and maintenance tool; it is not required to remain open during gameplay.

## 1.2 Product objectives

1. Provide a polished, premium gaming-oriented Android experience.
2. Detect and test supported USB OTG and Bluetooth HID keyboard/mouse devices.
3. Let users create, edit, save, duplicate, import, and export game-specific control layouts.
4. Separate mapping design from runtime input processing.
5. Detect and explain which input backends are genuinely available on a device.
6. Integrate Shizuku using its documented API and permission flow.
7. Provide user-controlled Accessibility gesture functionality only where appropriate and transparently disclosed.
8. Provide a Windows tool for explicit, user-authorized ADB tasks.
9. Share versioned game profiles across Android and Windows using a documented JSON format.
10. Make all permission, activation, and input capability states accurate and diagnosable.
11. Avoid game cheating, anti-cheat evasion, hidden automation, and unauthorized device access.

## 1.3 Non-goals

Do not build any of the following:

- A tool to bypass or defeat game anti-cheat systems.
- A recoil remover, auto-fire bot, aim-bot, wallhack, or automated gameplay bot.
- A tool that silently enables Developer Options, USB Debugging, Wireless Debugging, root, or Accessibility.
- A tool that collects credentials, private messages, or unrelated personal data.
- A tool that hides ADB commands or performs undisclosed system modifications.
- A promise of universal compatibility with every Android phone or game.
- A web-based application wrapped inside a WebView instead of native Android/Windows software.

---

# 2. PRODUCT SCOPE AND PLATFORM RESPONSIBILITIES

## 2.1 Platform responsibility matrix

| Feature | Android app | Windows app |
|---|---|---|
| Native gaming dashboard | Primary | Desktop dashboard |
| Game discovery / launch | Primary | No |
| Game-specific profiles | Primary | Import/export and backup |
| Visual mapping editor | Primary | Optional future feature; not required for v1 |
| Keyboard/mouse device monitoring | Primary | ADB/device connectivity status |
| Keyboard and mouse testing | Primary | No |
| Shizuku API permission status | Primary | Read-only diagnostics where available |
| Shizuku start guidance | Primary | Setup assistant / supported ADB workflow |
| Accessibility service | Android only | No |
| Floating overlay | Android only | No |
| Input mapping runtime | Android only | No |
| USB ADB connection | Status / instructions | Primary |
| Wireless ADB pair/connect | Instructions / status | Primary helper |
| APK install/update | Optional Android self-update flow | Primary helper |
| ADB logcat / diagnostics | Optional limited view | Primary |
| Shared profile JSON | Import/export | Import/export |
| Settings and troubleshooting | Primary | Primary |

## 2.2 App identity

- Product name: `NOVA KEYMAPPER`
- Android display name: `NOVA KEYMAPPER`
- Android package ID: `com.nova.keymapper` (keep configurable before release)
- Windows product name: `NOVA KEYMAPPER PC`
- Windows assembly/product prefix: `NovaKeyMapper.PC`
- Suggested versioning: `0.1.0-alpha`, `0.5.0-beta`, `1.0.0`
- Brand direction: original identity; do not copy GG Mouse Pro name, logo, screenshots, assets, or proprietary UI.

---

# 3. TECHNOLOGY STACK

## 3.1 Android application

Use stable versions available at implementation time. Do not invent dependency versions; resolve compatible stable releases and document them.

| Area | Required technology |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Architecture | MVVM + Clean Architecture principles |
| Async/state | Kotlin Coroutines + Flow / StateFlow |
| Persistence | Room |
| Preferences | DataStore |
| Serialization | Kotlinx Serialization or another maintained JSON library |
| Dependency injection | Hilt, if compatible with the AI Studio scaffold; otherwise a simple documented DI structure |
| Device discovery | Android InputManager / InputDevice APIs |
| Shizuku | Official Shizuku API and documented binder/permission flow |
| Accessibility | Android AccessibilityService, only with clear disclosure and user enablement |
| Overlay | WindowManager / TYPE_APPLICATION_OVERLAY where available and user-authorized |
| Testing | JUnit, Android instrumentation tests, Compose UI tests |
| Build | Gradle / Android Gradle Plugin using compatible stable versions |

**Architecture note:** Keep code organized by feature and package even if the initial AI Studio scaffold has a simplified module layout. Do not create artificial Gradle modules if the environment does not support them. The logical package boundaries below are mandatory; Gradle module separation can be introduced after export to Android Studio if needed.

## 3.2 Windows companion

| Area | Required technology |
|---|---|
| Language | C# |
| Framework | .NET 10 LTS or a newer stable LTS after verifying compatibility |
| UI | WPF |
| Architecture | MVVM |
| Dependency injection | Microsoft.Extensions.Hosting / DI |
| ADB | Official Android SDK Platform Tools (`adb.exe`) |
| Process execution | System.Diagnostics.Process with safe argument handling |
| JSON | System.Text.Json |
| Logging | Serilog or Microsoft.Extensions.Logging |
| Testing | xUnit or NUnit |
| Packaging | MSIX or a reputable Windows installer |

The Windows app must work without an account or cloud backend. ADB binary handling must comply with the Android SDK Platform Tools license. Prefer allowing the user to select an existing Platform Tools folder or providing a documented official download path. Do not redistribute modified ADB binaries.

## 3.3 Shared technology

- Versioned JSON profile schema.
- UTF-8 files.
- Explicit schema validation.
- Stable profile IDs.
- Portable normalized coordinates.
- No mandatory cloud account.
- Offline-first operation.

Cloud sync is **out of scope for v1**. Do not add Firebase, sign-in, analytics, or network services unless explicitly approved in a later version.

---

# 4. HIGH-LEVEL SYSTEM ARCHITECTURE

```text
                         NOVA KEYMAPPER ECOSYSTEM

  +----------------------------------+    +----------------------------------+
  |          ANDROID APK             |    |       WINDOWS COMPANION          |
  |                                  |    |                                  |
  |  Compose UI / Navigation         |    |  WPF UI / MVVM                   |
  |  Dashboard                       |    |  Dashboard                       |
  |  Game Library                    |    |  ADB Manager                     |
  |  Mapping Editor                  |    |  USB / Wireless Connection       |
  |  Profile Manager                 |    |  Shizuku Setup Assistant         |
  |  Device Monitor                  |    |  APK Manager                     |
  |  Activation Center               |    |  Diagnostics / Logcat             |
  |  Floating Toolbar                |    |  Profile Manager                 |
  |                                  |    |                                  |
  |  Mapping Domain                  |    |  ADB Infrastructure              |
  |  Input Capability Registry       |    |  Device Connection Service       |
  |  Input Backend Interfaces        |    |  Safe Process Runner             |
  |  Room + DataStore                |    |  JSON Contract Library           |
  +----------------+-----------------+    +----------------+-----------------+
                   |                                       |
                   +------------------+--------------------+
                                      |
                         +------------v-------------+
                         | SHARED PROFILE CONTRACT  |
                         | Versioned JSON Schema    |
                         | Mapping / Sensitivity    |
                         | Game Metadata            |
                         +--------------------------+
```

## 4.1 Core architectural rules

1. UI must not directly call privileged Android APIs or run ADB commands.
2. Each feature uses a ViewModel and repository/use-case boundary.
3. Input event acquisition, normalization, mapping resolution, and backend dispatch must be separate layers.
4. Every backend must report its capabilities and failure reasons.
5. Windows ADB commands must pass through one safe process-execution service.
6. JSON profile models must be shared by contract, not by copying incompatible structures between apps.
7. Every long-running operation must support cancellation and report progress.
8. Every service must handle shutdown, permission revocation, device disconnection, and process death.
9. Never make runtime success depend only on a UI flag; verify the actual system state.
10. Keep all security-sensitive actions explicit and visible to the user.

---

# 5. REPOSITORY / MONOREPO STRUCTURE

Use one repository for both products and the shared contracts. The applications have independent build pipelines.

```text
NOVA-KEYMAPPER/
|
+-- apps/
|   +-- android/
|   |   +-- NovaKeyMapper/
|   |       +-- app/
|   |       +-- src/
|   |       +-- build.gradle.kts
|   |       +-- settings.gradle.kts
|   |
|   +-- windows/
|       +-- NovaKeyMapper.PC.sln
|       +-- src/
|       |   +-- NovaKeyMapper.PC.App/
|       |   +-- NovaKeyMapper.PC.Core/
|       |   +-- NovaKeyMapper.PC.Infrastructure/
|       |   +-- NovaKeyMapper.PC.Contracts/
|       +-- tests/
|
+-- shared/
|   +-- contracts/
|   |   +-- profiles/v1/profile.schema.json
|   |   +-- profiles/v1/profile.example.json
|   |   +-- profiles/v1/mapping.example.json
|   +-- design-tokens/
|   +-- assets/
|
+-- docs/
|   +-- PROJECT_OVERVIEW.md
|   +-- SYSTEM_ARCHITECTURE.md
|   +-- ANDROID_ARCHITECTURE.md
|   +-- WINDOWS_ARCHITECTURE.md
|   +-- INPUT_ENGINE.md
|   +-- SHIZUKU_SETUP.md
|   +-- ADB_ACTIVATION.md
|   +-- PROFILE_FORMAT.md
|   +-- DATABASE_SCHEMA.md
|   +-- COMPATIBILITY.md
|   +-- TESTING_PLAN.md
|   +-- RELEASE_CHECKLIST.md
|
+-- tests/
|   +-- integration/
|   +-- fixtures/
|
+-- releases/
|   +-- android/
|   +-- windows/
|
+-- README.md
+-- LICENSES.md
+-- .gitignore
```

## 5.1 Android package structure

```text
com.nova.keymapper/
|
+-- app/
|   +-- MainActivity.kt
|   +-- NovaApplication.kt
|   +-- navigation/
|   +-- di/
|
+-- core/
|   +-- common/
|   +-- model/
|   +-- database/
|   +-- datastore/
|   +-- permissions/
|   +-- device/
|   +-- designsystem/
|   +-- serialization/
|
+-- feature/
|   +-- dashboard/
|   +-- games/
|   +-- mapper/
|   +-- profiles/
|   +-- devices/
|   +-- activation/
|   +-- calibration/
|   +-- overlay/
|   +-- diagnostics/
|   +-- settings/
|
+-- input/
|   +-- api/
|   +-- events/
|   +-- normalizer/
|   +-- resolver/
|   +-- dispatcher/
|   +-- capabilities/
|   +-- backends/
|       +-- native/
|       +-- accessibility/
|       +-- shizuku/
|       +-- root/
|
+-- service/
    +-- accessibility/
    +-- overlay/
```

## 5.2 Windows solution structure

```text
NovaKeyMapper.PC.sln
|
+-- src/
|   +-- NovaKeyMapper.PC.App/
|   |   +-- Views/
|   |   +-- ViewModels/
|   |   +-- Resources/
|   |   +-- Navigation/
|   |
|   +-- NovaKeyMapper.PC.Core/
|   |   +-- Models/
|   |   +-- Interfaces/
|   |   +-- UseCases/
|   |   +-- Validation/
|   |
|   +-- NovaKeyMapper.PC.Infrastructure/
|   |   +-- ADB/
|   |   +-- Devices/
|   |   +-- Wireless/
|   |   +-- Shizuku/
|   |   +-- APK/
|   |   +-- Diagnostics/
|   |   +-- Logging/
|   |
|   +-- NovaKeyMapper.PC.Contracts/
|       +-- Profiles/
|       +-- Serialization/
|
+-- tests/
    +-- NovaKeyMapper.PC.UnitTests/
    +-- NovaKeyMapper.PC.IntegrationTests/
```

---

# 6. ANDROID APPLICATION — FEATURE SPECIFICATION

The Android app must use a five-item bottom navigation bar for its main destinations:

1. Home
2. Games
3. Mapper
4. Devices
5. Settings

Activation Center, Profile Manager, Calibration, Help, and Diagnostics can be destinations reachable from the Home screen or relevant feature screens.

## 6.1 Dashboard

Display:

- NOVA KEYMAPPER identity and app version.
- Current activation state.
- Shizuku status (not installed / installed but stopped / running / permission denied / permission granted / unavailable / unknown).
- Connected external keyboard status.
- Connected external mouse status.
- Active backend and its capability summary.
- Current game and active profile, if any.
- Recently edited profiles.
- Quick actions: Open Games, Open Mapper, Test Devices, Activation Center.
- A visible compatibility or warning card when a required capability is missing.

All statuses must be read from actual system state. Do not use hard-coded “Connected” or “Activated” values.

## 6.2 Game Library

Features:

- Display apps visible through Android Package Manager.
- Display app icon, label, and package name.
- Search and sort.
- User can add a game manually by package name only if the app is actually installed and visible/launchable.
- Launch the selected application through supported Android APIs.
- Create and select profiles for a game.
- Profile count and last-edited status.
- Empty state with a Refresh/Help action.

Package visibility:

- Use targeted `<queries>` declarations where possible.
- Do not request `QUERY_ALL_PACKAGES` by default.
- Only request broad package visibility if the core feature genuinely requires it and the Play policy eligibility and declaration are reviewed. Explain the reason to the user.

## 6.3 Mapping Editor

Build a responsive, landscape-friendly editing workspace.

Editor components:

- Full-screen canvas.
- Optional user-selected reference screenshot or neutral grid background.
- Zoom and pan.
- Add control menu.
- Draggable control elements.
- Resize handles.
- Snap-to-grid toggle.
- Undo / redo.
- Save / discard.
- Reset layout.
- Portrait / landscape reference modes.
- Resolution and safe-area preview.
- Selected control inspector panel.

Supported layout object types (configuration only unless backend support is verified):

- Tap point.
- Hold point.
- D-pad / joystick region.
- WASD movement binding.
- Action button.
- Mouse left/right/middle binding.
- Scroll binding.
- Swipe path.
- Aim/look region (experimental; requires a verified runtime backend).

Control properties:

- Stable control ID.
- Display name.
- Control type.
- Trigger key/button.
- Action type.
- Normalized X/Y.
- Width / height or radius.
- Hold behavior.
- Sensitivity multiplier.
- Enabled/disabled state.
- Optional group ID.

Important: The visual editor can save a configuration even if the current device cannot execute a particular control type. The UI must mark unsupported controls and explain what is missing. Do not imply the preview proves actual in-game input injection.

## 6.4 Keyboard Settings and Test

- Detect supported input-device add/remove events.
- Show device name and available capabilities.
- In the app's own test screen, display key-down/key-up events received by the app.
- Allow assigning a physical key by pressing it while the key-binding dialog is focused.
- Avoid logging passwords or sensitive text typed into other apps.
- Explain that Android generally routes input events to the focused window; app-level detection does not equal global capture from another game's window.

## 6.5 Mouse Settings and Test

- Detect mouse device presence and supported motion/button sources.
- In the app's own test screen, visualize pointer movement and supported button events.
- Display left/right/middle click and scroll-wheel tests where reported.
- Sensitivity X/Y settings.
- Invert X/Y toggles.
- Smoothing setting (default off; clearly document latency trade-off).
- Calibration control.
- Do not promise system-wide mouse capture or universal camera-look control.

## 6.6 Device Manager

Display connected devices with:

- Device name.
- Android device ID (ephemeral runtime ID; do not treat as a permanent hardware identifier).
- Device source/capability flags.
- Keyboard capability.
- Relative/absolute pointer capability when detectable.
- Mouse buttons when detectable.
- Connection/disconnection state.

Provide a safe “Run device test” workflow. Do not request unrelated Bluetooth or nearby-device permissions. If Android version requires a permission, request it contextually with an explanation.

## 6.7 Activation Center

Create separate cards for:

1. Shizuku
2. Wireless Debugging
3. USB / PC ADB
4. Root (optional)
5. Accessibility (optional, limited gesture functionality)

For each card display:

- What it enables.
- What it does not enable.
- Current state.
- Exact permission/setup requirements.
- “Open Settings” or “Open Shizuku” action where supported.
- Test/Verify button.
- Troubleshooting.

Never try to silently turn on a protected Android setting.

### Shizuku integration requirements

- Use the official Shizuku API and documented permission request/binder lifecycle.
- Detect if Shizuku is installed and running.
- Bind/unbind correctly and handle binder death.
- Request Shizuku app permission only after the user understands the request.
- Verify permission grant before calling a Shizuku operation.
- Run only documented, necessary operations.
- Show that Shizuku permission does not grant every Android system permission.
- Provide a button to open the Shizuku app or its official setup page.
- Do not invent Shizuku API methods, dependencies, or command behavior; consult current official documentation at implementation time.

### Wireless Debugging requirements

- Explain Android 11+ setup and pairing.
- User must enable Developer Options and Wireless Debugging manually.
- Pairing code/port must be entered by the user or obtained through a documented OS flow.
- Pairing port and subsequent connect port can be different.
- Do not store pairing codes.
- Explain that Shizuku may need to be restarted after reboot for the documented non-root startup method.
- Windows helper may assist with ADB pairing/connection, but must not bypass the OS pairing approval.

### USB / PC ADB requirements

- Explain Developer Options, USB Debugging, RSA authorization prompt, and trusted computer approval.
- On the PC, report `device`, `unauthorized`, `offline`, or no device accurately.
- Do not attempt to accept the phone's RSA dialog automatically.
- Support revoking/forgetting trusted authorizations through Android Settings instructions, not hidden manipulation.

### Root requirements

- Root is optional.
- Detect root environment only when relevant.
- Ask for explicit root authorization for each required operation or through the root manager's normal permission model.
- Explain exactly what command/action will run.
- No boot persistence or hidden system modifications.
- Handle absent or denied root cleanly.

### Accessibility requirements

- Clearly explain that the Accessibility service is used for the app's declared feature, such as user-requested gesture dispatch.
- It must be manually enabled by the user in Android Settings.
- Use only the minimum service capabilities needed.
- Do not read UI text/content or observe unrelated app activity unless strictly necessary and explicitly disclosed; avoid this for v1.
- Use `dispatchGesture()` only where supported.
- Document that gesture dispatch can cancel gestures already in progress and is not a general unrestricted input injection API.
- Provide an in-app disable/help path.

## 6.8 Floating Gaming Toolbar

- Optional overlay requiring the relevant overlay permission.
- Movable and user-positionable.
- Compact and expanded states.
- Buttons: show/hide, pause mapping, profile name, open editor, diagnostics, close toolbar.
- Show backend status.
- Only display mapping controls as active if the runtime backend can execute them.
- Do not cover important game UI unnecessarily.
- Release overlays and services when stopped.
- Do not use overlay permission as a justification to capture or inject other-app inputs.

## 6.9 Profile Manager

Actions:

- Create profile.
- Rename.
- Duplicate.
- Edit.
- Delete with confirmation.
- Export one profile as `.json`.
- Import `.json` through Android Storage Access Framework.
- Validate before import.
- Show schema version and compatibility warnings.
- Restore last backup.

Do not silently overwrite an existing profile. Provide conflict resolution: keep both, replace, or cancel.

## 6.10 Calibration

- Screen width/height and orientation detection.
- Safe-area/inset display.
- Normalized coordinate calibration.
- Touch test area within NOVA KEYMAPPER itself.
- Mouse test area within NOVA KEYMAPPER itself.
- Sensitivity preview.
- Calibration timestamp and device display metadata.
- Do not report input injection latency unless there is a reliable measurement method and a clearly explained test.

## 6.11 Diagnostics

Display:

- Android version and API level.
- Device manufacturer/model.
- Screen size/density/orientation.
- Visible input devices.
- Shizuku package/service/permission state.
- Accessibility state.
- Overlay permission state.
- Backend capability matrix.
- Last error and recommended action.

Allow export of a diagnostics report. Redact sensitive information and ask before sharing. Do not include pairing codes, private data, or full device identifiers.

## 6.12 Settings

- Theme: Dark / Light / System.
- Language: English / Bangla.
- Haptics and sound.
- Default mapping behavior.
- Default mouse sensitivity.
- Toolbar settings.
- Import/export defaults.
- Privacy information.
- Permissions overview.
- Help and troubleshooting.
- App version and licenses.

---

# 7. INPUT ENGINE — CRITICAL TECHNICAL SPECIFICATION

The Input Engine is the project's highest-risk component. Implement a proof of concept before claiming full keymapping functionality.

## 7.1 Processing pipeline

```text
Physical device / supported source
              |
              v
       Input Acquisition
              |
              v
       Input Normalizer
              |
              v
        Mapping Resolver <---- Active Game Profile
              |
              v
       Capability Selector
              |
              v
        Input Dispatcher
              |
              v
  Supported OS / target interaction
```

## 7.2 Core interfaces

Create interfaces similar to the following. Adapt exact signatures to the language and APIs actually used; do not leave placeholder implementations in a feature marked complete.

```kotlin
interface InputBackend {
    val id: String
    suspend fun inspectCapabilities(): BackendCapabilities
    suspend fun initialize(): BackendResult
    suspend fun dispatch(action: MappedAction): DispatchResult
    suspend fun shutdown()
}

data class BackendCapabilities(
    val canObserveAppFocusedKeyboard: Boolean,
    val canObserveAppFocusedMouse: Boolean,
    val canDispatchAccessibilityGestures: Boolean,
    val canPerformPrivilegedInputInjection: Boolean,
    val supportedActions: Set<String>,
    val state: CapabilityState,
    val explanation: String?
)

enum class CapabilityState {
    VERIFIED, LIMITED, UNAVAILABLE, NOT_TESTED, PERMISSION_REQUIRED
}
```

## 7.3 Backend implementations

### NativeInputMonitor

- Uses supported Android input-device discovery APIs.
- Monitors device add/remove/change events.
- Reads events delivered to NOVA KEYMAPPER's own focused test/editor window.
- Does not claim to globally monitor another app's input.

### AccessibilityGestureBackend

- Uses an enabled AccessibilityService and `dispatchGesture()` only for supported gesture operations.
- Requires explicit user enablement.
- Must report gesture cancellation/dispatch results.
- Must handle ongoing gesture cancellation and timeout.
- Must never claim to provide unrestricted global mouse-look.

### ShizukuBackend

- Uses official Shizuku API and granted binder permission.
- Checks service/binder state and handles binder death.
- Uses only APIs/actions actually permitted to the Shizuku process.
- Do not assume shell identity has `INJECT_EVENTS` permission.
- Do not use undocumented hidden APIs without a separate feasibility report and device/API-specific validation.

### RootBackend

- Optional experimental backend.
- Requires actual root authorization.
- All operations must be documented and user-visible.
- Capability must be tested per Android version/manufacturer.
- Keep root-specific code isolated from the rest of the app.

## 7.4 Platform facts the implementation must respect

- Android routes input events according to window focus and input dispatch rules.
- `InputDevice`/`InputManager` device discovery is not equivalent to unrestricted event capture from other apps.
- `INJECT_EVENTS` is a privileged Android permission; adding it to an ordinary app manifest does not grant it.
- Shizuku provides a way to use a service process with a different privilege context, but it does not grant every signature/privileged permission automatically.
- Accessibility `dispatchGesture()` performs gestures through the Accessibility API; it can cancel gestures already in progress and is not equivalent to an unrestricted low-level input injection service.
- Overlay permission only allows drawing overlay windows; it does not authorize global input interception or injection.
- Some games and anti-cheat systems may reject or prohibit input automation. Do not bypass these systems.

## 7.5 Required proof-of-concept tests

Before implementing advanced mapper behavior, produce a test report for:

1. Detect USB keyboard and display actual key events inside NOVA KEYMAPPER.
2. Detect USB mouse and display actual movement/button/scroll events inside NOVA KEYMAPPER.
3. Detect Bluetooth HID devices where supported and permitted.
4. Connect to Shizuku and verify binder/permission status.
5. Dispatch one user-triggered test gesture through Accessibility on a dedicated test screen or approved test target.
6. Test whether any additional documented backend is available on a specific rooted/test device.
7. Measure sustained gesture behavior and report limitations rather than fabricating results.

For each test, record device model, Android version/API level, required permission, procedure, expected behavior, observed behavior, and pass/fail/limited result.

## 7.6 Input action types

Initial configuration action types:

- `tap`
- `hold`
- `swipe`
- `joystick`
- `mouse_click`
- `mouse_scroll`
- `camera_look_experimental`
- `keyboard_shortcut`

Every action must have a runtime capability requirement. If the selected backend does not support the action, mark it unavailable and prevent a false “active” status.

---

# 8. WINDOWS COMPANION — FEATURE SPECIFICATION

Product name: **NOVA KEYMAPPER PC — Activation & Device Manager**

The Windows app is a native WPF desktop application. It must not be a web dashboard.

## 8.1 Main navigation

- Dashboard
- Devices
- USB / ADB
- Wireless Pairing
- Shizuku Assistant
- APK Manager
- Diagnostics / Logcat
- Profile Manager
- Settings

## 8.2 Dashboard

Show:

- ADB executable path and version.
- Device count.
- Connected devices and ADB states.
- Selected device.
- USB or TCP/IP transport.
- Shizuku setup information where it can be verified.
- Recent operations and errors.
- Quick links to setup instructions.

## 8.3 ADB Manager

Requirements:

- Let user choose an existing `adb.exe` or Platform Tools folder.
- Run `adb version` and parse output.
- Run `adb devices -l` to list devices.
- Refresh devices.
- Select one device when multiple devices are connected.
- Distinguish `device`, `unauthorized`, `offline`, and missing states.
- Provide safe connect/disconnect actions.
- Show command output in a diagnostic panel.
- Allow cancellation of long-running commands.
- Avoid arbitrary command input in v1.

All ADB calls must go through a single `AdbProcessRunner` service. Use `ProcessStartInfo.ArgumentList`; do not build shell command strings by concatenating untrusted input. Validate IP address and port values. Apply timeouts and cancellation. Capture stdout/stderr separately. Never log sensitive pairing codes.

## 8.4 USB connection workflow

1. User enables Developer Options and USB Debugging manually.
2. User connects the phone through USB.
3. Windows app runs the device listing command.
4. If the device is `unauthorized`, display instructions to approve the RSA prompt on the phone.
5. Once authorized, show serial/device metadata returned by ADB.
6. Allow user to open the APK Manager or Diagnostics for the selected device.
7. Never bypass RSA authorization.

## 8.5 Wireless Debugging workflow

Support Android's user-authorized pairing/connect flow:

1. Display instructions to enable Developer Options and Wireless Debugging.
2. User opens Android's “Pair device with pairing code” screen.
3. User enters the current IP/host, pairing port, and one-time pairing code into the PC app, or chooses a documented discovery flow if supported.
4. Run the appropriate ADB pair operation.
5. Do not persist or log the one-time pairing code.
6. After successful pairing, obtain/use the separate ADB connection port.
7. Run the ADB connect operation.
8. Refresh device list and verify connection.
9. Explain that the pairing port and connect port may differ.
10. Provide disconnect and troubleshooting actions.

Do not silently enable Wireless Debugging or bypass pairing approval. Do not assume the device's IP/port remains stable after reconnecting.

## 8.6 Shizuku Assistant

- Link to official Shizuku installation/setup guidance.
- Explain root and non-root setup choices.
- For supported Android 10-and-below PC-start workflows, use the exact current official Shizuku instructions and verify the Shizuku UI/service state afterward.
- For Android 11+, guide the user through the official Wireless Debugging workflow. The Android Shizuku app can normally be started through its documented Wireless Debugging method; do not pretend that ADB pairing alone means Shizuku is running.
- If the Windows app runs an official documented startup command, make the exact command visible and require user confirmation.
- Do not hard-code a stale Shizuku startup script version. Detect/report compatibility and refer to current official instructions.
- Do not display “Shizuku active” solely because an ADB command exited with code 0. Verify the service status through the Android app/API where possible.

## 8.7 APK Manager

- Install a user-selected APK using ADB.
- Report install success/failure and the actual ADB output.
- Optionally list installed package info for the selected package.
- Do not silently uninstall or downgrade an app.
- Uninstall requires package confirmation and a clear warning.
- Do not host or redistribute third-party APKs.

## 8.8 Diagnostics / Logcat

- Device model and Android version (where returned by supported ADB commands).
- ADB connection state.
- Recent ADB command output.
- Optional filtered logcat for the NOVA package.
- Pause/resume/clear display.
- Export diagnostic report.
- Redact serial numbers where appropriate and never include pairing code or private content in default reports.

## 8.9 Profile Manager

- Import/export JSON profiles.
- Validate schema version and required fields.
- Display conflicts and compatibility warnings.
- Do not modify mapping semantics during import.
- Provide backup/restore.
- No cloud sync in v1.

## 8.10 Windows settings

- ADB path.
- Theme (Dark / Light / System).
- Language (English / Bangla if implemented).
- Log verbosity.
- Timeout settings.
- Privacy / diagnostics export preferences.
- App version and license notices.

---

# 9. UI / UX DESIGN SYSTEM

## 9.1 Brand and visual direction

Create an original premium gaming identity. The visual style is futuristic, clean, technical, and readable. Avoid excessive glow, dense panels, and copied third-party layouts.

### Color tokens

| Token | Color | Usage |
|---|---|---|
| `background` | `#080B12` | Main app background |
| `surface` | `#111827` | Cards and panels |
| `surfaceElevated` | `#172033` | Dialogs / raised surfaces |
| `cyanPrimary` | `#00E5FF` | Main accent / active indicator |
| `purpleAccent` | `#8B5CF6` | Secondary accent |
| `textPrimary` | `#F8FAFC` | Primary text |
| `textSecondary` | `#94A3B8` | Secondary text |
| `success` | `#22C55E` | Verified success |
| `warning` | `#F59E0B` | Warning / limited state |
| `error` | `#EF4444` | Error / failed state |
| `border` | `#273449` | Subtle borders |

Use accessible contrast. Accent color is for meaningful emphasis, not every label. Support Light Theme without losing hierarchy.

## 9.2 Typography

- Use a legible modern sans-serif font.
- Prefer a supplied/system font when custom font licensing is unclear.
- Use consistent type scale: display, headline, title, body, label, caption.
- Support Bangla glyphs correctly; verify font fallback and line height.

## 9.3 Interaction design

- Short, purposeful transitions.
- Touch targets appropriate for phone use.
- Clear loading/progress states.
- Clear empty/error/success states.
- Confirm destructive actions.
- Do not make disabled/unsupported controls appear active.
- Keep technical diagnostics readable but separate advanced details from normal user flows.

## 9.4 Required screens

### Android

1. Splash / onboarding.
2. Home dashboard.
3. Game library.
4. Game details / profiles.
5. Mapping editor.
6. Control inspector.
7. Keyboard test.
8. Mouse test.
9. Device manager.
10. Activation center.
11. Shizuku setup details.
12. Wireless Debugging help.
13. Accessibility disclosure and setup.
14. Floating toolbar preview/settings.
15. Calibration.
16. Diagnostics.
17. Import/export dialogs.
18. Settings.
19. About / licenses / privacy.

### Windows

1. Dashboard.
2. Device list.
3. ADB setup.
4. USB connection.
5. Wireless pairing wizard.
6. Shizuku setup assistant.
7. APK install page.
8. Logcat / diagnostics.
9. Profile manager.
10. Settings.
11. About / licenses.

---

# 10. ANDROID PERMISSIONS AND PRIVACY

Request permissions only when a feature needs them and explain the reason in plain language.

Potential permissions/capabilities (the exact list depends on implementation and Android SDK):

- Overlay permission for the optional floating toolbar.
- Accessibility service enablement for explicitly declared gesture feature.
- Bluetooth runtime permissions only if the app itself needs Bluetooth APIs to enumerate/control devices; do not request them unnecessarily.
- Notifications permission only if a foreground service or user-facing notification requires it on the relevant Android version.
- Storage access through Storage Access Framework for profile import/export; avoid broad storage permission.
- Package visibility limited to declared queries; broad visibility only after policy review.
- Shizuku permission through Shizuku's own documented flow.

Privacy principles:

1. No account required for v1.
2. No analytics or tracking by default.
3. No network access unless a documented feature requires it.
4. No collection of typed text from other applications.
5. No reading of unrelated screen content.
6. No automatic upload of logs.
7. User chooses when to export a diagnostic report.
8. Pairing codes and temporary credentials are never persisted or logged.
9. Keep local profiles in app-private storage; use SAF for user-selected export/import files.
10. Provide a clear privacy notice.

---

# 11. SHARED PROFILE FORMAT — JSON CONTRACT V1

Both apps must use the same documented profile schema. Validate imports strictly and reject malformed or unsupported versions with a useful error.

## 11.1 Example profile

```json
{
  "schemaVersion": 1,
  "profileId": "profile_001",
  "profileName": "My Example Layout",
  "createdAt": "2026-11-23T12:00:00Z",
  "updatedAt": "2026-11-23T12:00:00Z",
  "game": {
    "name": "Example Game",
    "packageName": "com.example.game"
  },
  "displayReference": {
    "orientation": "landscape",
    "width": 2400,
    "height": 1080,
    "coordinateSpace": "normalized"
  },
  "preferredBackend": "auto",
  "sensitivity": {
    "x": 1.0,
    "y": 1.0,
    "invertX": false,
    "invertY": false,
    "smoothing": 0.0
  },
  "controls": [
    {
      "id": "move_forward",
      "name": "Move Forward",
      "type": "tap_or_hold",
      "input": {
        "device": "keyboard",
        "code": "KEY_W"
      },
      "action": {
        "type": "hold",
        "target": "touch_point"
      },
      "position": {
        "x": 0.25,
        "y": 0.75
      },
      "size": {
        "width": 0.08,
        "height": 0.08
      },
      "enabled": true,
      "runtimeRequirement": "accessibility_gesture_or_verified_backend"
    },
    {
      "id": "fire",
      "name": "Fire",
      "type": "mouse_button",
      "input": {
        "device": "mouse",
        "code": "MOUSE_LEFT"
      },
      "action": {
        "type": "tap",
        "target": "touch_point"
      },
      "position": {
        "x": 0.85,
        "y": 0.35
      },
      "size": {
        "width": 0.07,
        "height": 0.07
      },
      "enabled": true,
      "runtimeRequirement": "verified_backend"
    }
  ],
  "metadata": {
    "appVersion": "0.1.0-alpha",
    "notes": "Example profile. Input execution depends on device and backend support."
  }
}
```

## 11.2 Contract rules

- `schemaVersion` is required and integer-valued.
- `profileId` is required and stable.
- `packageName` is required for game-linked profiles; allow a documented generic profile type if no game is selected.
- Coordinates are normalized from `0.0` to `1.0`.
- All IDs must be unique within the profile.
- Unknown optional fields may be preserved where safe, but unsupported required fields must cause a clear incompatibility warning.
- Timestamps use ISO 8601 UTC.
- No executable script, shell command, dynamic code, or arbitrary macro payload is allowed in a profile.
- Imported JSON size and collection counts must be bounded to protect against malformed files.
- Do not trust imported profile names or metadata as executable instructions.
- A schema migration must be explicit and tested.

## 11.3 Suggested validation limits

- Maximum file size: 2 MB for v1.
- Maximum controls per profile: 500.
- Coordinate values: finite numbers only, `0.0 <= x,y <= 1.0`.
- Sensitivity values: bounded within a documented UI range (for example 0.1–10.0).
- Text length: reasonable limits on names and notes.
- Reject duplicate IDs and invalid enums.

---

# 12. ANDROID DATABASE DESIGN

Suggested Room entities:

| Entity | Fields |
|---|---|
| `GameEntity` | `id`, `packageName`, `gameName`, `iconReference`, `lastSeenAt` |
| `ProfileEntity` | `id`, `gameId`, `profileName`, `schemaVersion`, `createdAt`, `updatedAt`, `isDefault` |
| `ControlEntity` | `id`, `profileId`, `controlType`, `inputDevice`, `inputCode`, `actionType`, `x`, `y`, `width`, `height`, `enabled` |
| `SensitivityEntity` | `profileId`, `x`, `y`, `invertX`, `invertY`, `smoothing` |
| `DeviceSnapshotEntity` | `id`, `displayName`, `sources`, `capabilities`, `lastDetectedAt` |
| `SessionEntity` | `id`, `gamePackage`, `profileId`, `startedAt`, `endedAt`, `status` |
| `AppPreferenceEntity` | use DataStore for simple preferences; avoid duplicating all preferences in Room |

Use foreign keys and indexes. Delete profiles safely. Do not persist volatile Android `InputDevice` integer IDs as permanent hardware IDs. Handle database migrations and test them.

---

# 13. DEVICE COMPATIBILITY AND TEST MATRIX

Do not state “works on all Android devices.” Maintain a compatibility report.

Test at least:

| Test environment | Required checks |
|---|---|
| Android 10 stock | USB ADB setup, input device test, supported features |
| Android 11 stock | Wireless Debugging setup and Shizuku flow |
| Android 12/13 | permissions, input devices, overlay and Accessibility behavior |
| Android 14/15/16+ where available | current behavior and policy/system changes |
| Rooted test device | root detection and documented operation tests |
| USB OTG keyboard | device detection and key event receipt in app |
| USB OTG mouse | movement/button/scroll event receipt in app |
| Bluetooth HID keyboard/mouse | capability detection where available |
| Multiple displays / orientation | coordinate conversion and safe-area handling |
| Multiple connected ADB devices | explicit device selection and correct targeting |

For each test record:

- Test ID.
- Date.
- Device make/model.
- Android version/API level.
- App version.
- Backend.
- Permission state.
- Steps.
- Expected result.
- Actual result.
- Pass / Fail / Limited / Not tested.
- Logs or safe diagnostics reference.

Manufacturer-specific behavior can vary. Add notes for Xiaomi/POCO, Samsung, OPPO/OnePlus, Vivo, Realme, Huawei, and other devices only after testing; do not invent device-specific fixes.

---

# 14. ERROR HANDLING AND STATUS MODEL

Use a shared status vocabulary in both applications:

- `NOT_INSTALLED`
- `NOT_CONNECTED`
- `UNAUTHORIZED`
- `OFFLINE`
- `PERMISSION_REQUIRED`
- `RUNNING`
- `READY`
- `LIMITED`
- `UNAVAILABLE`
- `NOT_TESTED`
- `FAILED`

Every error shown to a user should include:

1. What happened.
2. What feature is affected.
3. Whether data/configuration is safe.
4. What the user can do next.
5. A technical detail expandable for advanced users.

Do not swallow exceptions. Log useful technical context without exposing secrets or personal content.

---

# 15. PERFORMANCE AND RELIABILITY REQUIREMENTS

- No blocking work on the Android main thread.
- Use lifecycle-aware collection of flows.
- Avoid continuous polling when callbacks/events are available.
- Stop test loops and sensors when leaving the screen.
- Stop overlay and accessibility-related app work when the user ends a session.
- Handle Android process death and permission revocation.
- Prevent duplicate ADB subprocesses.
- Apply command timeouts and cancellation.
- Avoid excessive log retention.
- Use bounded queues for high-frequency diagnostic events.
- Do not show fabricated latency values.
- Profile memory and CPU on a physical phone.

---

# 16. TEST STRATEGY AND ACCEPTANCE CRITERIA

## 16.1 Android unit tests

- Coordinate normalization and denormalization.
- Profile JSON parsing and validation.
- Schema version handling.
- Duplicate control ID rejection.
- Sensitivity bounds.
- Mapping resolver behavior.
- Backend capability selection.
- Permission status state transitions.
- Database repository operations.

## 16.2 Android UI / integration tests

- Main navigation works.
- Game list handles empty, visible, and unavailable apps.
- Profile create/edit/duplicate/delete works.
- Editor can add, move, resize, undo, redo, save, and reload controls.
- Import/export round-trip produces equivalent data.
- Device test reports only actual observed events.
- Shizuku unavailable/permission denied/service died states are rendered correctly.
- Accessibility disabled/enabled states are rendered correctly.
- Overlay denial does not crash the app.

## 16.3 Windows tests

- ADB path validation.
- ADB version parsing.
- Device-list parser for `device`, `unauthorized`, `offline`, and no-device states.
- Multiple device selection.
- Pairing input validation.
- Pairing command error handling.
- Connection port validation.
- Process timeout/cancellation.
- JSON import/export round-trip.
- Invalid profile rejection.
- Log redaction.

## 16.4 End-to-end tests

- Connect a physical Android phone over USB and verify ADB state.
- Pair/connect using Wireless Debugging where supported.
- Open the Android app and check Shizuku state.
- Export a profile from Android and import it into Windows.
- Export from Windows and import it into Android.
- Verify that profile IDs, bindings, and normalized positions remain unchanged.
- Run the supported in-app keyboard/mouse tests on physical hardware.

## 16.5 Release acceptance criteria

The v1.0 release is acceptable only when:

- Both applications build successfully in their proper development environments.
- No critical crashes remain in primary flows.
- Profiles can be created, saved, imported, exported, and restored.
- Device detection accurately represents actual hardware state.
- ADB commands are safely executed and correctly reported.
- Pairing/authorization is user-controlled.
- Shizuku and Accessibility states are accurately verified.
- All unsupported functionality is visibly labelled.
- No fake “global input injection” or “all games supported” claim is made.
- User guide, privacy notice, licenses, and compatibility notes are included.

---

# 17. DEVELOPMENT ROADMAP — PHASED DELIVERY

Do not attempt every advanced feature in one code-generation pass. Complete each phase, run its tests, and write a short completion report before proceeding.

## Phase 0 — Technical feasibility / proof of concept (P0)

Deliverables:

- Android app skeleton with Keyboard Test, Mouse Test, Shizuku Diagnostics, Accessibility Gesture Test, and Compatibility Report screens.
- Physical USB/Bluetooth input tests inside the app.
- Shizuku API binder/permission verification.
- Accessibility gesture proof of concept on a controlled test surface.
- Backend capability table.
- A report separating verified, limited, unavailable, and untested operations.

Exit gate: No advanced in-game runtime mapping claims until this phase has evidence.

## Phase 1 — Project foundation (P0)

- Android project foundation.
- Windows solution foundation.
- Shared JSON schema.
- Design system tokens.
- Documentation skeleton.
- Build/format/test workflow.

Exit gate: Both project skeletons build in their respective environments; shared schema test fixtures are available.

## Phase 2 — Android core and UI (P0)

- Dashboard.
- Game library.
- Device manager.
- Profile database.
- Settings.
- Navigation and localization.

Exit gate: Core navigation and local persistence work; no fake system statuses.

## Phase 3 — Windows ADB foundation (P0)

- WPF dashboard.
- ADB path setup.
- Version verification.
- USB device list.
- Device selection.
- Safe process runner.

Exit gate: Real physical device state is shown accurately.

## Phase 4 — Activation and setup assistants (P0)

- Android Shizuku integration.
- Wireless Debugging guide and PC pair/connect helper.
- USB ADB authorization flow.
- Root detection (optional).
- Accessibility disclosure/enable/status flow.

Exit gate: Every activation status is verified and user-authorized.

## Phase 5 — Mapping Editor (P1)

- Canvas.
- Controls.
- Drag/resize.
- Inspector.
- Undo/redo.
- Save/load.
- Normalized coordinates.

Exit gate: Editor data survives process restart and JSON export/import.

## Phase 6 — Input runtime and backend integration (P0/P1)

- Input event models.
- Resolver.
- Capability selector.
- Accessibility backend for supported gestures.
- Shizuku/root experiments only where verified.
- Device-specific test report.

Exit gate: Only supported actions are marked executable; limitations are shown clearly.

## Phase 7 — Floating toolbar and session management (P1)

- Overlay permission flow.
- Floating toolbar.
- Active profile/session controls.
- Session stop/cleanup.

Exit gate: No resource leaks; user can stop the feature reliably.

## Phase 8 — Shared profile integration (P1)

- Android export/import.
- Windows export/import.
- Schema validation.
- Conflict resolution.
- Migration tests.

Exit gate: Round-trip profile tests pass on both platforms.

## Phase 9 — Diagnostics, polishing, release (P1)

- Compatibility report.
- Safe log export.
- Performance testing.
- Accessibility and UI polish.
- Privacy/legal review.
- APK/AAB release build.
- Windows installer.
- User documentation.

Exit gate: Release acceptance criteria in Section 16.5 pass.

---

# 18. DOCUMENTATION AND RELEASE OUTPUTS

The completed repository should include:

- `README.md` — project overview and developer setup.
- `docs/ANDROID_ARCHITECTURE.md` — Android design.
- `docs/WINDOWS_ARCHITECTURE.md` — Windows design.
- `docs/INPUT_ENGINE.md` — backend capability/technical limitations.
- `docs/SHIZUKU_SETUP.md` — current official setup instructions.
- `docs/ADB_ACTIVATION.md` — USB and Wireless Debugging workflow.
- `docs/PROFILE_FORMAT.md` — JSON contract.
- `docs/COMPATIBILITY.md` — tested device matrix.
- `docs/TESTING_PLAN.md` — automated/manual tests.
- `docs/PRIVACY.md` — data and permission behavior.
- `docs/RELEASE_CHECKLIST.md` — release steps.
- `LICENSES.md` — third-party dependency and asset license notices.

Release artifacts:

- Android debug APK for development testing.
- Android signed release APK or AAB when release signing is configured by the owner.
- Windows x64 installer/package.
- Checksums and version notes.
- User manual.

Never fabricate a build artifact or claim a build succeeded without running the build.

---

# 19. OFFICIAL TECHNICAL REFERENCES

Use current official documentation when implementing. Recheck versions and APIs at implementation time.

### Google AI Studio / Android

- Google AI Studio Build documentation: https://ai.google.dev/gemini-api/docs/aistudio-build-mode
- Google AI Studio Android app announcement: https://developer.android.com/blog/posts/build-native-android-apps-in-google-ai-studio
- Google Developers announcement, 17 November 2026: https://developers.googleblog.com/en/build-full-stack-android-apps-with-gemini-in-google-ai-studio/
- Android Developers: https://developer.android.com/

### Android platform

- Input devices: https://developer.android.com/develop/ui/views/touch-and-input/input-events
- InputDevice API: https://developer.android.com/reference/android/view/InputDevice
- AccessibilityService API: https://developer.android.com/reference/android/accessibilityservice/AccessibilityService
- Package visibility: https://developer.android.com/training/package-visibility/declaring
- Android Debug Bridge: https://developer.android.com/tools/adb
- Android SDK Platform Tools: https://developer.android.com/tools/releases/platform-tools

### Shizuku

- Shizuku user guide: https://shizuku.rikka.app/guide/setup/
- Shizuku developer documentation: https://shizuku.rikka.app/guide/develop/
- Shizuku project: https://github.com/RikkaApps/Shizuku

### Windows / .NET

- .NET support policy: https://dotnet.microsoft.com/en-us/platform/support/policy/dotnet-core
- WPF documentation: https://learn.microsoft.com/dotnet/desktop/wpf/
- ProcessStartInfo: https://learn.microsoft.com/dotnet/api/system.diagnostics.processstartinfo

---

# 20. GOOGLE AI STUDIO — ANDROID MASTER BUILD PROMPT

**Use this prompt in Google AI Studio Build mode after attaching this file and selecting Android.**

```text
You are the lead Android engineer for NOVA KEYMAPPER.

FIRST: Read the entire attached file named NOVA_KEYMAPPER_MASTER_SPEC.md. Treat it as the source of truth for product scope, UI, architecture, security, data formats, testing, and acceptance criteria. Do not ignore the technical limitations documented in it.

IMPORTANT PLATFORM SCOPE:
Build the NATIVE ANDROID APPLICATION ONLY in this Android project. Use Kotlin and Jetpack Compose. Do not attempt to create the Windows WPF desktop application inside this Android project. The Windows companion has a separate specification and will be built in a Windows .NET environment.

PRODUCT:
NOVA KEYMAPPER — an original Android gaming keyboard/mouse configuration and supported input-mapping application. Do not copy GG Mouse Pro branding, name, assets, screenshots, code, or proprietary UI.

NON-NEGOTIABLE RULES:
1. Do not create a static UI-only prototype.
2. Do not fake connected-device, Shizuku, root, Accessibility, ADB, or input-injection status.
3. Do not claim that ordinary Android apps can globally capture or inject every input event into every game.
4. Do not assume Shizuku automatically grants INJECT_EVENTS or all signature permissions.
5. Do not treat overlay permission as input capture/injection permission.
6. Do not use Accessibility as an unrestricted global input injection substitute.
7. Do not bypass Android authorization, game anti-cheat, or security restrictions.
8. Do not add auto-fire, recoil scripts, aim-bot, or automated gameplay cheats.
9. Implement only supported, testable operations and clearly label every limitation.
10. Use current official APIs and stable compatible dependencies. Do not invent API methods or version numbers.

ARCHITECTURE:
Use Kotlin, Jetpack Compose, Material 3, MVVM/Clean Architecture principles, Coroutines/Flow, Room, DataStore, and a documented Shizuku integration. Keep UI, repositories, mapping domain, input acquisition, mapping resolver, backend capability selection, and backend dispatch separated.

Use the package ID `com.nova.keymapper` unless the project settings require a different owner-approved ID.

VISUAL DESIGN:
Create a premium original gaming interface:
- Background #080B12
- Surface #111827
- Elevated surface #172033
- Cyan #00E5FF
- Purple #8B5CF6
- Primary text #F8FAFC
- Secondary text #94A3B8
- Success #22C55E
- Warning #F59E0B
- Error #EF4444
Use clear typography, elegant cards, subtle borders, restrained glow, smooth transitions, responsive layouts, and accessible contrast. Support English and Bangla with proper font fallback.

MAIN NAVIGATION:
Home, Games, Mapper, Devices, Settings.
Other destinations: Activation Center, Profiles, Calibration, Diagnostics, About.

IMPLEMENT THE FEATURES FROM THE SPECIFICATION:
- Dashboard with real status indicators.
- Game Library using Android Package Manager and privacy-conscious package visibility.
- Per-game Profile Manager.
- Visual Mapping Editor with normalized coordinates, drag/drop, resize, undo/redo, save/load.
- Keyboard and mouse in-app test screens.
- External input-device discovery using supported Android APIs.
- Shizuku status, binder/permission handling using official documentation.
- Accessibility disclosure and limited gesture test.
- Root capability detection only as an optional feature.
- Optional Floating Toolbar with proper overlay permission and cleanup.
- Calibration and Compatibility Report.
- JSON profile import/export through Storage Access Framework.
- Dark/light/system theme and English/Bangla language options.

INPUT ENGINE:
Build explicit interfaces for NativeInputMonitor, AccessibilityGestureBackend, ShizukuBackend, and optional RootBackend. Every backend must expose a capability report with states VERIFIED, LIMITED, UNAVAILABLE, NOT_TESTED, or PERMISSION_REQUIRED. NativeInputMonitor only reports events received by NOVA KEYMAPPER itself; do not claim global capture. AccessibilityGestureBackend only dispatches supported user-requested gestures and handles cancellation. ShizukuBackend must use the official API and verify binder/permission. RootBackend remains optional and isolated. A selected backend may execute a mapping only if its required capability is verified.

MAPPING EDITOR:
Store positions as normalized values in [0.0, 1.0]. Support configuration objects for tap, hold, swipe, joystick, mouse click, mouse scroll, keyboard shortcut, and experimental camera-look. Mark unsupported actions as not executable on the current device. A configuration preview must never be presented as proof of runtime injection.

DATA:
Use the exact versioned JSON profile contract in Section 11 of the attached specification. Validate imports, limit file size and control count, reject duplicate IDs/invalid values, and provide conflict resolution. Use Room with tested migrations and DataStore for preferences.

SECURITY / PRIVACY:
No account, cloud sync, analytics, or network calls in v1 unless explicitly approved. Do not read unrelated screen content. Do not collect typed text from other apps. Do not log pairing codes or secrets. Request permissions just in time with plain-language explanations. Use Storage Access Framework rather than broad storage access. Use targeted package visibility declarations.

DEVELOPMENT ORDER:
Do not generate the whole advanced system in one unverified pass. Follow these milestones and keep the project buildable after each:
A. Phase 0 feasibility screens and physical input tests.
B. Project foundation and design system.
C. Dashboard, Games, Devices, Settings, Room profile storage.
D. Shizuku and Accessibility status/verification.
E. Mapping Editor and JSON profile import/export.
F. Backend capability framework and only verified runtime actions.
G. Floating Toolbar and session cleanup.
H. Diagnostics, tests, documentation, and release preparation.

FIRST TASK — PHASE 0:
Create a buildable native Android prototype with:
1. Premium NOVA KEYMAPPER theme and navigation.
2. Dashboard showing truthful statuses.
3. Keyboard Test screen that displays only key events received by this app.
4. Mouse Test screen that displays only pointer/button/scroll events received by this app.
5. Device discovery screen using Android input-device APIs.
6. Shizuku diagnostics screen for installed/running/binder/permission state using official APIs where supported.
7. Accessibility disclosure and controlled gesture test screen.
8. Compatibility report with verified/limited/unavailable/not-tested labels.
9. Unit/UI tests for the implemented features.
10. A PHASE_0_REPORT.md describing the actual APIs, device/emulator tests, limitations, and next steps.

Before coding, briefly summarize the planned files and implementation sequence. Then create the real project files, resolve dependencies, build, run available tests, and fix all errors. Do not claim success unless the build and tests actually pass.

After Phase 0, continue only when the proof-of-concept report makes clear what is technically supported. Keep the project working and document any feature that requires Android Studio, a physical device, root access, a different backend, or manual user setup.
```

---

# 21. WINDOWS COMPANION — ANTIGRAVITY / VISUAL STUDIO MASTER PROMPT

**Use this prompt in Google Antigravity or a Windows-capable C# development environment. Do not run it as the Android Build prompt.**

```text
You are the lead Windows desktop engineer for NOVA KEYMAPPER PC.

Read NOVA_KEYMAPPER_MASTER_SPEC.md, especially Sections 2, 3, 5, 8, 11, 14, 16, 17, and 18. Treat it as the source of truth.

Build a native Windows desktop application named:
NOVA KEYMAPPER PC — Activation & Device Manager

TECHNOLOGY:
- C#
- .NET 10 LTS (or newer stable LTS after verifying availability and compatibility)
- WPF
- MVVM
- Microsoft.Extensions.Hosting / Dependency Injection
- System.Text.Json
- Serilog or Microsoft.Extensions.Logging
- xUnit or NUnit

Do not create a web app. Do not put the Windows app in the Android project.

MAIN SCREENS:
Dashboard, Devices, USB/ADB, Wireless Pairing, Shizuku Assistant, APK Manager, Diagnostics/Logcat, Profile Manager, Settings, About.

ADB REQUIREMENTS:
- Let user select Android SDK Platform Tools / adb.exe.
- Verify with `adb version`.
- List devices with `adb devices -l`.
- Correctly distinguish device, unauthorized, offline, and no-device states.
- Support selecting a device when several are connected.
- Support user-authorized `adb pair` and `adb connect` flows.
- Pairing port and connect port are separate fields.
- Do not store or log the temporary pairing code.
- Do not bypass Android RSA authorization.
- Use ProcessStartInfo.ArgumentList, timeouts, cancellation, separate stdout/stderr, safe validation, and a single AdbProcessRunner service.
- Do not accept arbitrary shell text in v1.

SHIZUKU:
- Provide official setup instructions and verified status where possible.
- Follow current Shizuku documentation.
- Do not infer Shizuku is running just because an ADB command succeeded.
- For Android 11+, guide the user through the official Wireless Debugging process and explain that Shizuku itself must be started and verified.
- For any PC-start method, check the current official documented workflow and require explicit confirmation before running it.

APK MANAGER:
- Install user-selected APKs using the selected authorized ADB device.
- Show actual command result.
- Uninstall only after clear confirmation.
- Never download or redistribute third-party APKs automatically.

PROFILE MANAGER:
- Implement the exact JSON Profile Contract v1 in Section 11.
- Validate files and limits.
- Import/export and backup/restore.
- Keep the mapping semantics unchanged.

SECURITY:
- No stealth operations.
- No hidden device modifications.
- No automatic approval of Android authorization dialogs.
- No hard-coded credentials.
- No arbitrary shell execution from profile data.
- No pairing-code logging.
- Clear user confirmation before install/uninstall or privileged actions.

DESIGN:
Premium dark NOVA identity; #080B12 background, #111827 surfaces, #00E5FF cyan and #8B5CF6 purple accents. Create polished responsive WPF layouts with accessible contrast and clear status indicators.

DEVELOPMENT PHASES:
1. Solution/project foundation.
2. WPF design system and navigation.
3. Safe ADB process runner.
4. USB device discovery and state parsing.
5. Wireless pair/connect wizard.
6. Shizuku setup assistant and verification guidance.
7. APK Manager.
8. Shared JSON Profile Manager.
9. Diagnostics and logcat.
10. Unit/integration tests, installer, documentation.

Build and test after each phase. Do not claim an operation succeeded without checking the real process result and device state. Keep the app buildable and provide a report of completed, incomplete, and hardware-dependent features.
```

---

# 22. FOLLOW-UP PROMPTS FOR THE BUILD AGENT

Use one prompt at a time after the relevant phase is complete. Do not ask the agent to mark unfinished work complete.

## 22.1 Audit current project

```text
Audit the current NOVA KEYMAPPER project against NOVA_KEYMAPPER_MASTER_SPEC.md.
Do not redesign or delete working features. Inspect source files, dependencies, manifests, services, database, tests, and build configuration. List each requirement as Implemented, Partially Implemented, Missing, or Blocked by platform limitations. Fix real compilation/runtime/test failures. Do not invent successful tests. Produce an AUDIT_REPORT.md and then continue with the highest-priority missing requirement.
```

## 22.2 Implement a phase

```text
Implement the next incomplete phase from NOVA_KEYMAPPER_MASTER_SPEC.md. First inspect the current code and the phase exit criteria. Keep previously working features intact. Implement real code, tests, and documentation. Build and run available tests. At the end, provide a concise list of files changed, requirements completed, test evidence, known limitations, and the next phase. Do not claim unsupported functionality.
```

## 22.3 Fix build errors

```text
Fix the current project build without changing product scope or deleting features. Inspect the actual compiler and Gradle/.NET error output. Correct dependency versions, imports, manifest configuration, resource references, and API usage. Do not silence errors or replace implementation with mock code. Rebuild and run tests. Report the exact result and any remaining blockers.
```

## 22.4 Verify input functionality

```text
Perform an input-engine technical audit. Separate input-device discovery, app-focused event capture, mapping resolution, and cross-application dispatch. Verify each operation against the current Android documentation and actual implementation. Check Shizuku binder/permission state, Accessibility dispatch behavior, overlay limitations, and any root-specific behavior. Do not label a capability VERIFIED without a repeatable test on a named device/API level. Update the capability report and COMPATIBILITY.md.
```

## 22.5 Final release audit

```text
Run the full NOVA KEYMAPPER release checklist from Section 16.5 and Section 18. Check build, tests, privacy, permissions, profile import/export, errors, Android compatibility, Windows ADB safety, installer/APK artifacts, and documentation. Do not claim a release artifact exists unless the actual build produced it. Create RELEASE_NOTES.md, COMPATIBILITY.md, and a list of unresolved limitations.
```

---

# 23. DEFINITION OF DONE

NOVA KEYMAPPER v1.0 is complete only when all of the following are true:

- The Android app is a native Kotlin/Compose app, not a WebView.
- The Windows companion is a native WPF app, not a web page.
- Both projects build independently.
- Android game profiles and mapping layouts persist locally.
- Android and Windows share and validate the same versioned JSON profile contract.
- Physical device detection is based on actual Android input-device APIs.
- Shizuku integration uses the official API and real permission/service verification.
- Accessibility is disclosed, user-enabled, and limited to documented gesture behavior.
- Windows ADB commands use safe process invocation and real output parsing.
- USB/Wireless Debugging authorization is always user-controlled.
- No fake global input capture/injection claims are shown.
- Unsupported operations are explicitly labelled.
- Unit, UI, and integration tests cover core workflows.
- The documentation explains installation, setup, limitations, privacy, and support.
- The release artifacts are actually built and tested.

**Product principle:** Reliability and truthful compatibility are more important than showing every feature as “available.” NOVA KEYMAPPER must never pretend an Android device can perform an operation that its OS, permission model, input backend, or game does not support.

---

**END OF MASTER SPECIFICATION**
