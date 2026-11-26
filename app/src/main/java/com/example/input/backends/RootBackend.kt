package com.example.input.backends

import com.example.core.model.CapabilityState
import com.example.core.model.SystemStatus
import com.example.input.api.BackendCapabilities
import com.example.input.api.BackendResult
import com.example.input.api.DispatchResult
import com.example.input.api.InputBackend
import com.example.input.api.MappedAction
import java.io.File

data class RootDiagnosticInfo(
    val suBinaryFound: Boolean,
    val detectedPath: String?,
    val status: SystemStatus,
    val detail: String,
)

/**
 * Optional, strictly isolated Root environment detector.
 * Performs read-only path inspection only; never executes hidden shell commands or modifies system files.
 */
class RootBackend : InputBackend {

    override val id: String = "root_optional"

    private val candidatePaths = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/su/bin/su",
        "/data/local/su",
        "/data/local/bin/su",
        "/data/local/xbin/su",
        "/vendor/bin/su",
    )

    fun inspectRootEnvironment(): RootDiagnosticInfo {
        val foundPath = candidatePaths.firstOrNull { path ->
            runCatching { File(path).exists() }.getOrDefault(false)
        }
        return if (foundPath != null) {
            RootDiagnosticInfo(
                suBinaryFound = true,
                detectedPath = foundPath,
                status = SystemStatus.NOT_TESTED,
                detail = "Detected su binary at $foundPath. Root authorization has NOT been requested or verified. Nova Keymapper never runs silent root commands.",
            )
        } else {
            RootDiagnosticInfo(
                suBinaryFound = false,
                detectedPath = null,
                status = SystemStatus.UNAVAILABLE,
                detail = "No standard su binary detected. Device appears non-rooted (normal for stock Android devices).",
            )
        }
    }

    override suspend fun inspectCapabilities(): BackendCapabilities {
        val diag = inspectRootEnvironment()
        return BackendCapabilities(
            backendId = id,
            displayName = "Root Backend (Optional)",
            canObserveAppFocusedKeyboard = false,
            canObserveAppFocusedMouse = false,
            canDispatchAccessibilityGestures = false,
            canPerformPrivilegedInputInjection = false,
            supportedActions = emptySet(),
            state = if (diag.suBinaryFound) CapabilityState.NOT_TESTED else CapabilityState.UNAVAILABLE,
            systemStatus = diag.status,
            explanation = diag.detail,
            limitations = listOf(
                "Root is completely optional and disabled by default.",
                "Explicit per-operation root approval and physical device validation are required before enabling any root input path.",
                "No boot persistence or hidden system modifications are performed.",
            ),
        )
    }

    override suspend fun initialize(): BackendResult {
        val diag = inspectRootEnvironment()
        return BackendResult.Unavailable(diag.detail, diag.status)
    }

    override suspend fun dispatch(action: MappedAction): DispatchResult =
        DispatchResult.Unsupported(
            backendId = id,
            reason = "Root dispatch is not enabled or verified. Nova Keymapper will not execute unconfirmed root shell commands.",
        )

    override suspend fun shutdown() = Unit
}
