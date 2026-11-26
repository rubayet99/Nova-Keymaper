package com.example.input.backends

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import com.example.core.model.CapabilityState
import com.example.core.model.SystemStatus
import com.example.input.api.BackendCapabilities
import com.example.input.api.BackendResult
import com.example.input.api.DispatchResult
import com.example.input.api.InputBackend
import com.example.input.api.MappedAction

data class ShizukuDiagnosticInfo(
    val isInstalled: Boolean,
    val versionName: String?,
    val isBinderReachable: Boolean,
    val isBinderAlive: Boolean,
    val status: SystemStatus,
    val detail: String,
)

/**
 * Truthful Shizuku environment & binder diagnostics backend.
 * Inspects real package installation (moe.shizuku.privileged.api) and official Shizuku provider
 * reachability without fabricating permissions or falsely claiming INJECT_EVENTS support.
 */
class ShizukuBackend(private val context: Context) : InputBackend {

    override val id: String = "shizuku"

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        private const val SHIZUKU_PROVIDER_AUTHORITY = "moe.shizuku.privileged.api.shizuku"
    }

    fun inspectShizuku(): ShizukuDiagnosticInfo {
        val pm = context.packageManager
        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(SHIZUKU_PACKAGE, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(SHIZUKU_PACKAGE, 0)
            }
        }.getOrNull()

        if (pkgInfo == null) {
            return ShizukuDiagnosticInfo(
                isInstalled = false,
                versionName = null,
                isBinderReachable = false,
                isBinderAlive = false,
                status = SystemStatus.NOT_INSTALLED,
                detail = "Shizuku app ($SHIZUKU_PACKAGE) is not installed on this device.",
            )
        }

        val version = pkgInfo.versionName ?: "unknown"
        // Probe Shizuku's documented ContentProvider authority safely without crashing on denial
        val probeResult = runCatching {
            val uri = Uri.parse("content://$SHIZUKU_PROVIDER_AUTHORITY")
            val extras = Bundle().apply {
                putString("shizuku:attach-reply-package", context.packageName)
            }
            context.contentResolver.call(uri, "sendBinder", null, extras)
        }

        val replyBundle = probeResult.getOrNull()
        val binder = replyBundle?.getBinder("shizuku:attach-reply-binder")
        val binderAlive = binder?.isBinderAlive == true

        return when {
            binderAlive -> ShizukuDiagnosticInfo(
                isInstalled = true,
                versionName = version,
                isBinderReachable = true,
                isBinderAlive = true,
                status = SystemStatus.PERMISSION_REQUIRED,
                detail = "Shizuku v$version binder is alive. App-level Shizuku API permission and shell privilege verification are required. Note: ADB shell UID does not automatically grant INJECT_EVENTS on all devices.",
            )
            probeResult.exceptionOrNull() is SecurityException -> ShizukuDiagnosticInfo(
                isInstalled = true,
                versionName = version,
                isBinderReachable = true,
                isBinderAlive = false,
                status = SystemStatus.PERMISSION_REQUIRED,
                detail = "Shizuku v$version is installed and reachable, but binder access requires user authorization inside the Shizuku app.",
            )
            else -> ShizukuDiagnosticInfo(
                isInstalled = true,
                versionName = version,
                isBinderReachable = false,
                isBinderAlive = false,
                status = SystemStatus.OFFLINE,
                detail = "Shizuku v$version is installed, but its service is not currently running. Start Shizuku via Wireless Debugging (Android 11+) or PC ADB.",
            )
        }
    }

    fun getLaunchShizukuIntent(): Intent? =
        context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)

    override suspend fun inspectCapabilities(): BackendCapabilities {
        val diag = inspectShizuku()
        val capabilityState = when (diag.status) {
            SystemStatus.NOT_INSTALLED, SystemStatus.OFFLINE -> CapabilityState.UNAVAILABLE
            SystemStatus.PERMISSION_REQUIRED -> CapabilityState.PERMISSION_REQUIRED
            else -> CapabilityState.LIMITED
        }
        return BackendCapabilities(
            backendId = id,
            displayName = "Shizuku Privileged Bridge",
            canObserveAppFocusedKeyboard = false,
            canObserveAppFocusedMouse = false,
            canDispatchAccessibilityGestures = false,
            canPerformPrivilegedInputInjection = false,
            supportedActions = emptySet(),
            state = capabilityState,
            systemStatus = diag.status,
            explanation = diag.detail,
            limitations = listOf(
                "Shizuku permission does not automatically grant Android INJECT_EVENTS or signature-only system permissions.",
                "On Android 11+ non-root devices, Shizuku must be restarted after reboot via Wireless Debugging.",
                "Direct cross-app input injection via Shizuku requires device- and API-specific validation on physical hardware.",
            ),
        )
    }

    override suspend fun initialize(): BackendResult {
        val diag = inspectShizuku()
        return BackendResult.Unavailable(
            reason = diag.detail,
            status = diag.status,
        )
    }

    override suspend fun dispatch(action: MappedAction): DispatchResult =
        DispatchResult.Unsupported(
            backendId = id,
            reason = "Shizuku input dispatch is not verified on this device/API level. Use Accessibility Gesture Test for supported gestures.",
        )

    override suspend fun shutdown() = Unit
}
