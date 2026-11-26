package com.example.core.device

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

data class SystemChecksSnapshot(
    val developerOptionsEnabled: Boolean = false,
    val usbDebuggingEnabled: Boolean = false,
    val wirelessDebuggingEnabled: Boolean = false,
    val overlayPermissionGranted: Boolean = false,
    val ignoringBatteryOptimizations: Boolean = false,
    val powerSaveModeActive: Boolean = false,
    val totalMemoryMb: Long = 0L,
    val availableMemoryMb: Long = 0L,
    val screenWidthPx: Int = 0,
    val screenHeightPx: Int = 0,
) {
    val allRequiredPermissionsGranted: Boolean
        get() = overlayPermissionGranted && ignoringBatteryOptimizations
}

/**
 * Reads genuine Android system settings, battery/power states, and live RAM metrics.
 * Never fabricates enabled states.
 */
object SystemSettingsInspector {

    fun inspect(context: Context): SystemChecksSnapshot {
        val cr = context.contentResolver
        val devEnabled = runCatching {
            Settings.Global.getInt(cr, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
        }.getOrDefault(false)

        val adbEnabled = runCatching {
            Settings.Global.getInt(cr, Settings.Global.ADB_ENABLED, 0) == 1
        }.getOrDefault(false)

        val wifiAdbEnabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                Settings.Global.getInt(cr, "adb_wifi_enabled", 0) == 1
            }.getOrDefault(false)
        } else {
            false
        }

        val overlayGranted = runCatching {
            Settings.canDrawOverlays(context)
        }.getOrDefault(false)

        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val ignoringBattery = runCatching {
            pm?.isIgnoringBatteryOptimizations(context.packageName) == true
        }.getOrDefault(false)
        val powerSave = runCatching {
            pm?.isPowerSaveMode == true
        }.getOrDefault(false)

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        runCatching { am?.getMemoryInfo(memInfo) }
        val totalMb = memInfo.totalMem / (1024L * 1024L)
        val availMb = memInfo.availMem / (1024L * 1024L)
        val dm = context.resources.displayMetrics

        return SystemChecksSnapshot(
            developerOptionsEnabled = devEnabled,
            usbDebuggingEnabled = adbEnabled,
            wirelessDebuggingEnabled = wifiAdbEnabled,
            overlayPermissionGranted = overlayGranted,
            ignoringBatteryOptimizations = ignoringBattery,
            powerSaveModeActive = powerSave,
            totalMemoryMb = totalMb,
            availableMemoryMb = availMb,
            screenWidthPx = dm.widthPixels,
            screenHeightPx = dm.heightPixels,
        )
    }
}
