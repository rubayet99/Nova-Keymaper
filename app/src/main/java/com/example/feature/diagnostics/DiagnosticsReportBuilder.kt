package com.example.feature.diagnostics

import android.content.Context
import android.os.Build
import com.example.core.serialization.ProfileJsonCodec
import com.example.input.InputEngineSnapshot
import org.json.JSONArray
import org.json.JSONObject

/**
 * Generates a privacy-redacted diagnostic JSON report (Master Spec Section 6.11).
 * Never includes pairing codes, private user content, or permanent hardware serials.
 */
object DiagnosticsReportBuilder {

    fun buildSanitizedReportJson(
        context: Context,
        snapshot: InputEngineSnapshot,
        savedProfileCount: Int,
        lastError: String?,
    ): String {
        val dm = context.resources.displayMetrics
        val root = JSONObject().apply {
            put("reportType", "NOVA_KEYMAPPER_DIAGNOSTICS")
            put("generatedAtUtc", ProfileJsonCodec.nowIsoUtc())
            put("privacyNotice", "Redacted report. Contains no pairing codes, passwords, or device serial numbers.")
            put(
                "device",
                JSONObject().apply {
                    put("manufacturer", Build.MANUFACTURER)
                    put("model", Build.MODEL)
                    put("androidRelease", Build.VERSION.RELEASE)
                    put("apiLevel", Build.VERSION.SDK_INT)
                    put("screenWidthPx", dm.widthPixels)
                    put("screenHeightPx", dm.heightPixels)
                    put("densityDpi", dm.densityDpi)
                },
            )
            put(
                "permissionsAndServices",
                JSONObject().apply {
                    put("accessibilityEnabledInSettings", snapshot.accessibilityEnabled)
                    put("accessibilityServiceBound", snapshot.accessibilityBound)
                    put("overlayPermissionGranted", snapshot.overlayPermissionGranted)
                    put("shizukuInstalled", snapshot.shizukuInfo?.isInstalled ?: false)
                    put("shizukuStatus", snapshot.shizukuInfo?.status?.name ?: "UNKNOWN")
                    put("rootSuDetected", snapshot.rootInfo?.suBinaryFound ?: false)
                },
            )
            put("savedProfileCount", savedProfileCount)
            put("externalKeyboardStatus", snapshot.keyboardStatus.name)
            put("externalMouseStatus", snapshot.mouseStatus.name)
            put("activeBackend", snapshot.activeBackendName)
            put("activeBackendState", snapshot.activeBackendState.name)

            val backendsArr = JSONArray()
            snapshot.backends.forEach { b ->
                backendsArr.put(
                    JSONObject().apply {
                        put("id", b.backendId)
                        put("name", b.displayName)
                        put("state", b.state.name)
                        put("systemStatus", b.systemStatus.name)
                        put("canObserveAppFocusedKeyboard", b.canObserveAppFocusedKeyboard)
                        put("canObserveAppFocusedMouse", b.canObserveAppFocusedMouse)
                        put("canDispatchAccessibilityGestures", b.canDispatchAccessibilityGestures)
                        put("canPerformPrivilegedInputInjection", b.canPerformPrivilegedInputInjection)
                        put("supportedActions", JSONArray(b.supportedActions.map { it.wireValue }))
                        put("explanation", b.explanation)
                    },
                )
            }
            put("backendCapabilityMatrix", backendsArr)

            val devicesArr = JSONArray()
            snapshot.connectedDevices.forEach { dev ->
                devicesArr.put(
                    JSONObject().apply {
                        put("name", dev.name)
                        put("descriptorHash", dev.descriptorHash)
                        put("isExternal", dev.isExternal)
                        put("isVirtual", dev.isVirtual)
                        put("sources", JSONArray(dev.sourceFlags))
                    },
                )
            }
            put("visibleInputDevices", devicesArr)
            put("lastError", lastError ?: "None")
        }
        return root.toString(2)
    }
}
