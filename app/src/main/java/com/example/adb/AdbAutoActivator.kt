package com.example.adb

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.example.R
import com.example.daemon.DaemonHealthStatus
import com.example.daemon.DaemonIpcClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.security.SecureRandom

enum class ActivationStage {
    IDLE,
    PAIRING_LISTENING,
    PAIRING_HANDSHAKE,
    ENABLING_ADB_WIFI,
    DISCOVERING_PORT,
    AUTHENTICATING_RSA,
    SPAWNING_DAEMON,
    ACTIVE,
    FAILED,
}

data class DaemonActivationState(
    val stage: ActivationStage = ActivationStage.IDLE,
    val isPaired: Boolean = false,
    val rsaFingerprint: String = "",
    val hasWriteSecureSettings: Boolean = false,
    val isAdbWifiEnabled: Boolean = false,
    val daemonHealth: DaemonHealthStatus = DaemonHealthStatus(),
    val discoveredPorts: AdbDiscoveredPorts = AdbDiscoveredPorts(),
    val statusMessage: String = "Pair once via Wireless Debugging to unlock 1-click auto-activation.",
    val lastError: String? = null,
    val logLines: List<String> = emptyList(),
)

/**
 * Orchestrates:
 * 1. First-time Android 11+ Wireless Debugging pairing via Inline Notification Reply (`RemoteInput`)
 *    and `_adb-tls-pairing._tcp` mDNS auto-discovery.
 * 2. True 1-Click Auto-Activation on every subsequent use:
 *    - Auto-enables `adb_wifi_enabled = 1` via `Settings.Global` when `WRITE_SECURE_SETTINGS` is granted
 *    - Auto-discovers `_adb-tls-connect._tcp` on `127.0.0.1` via `NsdManager`
 *    - Authenticates silently using the persisted RSA-2048 keypair (`A_STLS` TLS 1.3)
 *    - Launches the bundled UID 2000 `InputInjectorMain` daemon via `app_process` in under 1 second
 */
