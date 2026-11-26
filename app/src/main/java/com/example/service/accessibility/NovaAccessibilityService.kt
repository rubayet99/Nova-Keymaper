package com.example.service.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

data class GestureDispatchRecord(
    val timestampMs: Long,
    val description: String,
    val outcome: String, // COMPLETED, CANCELLED, REJECTED, NOT_CONNECTED
)

/**
 * Privacy-first minimal AccessibilityService for user-triggered gesture dispatch only.
 * Never reads screen text, window hierarchies, or unrelated app content.
 */
class NovaAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally no-op: Nova Keymapper does not read screen content or observe other apps.
    }

    override fun onInterrupt() {
        _lastGesture.value = GestureDispatchRecord(
            timestampMs = System.currentTimeMillis(),
            description = "Service interrupted by Android",
            outcome = "CANCELLED",
        )
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
        super.onDestroy()
    }

    suspend fun performTapGesture(xPx: Float, yPx: Float, durationMs: Long = 60L): GestureDispatchRecord {
        val safeDuration = durationMs.coerceIn(20L, 1500L)
        val path = Path().apply { moveTo(xPx, yPx) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, safeDuration)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchWithCallback(gesture, "Tap (${xPx.toInt()}, ${yPx.toInt()}) ${safeDuration}ms")
    }

    suspend fun performSwipeGesture(
        startXPx: Float,
        startYPx: Float,
        endXPx: Float,
        endYPx: Float,
        durationMs: Long = 240L,
    ): GestureDispatchRecord {
        val safeDuration = durationMs.coerceIn(60L, 2000L)
        val path = Path().apply {
            moveTo(startXPx, startYPx)
            lineTo(endXPx, endYPx)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, safeDuration)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchWithCallback(
            gesture,
            "Swipe (${startXPx.toInt()},${startYPx.toInt()}) -> (${endXPx.toInt()},${endYPx.toInt()}) ${safeDuration}ms",
        )
    }

    private suspend fun dispatchWithCallback(
        gesture: GestureDescription,
        label: String,
    ): GestureDispatchRecord = suspendCancellableCoroutine { cont ->
        val callback = object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                val record = GestureDispatchRecord(System.currentTimeMillis(), label, "COMPLETED")
                _lastGesture.value = record
                _verifiedGestureCount.value = _verifiedGestureCount.value + 1
                if (cont.isActive) cont.resume(record)
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                val record = GestureDispatchRecord(System.currentTimeMillis(), label, "CANCELLED")
                _lastGesture.value = record
                if (cont.isActive) cont.resume(record)
            }
        }
        val accepted = try {
            dispatchGesture(gesture, callback, null)
        } catch (e: Exception) {
            false
        }
        if (!accepted) {
            val record = GestureDispatchRecord(System.currentTimeMillis(), label, "REJECTED")
            _lastGesture.value = record
            if (cont.isActive) cont.resume(record)
        }
    }

    companion object {
        @Volatile
        var instance: NovaAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _lastGesture = MutableStateFlow<GestureDispatchRecord?>(null)
        val lastGesture: StateFlow<GestureDispatchRecord?> = _lastGesture.asStateFlow()

        private val _verifiedGestureCount = MutableStateFlow(0)
        val verifiedGestureCount: StateFlow<Int> = _verifiedGestureCount.asStateFlow()
    }
}
