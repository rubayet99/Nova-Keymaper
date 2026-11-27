package com.example.adb

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.example.NovaApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Receives the 6-digit pairing code typed directly into the inline Notification Reply box
 * while the user is viewing Android Developer Options -> Pair device with pairing code.
 */
class AdbPairingReplyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AdbPairingManager.ACTION_SUBMIT_PAIRING_CODE) return
        val remoteResults = RemoteInput.getResultsFromIntent(intent) ?: return
        val rawInput = remoteResults.getCharSequence(AdbPairingManager.KEY_PAIRING_CODE)?.toString()?.trim().orEmpty()
        if (rawInput.isBlank()) return

        val app = context.applicationContext as? NovaApplication ?: return
        val activator = app.container.adbActivator
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Support either "123456" (auto-discovered mDNS port) or "123456:37891" (explicit port)
                val parts = rawInput.split(":", " ", "/").filter { it.isNotBlank() }
                val code = parts.firstOrNull().orEmpty()
                val explicitPort = parts.getOrNull(1)?.toIntOrNull()

                when (val result = activator.pairOnce(pairingCode = code, manualPort = explicitPort)) {
                    is PairingResult.Success -> {
                        val activated = activator.activateOneClick()
                        val msg = if (activated) {
                            "Paired & UID 2000 daemon active! Future launches need only 1 click."
                        } else {
                            "Paired permanently (RSA ${result.fingerprint}). Return to Nova Keymapper and tap Activate."
                        }
                        activator.pairingManager.updatePairingResultNotification(true, msg)
                    }
                    is PairingResult.Failure -> {
                        activator.pairingManager.updatePairingResultNotification(false, result.reason)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