class AdbAutoActivator(
    context: Context,
    val keyManager: AdbKeyManager = AdbKeyManager(context),
    val mdnsDiscovery: AdbMdnsDiscovery = AdbMdnsDiscovery(context),
    val daemonClient: DaemonIpcClient = DaemonIpcClient(),
) {
    private val appContext = context.applicationContext
    private val pairingClient = AdbSpake2PairingClient(keyManager)
    private val protocolClient = AdbProtocolClient(keyManager)
    val pairingManager = AdbPairingManager(appContext, this)

    private val _state = MutableStateFlow(buildSnapshot())
    val state: StateFlow<DaemonActivationState> = _state.asStateFlow()

    private fun buildSnapshot(): DaemonActivationState {
        val paired = keyManager.isPaired()
        val hasSecure = hasWriteSecureSettingsPermission()
        val adbWifi = isAdbWifiGlobalEnabled()
        val fingerprint = runCatching { keyManager.publicKeyFingerprint() }.getOrDefault("--")
        return DaemonActivationState(
            stage = if (paired) ActivationStage.IDLE else ActivationStage.IDLE,
            isPaired = paired,
            rsaFingerprint = fingerprint,
            hasWriteSecureSettings = hasSecure,
            isAdbWifiEnabled = adbWifi,
            discoveredPorts = mdnsDiscovery.discovered.value,
            statusMessage = if (paired) {
                "Paired once (RSA key stored). Tap Activate for 1-click UID 2000 launch."
            } else {
                "Not paired yet. Complete one-time Wireless Debugging pairing to enable 1-click activation."
            },
        )
    }

    suspend fun refreshStatus(): DaemonActivationState {
        val health = daemonClient.ping()
        val paired = keyManager.isPaired()
        val hasSecure = hasWriteSecureSettingsPermission()
        val adbWifi = isAdbWifiGlobalEnabled()
        val fp = runCatching { keyManager.publicKeyFingerprint() }.getOrDefault("--")

        _state.update { current ->
            current.copy(
                stage = if (health.isAlive) ActivationStage.ACTIVE else if (current.stage == ActivationStage.ACTIVE) ActivationStage.IDLE else current.stage,
                isPaired = paired,
                rsaFingerprint = fp,
                hasWriteSecureSettings = hasSecure,
                isAdbWifiEnabled = adbWifi,
                daemonHealth = health,
                discoveredPorts = mdnsDiscovery.discovered.value,
                statusMessage = when {
                    health.isAlive -> "UID ${health.uid} Input Daemon active (PID ${health.pid}, Injector=${if (health.injectorReady) "Ready" else "Fallback"})."
                    paired && hasSecure -> "1-Click Ready: RSA key paired & WRITE_SECURE_SETTINGS granted."
                    paired -> "RSA key paired. Tap Activate when Wireless Debugging is ON."
                    else -> "One-time Wireless Debugging pairing required."
                },
            )
        }
        return _state.value
    }

    fun startPortScanner() {
        mdnsDiscovery.startDiscovery()
        appendLog("mDNS scanner started for _adb-tls-pairing._tcp & _adb-tls-connect._tcp")
        _state.update { it.copy(discoveredPorts = mdnsDiscovery.discovered.value) }
    }

    fun stopPortScanner() {
        mdnsDiscovery.stopDiscovery()
        _state.update { it.copy(discoveredPorts = mdnsDiscovery.discovered.value) }
    }

    /**
     * Performs one-time SPAKE2+ TLS pairing against `127.0.0.1:<pairingPort>`.
     */
    suspend fun pairOnce(pairingCode: String, manualPort: Int? = null): PairingResult {
        val port = manualPort?.takeIf { it in 1..65535 }
            ?: mdnsDiscovery.discovered.value.pairingPort
        if (port == null) {
            val msg = "No pairing port discovered yet. Open Developer Options → Wireless Debugging → Pair device with pairing code, or enter the port manually."
            _state.update { it.copy(stage = ActivationStage.FAILED, lastError = msg, statusMessage = msg) }
            appendLog("PAIR FAILED: $msg")
            return PairingResult.Failure(msg)
        }

        _state.update {
            it.copy(
                stage = ActivationStage.PAIRING_HANDSHAKE,
                lastError = null,
                statusMessage = "Running SPAKE2+ TLS handshake on 127.0.0.1:$port...",
            )
        }
        appendLog("Starting SPAKE2+ pairing on 127.0.0.1:$port...")

        val result = pairingClient.pair(pairingPort = port, pairingCode = pairingCode)
        when (result) {
            is PairingResult.Success -> {
                appendLog("PAIR SUCCESS: Trusted by ${result.peerGuid} (RSA ${result.fingerprint})")
                _state.update {
                    it.copy(
                        stage = ActivationStage.IDLE,
                        isPaired = true,
                        rsaFingerprint = result.fingerprint,
                        lastError = null,
                        statusMessage = "Paired permanently! RSA key saved. Launching 1-click activation...",
                    )
                }
            }
            is PairingResult.Failure -> {
                appendLog("PAIR FAILED: ${result.reason}")
                _state.update {
                    it.copy(
                        stage = ActivationStage.FAILED,
                        lastError = result.reason,
                        statusMessage = result.reason,
                    )
                }
            }
        }
        return result
    }

    /**
     * True 1-Click Auto-Activation (Zero Shizuku, Zero Root):
     * 1. Check if UID 2000 daemon is already running.
     * 2. Auto-enable `adb_wifi_enabled = 1` via `Settings.Global` if `WRITE_SECURE_SETTINGS` is granted.
     * 3. Auto-discover `_adb-tls-connect._tcp` port on `127.0.0.1` via NsdManager (or fallback port).
     * 4. Authenticate silently with saved RSA keypair and spawn `InputInjectorMain` via `app_process`.
     * 5. Verify live daemon IPC response.
     */
    suspend fun activateOneClick(manualConnectPort: Int? = null): Boolean = withContext(Dispatchers.IO) {
        // Step 0: Already active?
        val existing = daemonClient.ping()
        if (existing.isAlive) {
            refreshStatus()
            appendLog("Daemon already active (UID ${existing.uid}, PID ${existing.pid}).")
            return@withContext true
        }

        if (!keyManager.isPaired()) {
            val msg = "Device not paired yet. Complete one-time Wireless Debugging pairing first."
            _state.update { it.copy(stage = ActivationStage.FAILED, lastError = msg, statusMessage = msg) }
            return@withContext false
        }

        // Step 1: Auto-enable adb_wifi_enabled if WRITE_SECURE_SETTINGS is available
        _state.update {
            it.copy(
                stage = ActivationStage.ENABLING_ADB_WIFI,
                lastError = null,
                statusMessage = "Checking Wireless Debugging state...",
            )
        }
        val wifiEnabled = ensureAdbWifiEnabled()
        appendLog("adb_wifi_enabled=$wifiEnabled (WRITE_SECURE_SETTINGS=${hasWriteSecureSettingsPermission()})")

        // Step 2: Discover _adb-tls-connect._tcp port via NsdManager
        _state.update {
            it.copy(
                stage = ActivationStage.DISCOVERING_PORT,
                statusMessage = "Discovering local _adb-tls-connect._tcp port...",
            )
        }
        val connectPort = manualConnectPort?.takeIf { it in 1..65535 }
            ?: mdnsDiscovery.discoverConnectPort(timeoutMs = 3500L)
            ?: keyManager.lastKnownConnectPort().takeIf { it in 1..65535 }

        if (connectPort == null) {
            val msg = if (!wifiEnabled) {
                "Wireless Debugging is OFF. Enable it once in Developer Options (after first daemon boot, WRITE_SECURE_SETTINGS will auto-enable it for you)."
            } else {
                "Could not auto-discover _adb-tls-connect._tcp port on Wi-Fi. Confirm Wireless Debugging is ON or enter the port."
            }
            _state.update { it.copy(stage = ActivationStage.FAILED, lastError = msg, statusMessage = msg) }
            appendLog("ACTIVATE FAILED: $msg")
            return@withContext false
        }
        appendLog("Discovered ADB TLS connect port: 127.0.0.1:$connectPort")

        // Step 3: Silent RSA TLS authenticate & spawn bundled app_process daemon
        _state.update {
            it.copy(
                stage = ActivationStage.AUTHENTICATING_RSA,
                statusMessage = "Authenticating silently with saved RSA key on port $connectPort...",
            )
        }

        val apkPath = appContext.applicationInfo.sourceDir
        val pkgName = appContext.packageName
        val sessionToken = generateSessionToken()
        daemonClient.setSessionToken(sessionToken)

        // Strict launch command using only the app's own signed APK (zero remote code)
        val launchCmd =
            "CLASSPATH=$apkPath app_process /system/bin com.example.daemon.InputInjectorMain $pkgName $sessionToken >/dev/null 2>&1 &"

        _state.update {
            it.copy(
                stage = ActivationStage.SPAWNING_DAEMON,
                statusMessage = "Spawning UID 2000 InputInjector daemon...",
            )
        }
        appendLog("Executing silent RSA ADB spawn on port $connectPort...")

        when (val res = protocolClient.executeShellCommand(connectPort, launchCmd)) {
            is AdbShellResult.Failure -> {
                _state.update {
                    it.copy(
                        stage = ActivationStage.FAILED,
                        lastError = res.reason,
                        statusMessage = "Activation failed: ${res.reason}",
                    )
                }
                appendLog("ADB SHELL ERROR: ${res.reason}")
                return@withContext false
            }
            is AdbShellResult.Success -> {
                appendLog("app_process spawn command accepted; verifying IPC socket...")
            }
        }

        // Step 4: Poll local abstract socket for up to 1.2s for daemon readiness
        repeat(6) {
            delay(200L)
            val health = daemonClient.ping()
            if (health.isAlive) {
                appendLog("DAEMON ACTIVE: UID=${health.uid} PID=${health.pid} WRITE_SECURE_SETTINGS=${health.writeSecureSettingsGranted}")
                refreshStatus()
                return@withContext true
            }
        }

        val timeoutMsg = "ADB shell connected, but daemon IPC socket did not respond. Re-enable Wireless Debugging and retry."
        _state.update { it.copy(stage = ActivationStage.FAILED, lastError = timeoutMsg, statusMessage = timeoutMsg) }
        appendLog("IPC TIMEOUT: $timeoutMsg")
        false
    }

    suspend fun stopDaemon() {
        daemonClient.stopDaemon()
        delay(120L)
        refreshStatus()
        appendLog("Stopped UID 2000 daemon.")
    }

    fun revokeKeys() {
        keyManager.revokeAndResetKeys()
        appendLog("Revoked persisted RSA keypair and generated fresh identity.")
        _state.update {
            it.copy(
                isPaired = false,
                rsaFingerprint = keyManager.publicKeyFingerprint(),
                stage = ActivationStage.IDLE,
                statusMessage = "RSA keypair reset. Pair once in Developer Options to reconnect.",
            )
        }
    }

    fun hasWriteSecureSettingsPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.WRITE_SECURE_SETTINGS,
        ) == PackageManager.PERMISSION_GRANTED

    fun isAdbWifiGlobalEnabled(): Boolean = runCatching {
        Settings.Global.getInt(appContext.contentResolver, "adb_wifi_enabled", 0) == 1
    }.getOrDefault(false)

    private suspend fun ensureAdbWifiEnabled(): Boolean {
        if (isAdbWifiGlobalEnabled()) return true
        if (!hasWriteSecureSettingsPermission()) return false
        val toggled = runCatching {
            Settings.Global.putInt(appContext.contentResolver, "adb_wifi_enabled", 1)
            true
        }.getOrDefault(false)
        if (toggled) {
            delay(450L) // Allow adbd to open its local TLS socket & publish mDNS
        }
        return isAdbWifiGlobalEnabled()
    }

    private fun generateSessionToken(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun appendLog(line: String) {
        val stamp = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date())
        _state.update { cur ->
            cur.copy(logLines = (listOf("[$stamp] $line") + cur.logLines).take(30))
        }
    }
}

