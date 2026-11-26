package com.example.input.api

import com.example.core.model.ActionType
import com.example.core.model.CapabilityState
import com.example.core.model.ControlMapping
import com.example.core.model.SystemStatus

data class BackendCapabilities(
    val backendId: String,
    val displayName: String,
    val canObserveAppFocusedKeyboard: Boolean,
    val canObserveAppFocusedMouse: Boolean,
    val canDispatchAccessibilityGestures: Boolean,
    val canPerformPrivilegedInputInjection: Boolean,
    val supportedActions: Set<ActionType>,
    val state: CapabilityState,
    val systemStatus: SystemStatus,
    val explanation: String,
    val limitations: List<String>,
)

sealed interface MappedAction {
    data class Tap(val xPx: Float, val yPx: Float, val durationMs: Long = 50L) : MappedAction
    data class Hold(val xPx: Float, val yPx: Float, val durationMs: Long = 400L) : MappedAction
    data class Swipe(
        val startXPx: Float,
        val startYPx: Float,
        val endXPx: Float,
        val endYPx: Float,
        val durationMs: Long = 220L,
    ) : MappedAction
}

sealed interface BackendResult {
    data class Ready(val message: String) : BackendResult
    data class Unavailable(val reason: String, val status: SystemStatus) : BackendResult
}

sealed interface DispatchResult {
    data class Dispatched(val backendId: String, val detail: String) : DispatchResult
    data class Cancelled(val backendId: String, val detail: String) : DispatchResult
    data class Unsupported(val backendId: String, val reason: String) : DispatchResult
    data class Failed(val backendId: String, val error: String) : DispatchResult
}

interface InputBackend {
    val id: String
    suspend fun inspectCapabilities(): BackendCapabilities
    suspend fun initialize(): BackendResult
    suspend fun dispatch(action: MappedAction): DispatchResult
    suspend fun shutdown()
}

data class ControlCapabilityAssessment(
    val control: ControlMapping,
    val state: CapabilityState,
    val executableBackendId: String?,
    val reason: String,
)
