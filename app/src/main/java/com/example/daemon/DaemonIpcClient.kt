package com.example.daemon

import android.net.LocalSocket
import android.net.LocalSocketAddress
import com.example.core.datastore.FpsViewConfig
import com.example.core.datastore.PointerProConfig
import com.example.core.model.KeymapProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter

data class DaemonHealthStatus(
    val isAlive: Boolean = false,
    val uid: Int = -1,
    val pid: Int = -1,
    val injectorReady: Boolean = false,
    val writeSecureSettingsGranted: Boolean = false,
    val pointerLocked: Boolean = false,
    val activePointers: Int = 0,
    val uptimeMs: Long = 0L,
)

/**
 * Local abstract-socket IPC client for communicating with the UID 2000 `InputInjectorMain` daemon.
 */
class DaemonIpcClient {

    @Volatile
    private var sessionToken: String = ""

    fun setSessionToken(token: String) {
        sessionToken = token
    }

    suspend fun ping(): DaemonHealthStatus {
        val resp = sendCommand(JSONObject().put("cmd", "PING")) ?: return DaemonHealthStatus()
        if (!resp.optBoolean("ok", false)) return DaemonHealthStatus()
        return DaemonHealthStatus(
            isAlive = true,
            uid = resp.optInt("uid", -1),
            pid = resp.optInt("pid", -1),
            injectorReady = resp.optBoolean("injectorReady", false),
            writeSecureSettingsGranted = resp.optBoolean("writeSecureSettingsGranted", false),
            pointerLocked = resp.optBoolean("pointerLocked", false),
            activePointers = resp.optInt("activePointers", 0),
            uptimeMs = resp.optLong("uptimeMs", 0L),
        )
    }

    suspend fun pushProfile(
        profile: KeymapProfile,
        screenWidthPx: Int,
        screenHeightPx: Int,
        fpsConfig: FpsViewConfig,
        pointerPro: PointerProConfig,
    ): Boolean {
        val controlsArray = JSONArray()
        profile.controls.filter { it.enabled }.forEach { ctrl ->
            val obj = JSONObject()
                .put("id", ctrl.id)
                .put("name", ctrl.name)
                .put("type", ctrl.type.wireValue)
                .put("inputCode", ctrl.inputCode)
                .put("x", ctrl.x.toDouble())
                .put("y", ctrl.y.toDouble())
                .put("width", ctrl.width.toDouble())
                .put("sensX", (profile.sensitivity.x * ctrl.sensitivityMultiplier * fpsConfig.horizontalSensitivity / 5f).toDouble())
                .put("sensY", (profile.sensitivity.y * ctrl.sensitivityMultiplier * fpsConfig.verticalSensitivity / 5f).toDouble())

            // Parse optional recoil or macro metadata encoded in holdBehavior
            parseHoldBehaviorExtras(ctrl.holdBehavior, obj)
            controlsArray.put(obj)
        }

        val payload = JSONObject()
            .put("cmd", "LOAD_PROFILE")
            .put(
                "profile",
                JSONObject()
                    .put("profileId", profile.profileId)
                    .put("screenWidth", screenWidthPx)
                    .put("screenHeight", screenHeightPx)
                    .put("smoothing", profile.sensitivity.smoothing.toDouble())
                    .put("deadzone", pointerPro.deadzone.toDouble())
                    .put("controls", controlsArray),
            )
        return sendCommand(payload)?.optBoolean("ok", false) == true
    }

    suspend fun togglePointerLock(locked: Boolean? = null): Boolean {
        val payload = JSONObject().put("cmd", "TOGGLE_POINTER_LOCK")
        if (locked != null) payload.put("locked", locked)
        return sendCommand(payload)?.optBoolean("pointerLocked", false) == true
    }

    suspend fun dispatchTap(xPx: Float, yPx: Float, durationMs: Long = 55L): Boolean {
        val payload = JSONObject()
            .put("cmd", "TAP")
            .put("x", xPx.toDouble())
            .put("y", yPx.toDouble())
            .put("durationMs", durationMs)
        return sendCommand(payload)?.optBoolean("ok", false) == true
    }