/**
 * Manages the Android Notification with inline `RemoteInput` reply field so users can type the
 * 6-digit Wireless Debugging pairing code directly from the notification shade while Developer
 * Options is open on screen.
 */
class AdbPairingManager(
    private val context: Context,
    private val activator: AdbAutoActivator,
) {
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Wireless Debugging Pairing Helper",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Inline 6-digit pairing code reply for first-time Wireless Debugging setup."
            }
            notificationManager?.createNotificationChannel(channel)
        }
    }

    fun showPairingNotification(discoveredPort: Int? = activator.mdnsDiscovery.discovered.value.pairingPort): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }

        ensureChannel()
        activator.startPortScanner()

        val remoteInput = RemoteInput.Builder(KEY_PAIRING_CODE)
            .setLabel("Enter 6-digit code (or code:port)")
            .build()

        val replyIntent = Intent(context, AdbPairingReplyReceiver::class.java).apply {
            action = ACTION_SUBMIT_PAIRING_CODE
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val replyPendingIntent = PendingIntent.getBroadcast(context, 4041, replyIntent, flags)

        val replyAction = NotificationCompat.Action.Builder(
            R.mipmap.ic_launcher,
            "Enter Pairing Code",
            replyPendingIntent,
        )
            .addRemoteInput(remoteInput)
            .setAllowGeneratedReplies(false)
            .build()

        val portHint = if (discoveredPort != null) {
            "Pairing service detected on port $discoveredPort — tap Enter Pairing Code."
        } else {
            "Open Developer Options → Wireless debugging → Pair device with pairing code, then reply here."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Nova Keymapper · Wireless Pairing Ready")
            .setContentText(portHint)
            .setStyle(NotificationCompat.BigTextStyle().bigText(portHint))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .addAction(replyAction)
            .build()

        notificationManager?.notify(NOTIFICATION_ID, notification)
        return true
    }

    fun updatePairingResultNotification(success: Boolean, detail: String) {
        ensureChannel()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(if (success) "Wireless Pairing Complete!" else "Pairing Failed — Retry")
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(false)
            .setAutoCancel(true)
            .build()
        notificationManager?.notify(NOTIFICATION_ID, notification)
    }

    fun dismissPairingNotification() {
        notificationManager?.cancel(NOTIFICATION_ID)
    }

    companion object {
        const val CHANNEL_ID = "nova_adb_pairing_channel"
        const val NOTIFICATION_ID = 4401
        const val ACTION_SUBMIT_PAIRING_CODE = "com.example.nova.action.SUBMIT_PAIRING_CODE"
        const val KEY_PAIRING_CODE = "key_pairing_code"
    }
}
