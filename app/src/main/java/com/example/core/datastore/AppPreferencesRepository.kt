package com.example.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.designsystem.AppLanguage
import com.example.core.model.CalibrationSnapshot
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sign

private val Context.novaDataStore: DataStore<Preferences> by preferencesDataStore(name = "nova_keymapper_prefs")

enum class ActivationMode(val label: String) {
    WIRELESS("Wireless"),
    SHIZUKU("Shizuku"),
    ANOTHER_PHONE("By another phone"),
    WIRED_PC("Wired/Computer"),
    ROOT("Root"),
    ACCESSIBILITY("Accessibility"),
}

enum class MouseCursorStyle(val label: String) {
    CLASSIC_GREEN("Classic Green Arrow"),
    NOVA_CYAN("Nova Cyan Arrow"),
    INDIGO_TACTICAL("Indigo Pointer"),
    PRECISION_CROSSHAIR("Precision Crosshair"),
    DOT_RETICLE("Minimal Dot"),
}

enum class CrosshairStyle(val label: String) {
    PLUS("Classic Plus"),
    DOT("Tactical Dot"),
    CIRCLE_DOT("Circle + Dot"),
    BRACKETS("Precision Brackets"),
    T_CROSS("T-Reticle"),
}

enum class PointerCurveMode(val label: String, val subtitle: String) {
    LINEAR("Linear (Raw 1:1)", "Direct 1:1 pointer translation without acceleration"),
    PRECISION("Precision Smooth", "Finer micro-aim near center, steady sweep on wide moves"),
    FAST_FLICK("Fast Flick", "Snappier high-velocity response for quick 180° turns");

    /**
     * Evaluates normalized response in [-1.0..1.0] for an input magnitude in [-1.0..1.0]
     * with deadzone cutoff. Pure math used for both curve preview & mouse calibration.
     */
    fun evaluate(rawInput: Float, deadzone: Float = 0.04f): Float {
        val clamped = rawInput.coerceIn(-1f, 1f)
        val dz = deadzone.coerceIn(0f, 0.35f)
        val mag = abs(clamped)
        if (mag <= dz) return 0f
        val rescaled = ((mag - dz) / (1f - dz)).coerceIn(0f, 1f)
        val curved = when (this) {
            LINEAR -> rescaled
            PRECISION -> rescaled.toDouble().pow(1.65).toFloat()
            FAST_FLICK -> rescaled.toDouble().pow(0.72).toFloat()
        }
        return sign(clamped) * curved.coerceIn(0f, 1f)
    }
}

data class CrosshairConfig(
    val enabled: Boolean = false,
    val showInOverlay: Boolean = false,
    val style: CrosshairStyle = CrosshairStyle.CIRCLE_DOT,
    val colorArgb: Long = 0xFF00E5FF,
    val sizeDp: Float = 24f,
    val thicknessDp: Float = 2.2f,
    val gapDp: Float = 4f,
    val opacity: Float = 0.90f,
    val offsetX: Int = 0,
    val offsetY: Int = 0,
)

data class SmartModeConfig(
    val enabled: Boolean = true,
    val toggleKey: String = "MOUSE_RIGHT",
    val autoShowCursorOnBag: Boolean = true,
    val centerCursorOnToggle: Boolean = true,
)

data class PointerProConfig(
    val curveMode: PointerCurveMode = PointerCurveMode.LINEAR,
    val adsSensitivityMultiplier: Float = 0.75f,
    val deadzone: Float = 0.04f,
)

enum class MouseDisplayPosition(val label: String) {
    CENTER("Center"),
    LAST_POSITION("Last Position"),
}

data class FpsViewConfig(
    val switchViewHotkey: String = "TAB",
    val resetViewHotkey: String = "",
    val mouseDisplayPosition: MouseDisplayPosition = MouseDisplayPosition.CENTER,
    val horizontalSensitivity: Float = 1.25f,
    val verticalSensitivity: Float = 1.15f,
    val customViewFrame: Boolean = false,
    val preventViewFreezing: Boolean = true,
    val premiumSensitivity: Boolean = true,
    val counterAcceleration: Boolean = true,
)