    suspend fun dispatchSwipe(x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Long = 220L): Boolean {
        val payload = JSONObject()
            .put("cmd", "SWIPE")
            .put("x1", x1.toDouble())
            .put("y1", y1.toDouble())
            .put("x2", x2.toDouble())
            .put("y2", y2.toDouble())
            .put("durationMs", durationMs)
        return sendCommand(payload)?.optBoolean("ok", false) == true
    }

    suspend fun getForegroundPackage(): String? {
        val resp = sendCommand(JSONObject().put("cmd", "GET_FOREGROUND_PKG")) ?: return null
        if (!resp.optBoolean("ok", false)) return null
        return resp.optString("packageName").ifBlank { null }
    }

    suspend fun updateBarrelControl(recoilSpeedPxPerSec: Float, recoilDelayMs: Long): Boolean {
        val payload = JSONObject()
            .put("cmd", "UPDATE_BARREL_CONTROL")
            .put("recoilSpeed", recoilSpeedPxPerSec.coerceIn(0f, 1200f).toDouble())
            .put("recoilDelayMs", recoilDelayMs.coerceIn(0L, 1000L))
        return sendCommand(payload)?.optBoolean("ok", false) == true
    }

    suspend fun stopDaemon(): Boolean =
        sendCommand(JSONObject().put("cmd", "STOP"))?.optBoolean("ok", false) == true

    private suspend fun sendCommand(payload: JSONObject): JSONObject? = withContext(Dispatchers.IO) {
        if (sessionToken.isNotBlank()) {
            payload.put("token", sessionToken)
        }
        runCatching {
            LocalSocket().use { socket ->
                socket.connect(LocalSocketAddress(InputInjectorMain.SOCKET_NAME, LocalSocketAddress.Namespace.ABSTRACT))
                socket.soTimeout = 1500
                val writer = BufferedWriter(OutputStreamWriter(socket.outputStream, Charsets.UTF_8))
                val reader = BufferedReader(InputStreamReader(socket.inputStream, Charsets.UTF_8))
                writer.write(payload.toString())
                writer.newLine()
                writer.flush()
                val line = reader.readLine() ?: return@runCatching null
                JSONObject(line)
            }
        }.getOrNull()
    }

    private fun parseHoldBehaviorExtras(holdBehavior: String, target: JSONObject) {
        if (holdBehavior.contains("recoil=")) {
            val parts = holdBehavior.split("|")
            parts.forEach { part ->
                when {
                    part.startsWith("recoil=") -> {
                        val speed = part.removePrefix("recoil=").toFloatOrNull() ?: 0f
                        target.put("recoilSpeed", speed.toDouble())
                    }
                    part.startsWith("recoilDelay=") -> {
                        val delay = part.removePrefix("recoilDelay=").toLongOrNull() ?: 80L
                        target.put("recoilDelayMs", delay)
                    }
                    part.startsWith("macro=") -> {
                        val rawSteps = part.removePrefix("macro=")
                        val stepsArr = JSONArray()
                        rawSteps.split(";").filter { it.isNotBlank() }.forEach { step ->
                            val vals = step.split(",")
                            if (vals.size >= 4) {
                                val stepObj = JSONObject()
                                    .put("x", (vals[0].toFloatOrNull() ?: 0.5f).toDouble())
                                    .put("y", (vals[1].toFloatOrNull() ?: 0.5f).toDouble())
                                    .put("delayMs", vals[2].toLongOrNull() ?: 60L)
                                    .put("holdMs", vals[3].toLongOrNull() ?: 50L)
                                if (vals.size >= 6) {
                                    stepObj.put("endX", (vals[4].toFloatOrNull() ?: 0.5f).toDouble())
                                    stepObj.put("endY", (vals[5].toFloatOrNull() ?: 0.5f).toDouble())
                                }
                                stepsArr.put(stepObj)
                            }
                        }
                        target.put("macroSteps", stepsArr)
                    }
                }
            }
        }
    }
}