data class HudProConfig(
    val hudButtonOpacity: Float = 0.88f,
    val hideKeyBadgesInOverlay: Boolean = false,
    val showPerfOverlay: Boolean = true,
    val keepScreenOn: Boolean = false,
    val showDeviceInfoMonitor: Boolean = false,
    val showCpsMonitor: Boolean = false,
)

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val language: AppLanguage = AppLanguage.EN,
    val activationMode: ActivationMode = ActivationMode.WIRELESS,
    val touchCompatibleMode: Boolean = true,
    val mouseCursorStyle: MouseCursorStyle = MouseCursorStyle.CLASSIC_GREEN,
    val mouseCursorScale: Float = 1.0f,
    val addedGamePackages: Set<String> = emptySet(),
    val hapticsEnabled: Boolean = true,
    val soundFeedbackEnabled: Boolean = false,
    val defaultSensitivityX: Float = 1.0f,
    val defaultSensitivityY: Float = 1.0f,
    val defaultSmoothing: Float = 0.0f,
    val snapToGridDefault: Boolean = true,
    val toolbarOpacity: Float = 0.90f,
    val activeProfileId: String? = null,
    val onboardingAcknowledged: Boolean = false,
    val calibration: CalibrationSnapshot = CalibrationSnapshot(),
    val crosshair: CrosshairConfig = CrosshairConfig(),
    val smartMode: SmartModeConfig = SmartModeConfig(),
    val pointerPro: PointerProConfig = PointerProConfig(),
    val hudPro: HudProConfig = HudProConfig(),
    val fpsView: FpsViewConfig = FpsViewConfig(),
    val gameOnlyOverlayMode: Boolean = true,
    val barrelRecoilSpeed: Float = 0f,
    val barrelRecoilDelayMs: Int = 80,
)

class AppPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val ACTIVATION_MODE = stringPreferencesKey("activation_mode")
        val TOUCH_COMPATIBLE = booleanPreferencesKey("touch_compatible_mode")
        val CURSOR_STYLE = stringPreferencesKey("mouse_cursor_style")
        val CURSOR_SCALE = floatPreferencesKey("mouse_cursor_scale")
        val ADDED_GAMES = stringSetPreferencesKey("added_game_packages")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val SOUND = booleanPreferencesKey("sound_enabled")
        val SENS_X = floatPreferencesKey("default_sens_x")
        val SENS_Y = floatPreferencesKey("default_sens_y")
        val SMOOTHING = floatPreferencesKey("default_smoothing")
        val SNAP_GRID = booleanPreferencesKey("snap_to_grid")
        val TOOLBAR_OPACITY = floatPreferencesKey("toolbar_opacity")
        val ACTIVE_PROFILE_ID = stringPreferencesKey("active_profile_id")
        val ONBOARDING_ACK = booleanPreferencesKey("onboarding_acknowledged")
        val CAL_WIDTH = intPreferencesKey("cal_width_px")
        val CAL_HEIGHT = intPreferencesKey("cal_height_px")
        val CAL_DPI = intPreferencesKey("cal_density_dpi")
        val CAL_ORIENTATION = stringPreferencesKey("cal_orientation")
        val CAL_TIME = stringPreferencesKey("cal_timestamp")

        // Crosshair Studio
        val CH_ENABLED = booleanPreferencesKey("ch_enabled")
        val CH_SHOW_OVERLAY = booleanPreferencesKey("ch_show_overlay")
        val CH_STYLE = stringPreferencesKey("ch_style")
        val CH_COLOR = longPreferencesKey("ch_color_argb")
        val CH_SIZE = floatPreferencesKey("ch_size_dp")
        val CH_THICKNESS = floatPreferencesKey("ch_thickness_dp")
        val CH_GAP = floatPreferencesKey("ch_gap_dp")
        val CH_OPACITY = floatPreferencesKey("ch_opacity")
        val CH_OFFSET_X = intPreferencesKey("ch_offset_x")
        val CH_OFFSET_Y = intPreferencesKey("ch_offset_y")

        // Smart Mode
        val SMART_ENABLED = booleanPreferencesKey("smart_mode_enabled")
        val SMART_TOGGLE_KEY = stringPreferencesKey("smart_mode_toggle_key")
        val SMART_AUTO_BAG = booleanPreferencesKey("smart_mode_auto_bag")
        val SMART_CENTER_CURSOR = booleanPreferencesKey("smart_mode_center_cursor")

        // Pointer Curve Pro
        val PTR_CURVE = stringPreferencesKey("ptr_curve_mode")
        val PTR_ADS_MULT = floatPreferencesKey("ptr_ads_mult")
        val PTR_DEADZONE = floatPreferencesKey("ptr_deadzone")

        // HUD Pro Appearance & Radial Utilities
        val HUD_BTN_OPACITY = floatPreferencesKey("hud_button_opacity")
        val HUD_HIDE_BADGES = booleanPreferencesKey("hud_hide_badges")
        val HUD_PERF_OVERLAY = booleanPreferencesKey("hud_perf_overlay")
        val HUD_KEEP_SCREEN_ON = booleanPreferencesKey("hud_keep_screen_on")
        val HUD_DEVICE_INFO = booleanPreferencesKey("hud_device_info_monitor")
        val HUD_CPS_MONITOR = booleanPreferencesKey("hud_cps_monitor")

        // FPS View Configuration
        val FPS_SWITCH_KEY = stringPreferencesKey("fps_switch_view_hotkey")
        val FPS_RESET_KEY = stringPreferencesKey("fps_reset_view_hotkey")
        val FPS_MOUSE_POS = stringPreferencesKey("fps_mouse_display_pos")
        val FPS_SENS_H = floatPreferencesKey("fps_sens_h")
        val FPS_SENS_V = floatPreferencesKey("fps_sens_v")
        val FPS_CUSTOM_FRAME = booleanPreferencesKey("fps_custom_frame")
        val FPS_PREVENT_FREEZE = booleanPreferencesKey("fps_prevent_freeze")
        val FPS_PREMIUM_SENS = booleanPreferencesKey("fps_premium_sens")
        val FPS_COUNTER_ACCEL = booleanPreferencesKey("fps_counter_accel")

        // GG Mouse Pro Game-Only Overlay & Barrel Control
        val GAME_ONLY_OVERLAY = booleanPreferencesKey("game_only_overlay_mode")
        val BARREL_RECOIL_SPEED = floatPreferencesKey("barrel_recoil_speed")
        val BARREL_RECOIL_DELAY_MS = intPreferencesKey("barrel_recoil_delay_ms")
    }

    val preferences: Flow<AppPreferences> = context.novaDataStore.data.map { prefs ->
        AppPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.LIGHT,
            language = prefs[Keys.LANGUAGE]?.let { code ->
                AppLanguage.entries.firstOrNull { it.code == code }
            } ?: AppLanguage.EN,
            activationMode = prefs[Keys.ACTIVATION_MODE]?.let { runCatching { ActivationMode.valueOf(it) }.getOrNull() }
                ?: ActivationMode.WIRELESS,
            touchCompatibleMode = prefs[Keys.TOUCH_COMPATIBLE] ?: true,
            mouseCursorStyle = prefs[Keys.CURSOR_STYLE]?.let { runCatching { MouseCursorStyle.valueOf(it) }.getOrNull() }
                ?: MouseCursorStyle.CLASSIC_GREEN,
            mouseCursorScale = prefs[Keys.CURSOR_SCALE] ?: 1.0f,
            addedGamePackages = prefs[Keys.ADDED_GAMES] ?: emptySet(),
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            soundFeedbackEnabled = prefs[Keys.SOUND] ?: false,
            defaultSensitivityX = prefs[Keys.SENS_X] ?: 1.0f,
            defaultSensitivityY = prefs[Keys.SENS_Y] ?: 1.0f,
            defaultSmoothing = prefs[Keys.SMOOTHING] ?: 0.0f,
            snapToGridDefault = prefs[Keys.SNAP_GRID] ?: true,
            toolbarOpacity = prefs[Keys.TOOLBAR_OPACITY] ?: 0.90f,
            activeProfileId = prefs[Keys.ACTIVE_PROFILE_ID]?.ifBlank { null },
            onboardingAcknowledged = prefs[Keys.ONBOARDING_ACK] ?: false,
            calibration = CalibrationSnapshot(
                widthPx = prefs[Keys.CAL_WIDTH] ?: 0,
                heightPx = prefs[Keys.CAL_HEIGHT] ?: 0,
                densityDpi = prefs[Keys.CAL_DPI] ?: 0,
                orientation = prefs[Keys.CAL_ORIENTATION] ?: "portrait",
                calibratedAtIso = prefs[Keys.CAL_TIME] ?: "",
            ),
            crosshair = CrosshairConfig(
                enabled = prefs[Keys.CH_ENABLED] ?: false,
                showInOverlay = prefs[Keys.CH_SHOW_OVERLAY] ?: false,
                style = prefs[Keys.CH_STYLE]?.let { runCatching { CrosshairStyle.valueOf(it) }.getOrNull() }
                    ?: CrosshairStyle.CIRCLE_DOT,
                colorArgb = prefs[Keys.CH_COLOR] ?: 0xFF00E5FF,
                sizeDp = prefs[Keys.CH_SIZE] ?: 24f,
                thicknessDp = prefs[Keys.CH_THICKNESS] ?: 2.2f,
                gapDp = prefs[Keys.CH_GAP] ?: 4f,
                opacity = prefs[Keys.CH_OPACITY] ?: 0.90f,
                offsetX = prefs[Keys.CH_OFFSET_X] ?: 0,
                offsetY = prefs[Keys.CH_OFFSET_Y] ?: 0,
            ),
            smartMode = SmartModeConfig(
                enabled = prefs[Keys.SMART_ENABLED] ?: true,
                toggleKey = prefs[Keys.SMART_TOGGLE_KEY] ?: "MOUSE_RIGHT",
                autoShowCursorOnBag = prefs[Keys.SMART_AUTO_BAG] ?: true,
                centerCursorOnToggle = prefs[Keys.SMART_CENTER_CURSOR] ?: true,
            ),
            pointerPro = PointerProConfig(
                curveMode = prefs[Keys.PTR_CURVE]?.let { runCatching { PointerCurveMode.valueOf(it) }.getOrNull() }
                    ?: PointerCurveMode.LINEAR,
                adsSensitivityMultiplier = prefs[Keys.PTR_ADS_MULT] ?: 0.75f,
                deadzone = prefs[Keys.PTR_DEADZONE] ?: 0.04f,
            ),
            hudPro = HudProConfig(
                hudButtonOpacity = prefs[Keys.HUD_BTN_OPACITY] ?: 0.88f,
                hideKeyBadgesInOverlay = prefs[Keys.HUD_HIDE_BADGES] ?: false,
                showPerfOverlay = prefs[Keys.HUD_PERF_OVERLAY] ?: true,
                keepScreenOn = prefs[Keys.HUD_KEEP_SCREEN_ON] ?: false,
                showDeviceInfoMonitor = prefs[Keys.HUD_DEVICE_INFO] ?: false,
                showCpsMonitor = prefs[Keys.HUD_CPS_MONITOR] ?: false,
            ),
            fpsView = FpsViewConfig(
                switchViewHotkey = prefs[Keys.FPS_SWITCH_KEY] ?: "TAB",
                resetViewHotkey = prefs[Keys.FPS_RESET_KEY] ?: "",
                mouseDisplayPosition = prefs[Keys.FPS_MOUSE_POS]?.let {
                    runCatching { MouseDisplayPosition.valueOf(it) }.getOrNull()
                } ?: MouseDisplayPosition.CENTER,
                horizontalSensitivity = prefs[Keys.FPS_SENS_H] ?: 1.25f,
                verticalSensitivity = prefs[Keys.FPS_SENS_V] ?: 1.15f,
                customViewFrame = prefs[Keys.FPS_CUSTOM_FRAME] ?: false,
                preventViewFreezing = prefs[Keys.FPS_PREVENT_FREEZE] ?: true,
                premiumSensitivity = prefs[Keys.FPS_PREMIUM_SENS] ?: true,
                counterAcceleration = prefs[Keys.FPS_COUNTER_ACCEL] ?: true,
            ),
            gameOnlyOverlayMode = prefs[Keys.GAME_ONLY_OVERLAY] ?: true,
            barrelRecoilSpeed = prefs[Keys.BARREL_RECOIL_SPEED] ?: 0f,
            barrelRecoilDelayMs = prefs[Keys.BARREL_RECOIL_DELAY_MS] ?: 80,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.novaDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.novaDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setActivationMode(mode: ActivationMode) {
        context.novaDataStore.edit { it[Keys.ACTIVATION_MODE] = mode.name }
    }

    suspend fun setTouchCompatibleMode(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.TOUCH_COMPATIBLE] = enabled }
    }

    suspend fun setMouseCursor(style: MouseCursorStyle, scale: Float) {
        context.novaDataStore.edit {
            it[Keys.CURSOR_STYLE] = style.name
            it[Keys.CURSOR_SCALE] = scale.coerceIn(0.6f, 2.0f)
        }
    }

    suspend fun addGamePackage(packageName: String) {
        context.novaDataStore.edit { prefs ->
            val current = prefs[Keys.ADDED_GAMES] ?: emptySet()
            prefs[Keys.ADDED_GAMES] = current + packageName
        }
    }

    suspend fun removeGamePackage(packageName: String) {
        context.novaDataStore.edit { prefs ->
            val current = prefs[Keys.ADDED_GAMES] ?: emptySet()
            prefs[Keys.ADDED_GAMES] = current - packageName
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.SOUND] = enabled }
    }

    suspend fun setDefaultSensitivity(x: Float, y: Float, smoothing: Float) {
        context.novaDataStore.edit {
            it[Keys.SENS_X] = x.coerceIn(0.1f, 10f)
            it[Keys.SENS_Y] = y.coerceIn(0.1f, 10f)
            it[Keys.SMOOTHING] = smoothing.coerceIn(0f, 1f)
        }
    }

    suspend fun setSnapToGridDefault(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.SNAP_GRID] = enabled }
    }

    suspend fun setToolbarOpacity(opacity: Float) {
        context.novaDataStore.edit { it[Keys.TOOLBAR_OPACITY] = opacity.coerceIn(0.4f, 1.0f) }
    }

    suspend fun setActiveProfileId(profileId: String?) {
        context.novaDataStore.edit { it[Keys.ACTIVE_PROFILE_ID] = profileId.orEmpty() }
    }

    suspend fun setOnboardingAcknowledged() {
        context.novaDataStore.edit { it[Keys.ONBOARDING_ACK] = true }
    }

    suspend fun saveCalibration(snapshot: CalibrationSnapshot) {
        context.novaDataStore.edit {
            it[Keys.CAL_WIDTH] = snapshot.widthPx
            it[Keys.CAL_HEIGHT] = snapshot.heightPx
            it[Keys.CAL_DPI] = snapshot.densityDpi
            it[Keys.CAL_ORIENTATION] = snapshot.orientation
            it[Keys.CAL_TIME] = snapshot.calibratedAtIso
        }
    }

    suspend fun updateCrosshairConfig(config: CrosshairConfig) {
        context.novaDataStore.edit {
            it[Keys.CH_ENABLED] = config.enabled
            it[Keys.CH_SHOW_OVERLAY] = config.showInOverlay
            it[Keys.CH_STYLE] = config.style.name
            it[Keys.CH_COLOR] = config.colorArgb
            it[Keys.CH_SIZE] = config.sizeDp.coerceIn(10f, 60f)
            it[Keys.CH_THICKNESS] = config.thicknessDp.coerceIn(1f, 6f)
            it[Keys.CH_GAP] = config.gapDp.coerceIn(0f, 18f)
            it[Keys.CH_OPACITY] = config.opacity.coerceIn(0.15f, 1.0f)
            it[Keys.CH_OFFSET_X] = config.offsetX.coerceIn(-40, 40)
            it[Keys.CH_OFFSET_Y] = config.offsetY.coerceIn(-40, 40)
        }
    }

    suspend fun updateSmartModeConfig(config: SmartModeConfig) {
        context.novaDataStore.edit {
            it[Keys.SMART_ENABLED] = config.enabled
            it[Keys.SMART_TOGGLE_KEY] = config.toggleKey.ifBlank { "MOUSE_RIGHT" }
            it[Keys.SMART_AUTO_BAG] = config.autoShowCursorOnBag
            it[Keys.SMART_CENTER_CURSOR] = config.centerCursorOnToggle
        }
    }

    suspend fun updatePointerProConfig(config: PointerProConfig) {
        context.novaDataStore.edit {
            it[Keys.PTR_CURVE] = config.curveMode.name
            it[Keys.PTR_ADS_MULT] = config.adsSensitivityMultiplier.coerceIn(0.2f, 2.0f)
            it[Keys.PTR_DEADZONE] = config.deadzone.coerceIn(0f, 0.30f)
        }
    }

    suspend fun updateHudProConfig(config: HudProConfig) {
        context.novaDataStore.edit {
            it[Keys.HUD_BTN_OPACITY] = config.hudButtonOpacity.coerceIn(0.10f, 1.0f)
            it[Keys.HUD_HIDE_BADGES] = config.hideKeyBadgesInOverlay
            it[Keys.HUD_PERF_OVERLAY] = config.showPerfOverlay
            it[Keys.HUD_KEEP_SCREEN_ON] = config.keepScreenOn
            it[Keys.HUD_DEVICE_INFO] = config.showDeviceInfoMonitor
            it[Keys.HUD_CPS_MONITOR] = config.showCpsMonitor
        }
    }

    suspend fun updateFpsViewConfig(config: FpsViewConfig) {
        context.novaDataStore.edit {
            it[Keys.FPS_SWITCH_KEY] = config.switchViewHotkey.ifBlank { "TAB" }
            it[Keys.FPS_RESET_KEY] = config.resetViewHotkey
            it[Keys.FPS_MOUSE_POS] = config.mouseDisplayPosition.name
            it[Keys.FPS_SENS_H] = config.horizontalSensitivity.coerceIn(0.1f, 5.0f)
            it[Keys.FPS_SENS_V] = config.verticalSensitivity.coerceIn(0.1f, 5.0f)
            it[Keys.FPS_CUSTOM_FRAME] = config.customViewFrame
            it[Keys.FPS_PREVENT_FREEZE] = config.preventViewFreezing
            it[Keys.FPS_PREMIUM_SENS] = config.premiumSensitivity
            it[Keys.FPS_COUNTER_ACCEL] = config.counterAcceleration
        }
    }

    suspend fun setGameOnlyOverlayMode(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.GAME_ONLY_OVERLAY] = enabled }
    }

    suspend fun setBarrelControl(speedPxPerSec: Float, delayMs: Int) {
        context.novaDataStore.edit {
            it[Keys.BARREL_RECOIL_SPEED] = speedPxPerSec.coerceIn(0f, 1200f)
            it[Keys.BARREL_RECOIL_DELAY_MS] = delayMs.coerceIn(0, 1000)
        }
    }

    suspend fun resetAllSettings() {
        context.novaDataStore.edit { it.clear() }
    }
}
