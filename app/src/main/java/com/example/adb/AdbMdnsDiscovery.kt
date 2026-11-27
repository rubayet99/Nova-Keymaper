package com.example.adb

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import java.net.Inet4Address
import java.util.concurrent.Executors

data class AdbDiscoveredPorts(
    val pairingPort: Int? = null,
    val connectPort: Int? = null,
    val hostAddress: String = "127.0.0.1",
    val isScanning: Boolean = false,
    val lastUpdatedMs: Long = 0L,
)

/**
 * Discovers active local Android 11+ Wireless Debugging mDNS services:
 * - `_adb-tls-pairing._tcp` (first-time pairing dialog in Developer Options)
 * - `_adb-tls-connect._tcp` (active ADB TLS daemon port for silent 1-click activation)
 */
class AdbMdnsDiscovery(context: Context) {

    private val nsdManager = context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val callbackExecutor = Executors.newSingleThreadExecutor()

    private val _discovered = MutableStateFlow(AdbDiscoveredPorts())
    val discovered: StateFlow<AdbDiscoveredPorts> = _discovered.asStateFlow()

    private var pairingListener: NsdManager.DiscoveryListener? = null
    private var connectListener: NsdManager.DiscoveryListener? = null
    private val activeServiceCallbacks = mutableListOf<Any>()

    @Synchronized
    fun startDiscovery() {
        val mgr = nsdManager ?: return
        if (_discovered.value.isScanning) return

        _discovered.update { it.copy(isScanning = true) }

        val pListener = createDiscoveryListener(SERVICE_PAIRING)
        val cListener = createDiscoveryListener(SERVICE_CONNECT)
        pairingListener = pListener
        connectListener = cListener

        runCatching { mgr.discoverServices(SERVICE_PAIRING, NsdManager.PROTOCOL_DNS_SD, pListener) }
        runCatching { mgr.discoverServices(SERVICE_CONNECT, NsdManager.PROTOCOL_DNS_SD, cListener) }
    }

    @Synchronized
    fun stopDiscovery() {
        val mgr = nsdManager ?: return
        pairingListener?.let { runCatching { mgr.stopServiceDiscovery(it) } }
        connectListener?.let { runCatching { mgr.stopServiceDiscovery(it) } }
        pairingListener = null
        connectListener = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            activeServiceCallbacks.forEach { cb ->
                runCatching { mgr.unregisterServiceInfoCallback(cb as NsdManager.ServiceInfoCallback) }
            }
        }
        activeServiceCallbacks.clear()
        _discovered.update { it.copy(isScanning = false) }
    }

    /**
     * One-shot fast lookup for the active `_adb-tls-connect._tcp` port on `127.0.0.1`.
     */
    suspend fun discoverConnectPort(timeoutMs: Long = 3500L): Int? {
        _discovered.value.connectPort?.let { port ->
            if (port in 1..65535) return port
        }
        val mgr = nsdManager ?: return null
        val deferred = CompletableDeferred<Int?>()

        val tempListener = object : NsdManager.DiscoveryListener {
            override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) {
                deferred.complete(null)
            }

            override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) = Unit
            override fun onDiscoveryStarted(serviceType: String?) = Unit
            override fun onDiscoveryStopped(serviceType: String?) = Unit

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                resolveServicePort(mgr, serviceInfo) { port, host ->
                    if (port in 1..65535) {
                        _discovered.update {
                            it.copy(
                                connectPort = port,
                                hostAddress = host ?: "127.0.0.1",
                                lastUpdatedMs = System.currentTimeMillis(),
                            )
                        }
                        deferred.complete(port)
                    }
                }
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit
        }

        val started = runCatching {
            mgr.discoverServices(SERVICE_CONNECT, NsdManager.PROTOCOL_DNS_SD, tempListener)
            true
        }.getOrDefault(false)
        if (!started) return null

        return try {
            withTimeoutOrNull(timeoutMs) { deferred.await() }
        } finally {
            runCatching { mgr.stopServiceDiscovery(tempListener) }
        }
    }

    private fun createDiscoveryListener(serviceType: String): NsdManager.DiscoveryListener =
        object : NsdManager.DiscoveryListener {
            override fun onStartDiscoveryFailed(type: String?, errorCode: Int) = Unit
            override fun onStopDiscoveryFailed(type: String?, errorCode: Int) = Unit
            override fun onDiscoveryStarted(type: String?) = Unit
            override fun onDiscoveryStopped(type: String?) = Unit

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                val mgr = nsdManager ?: return
                resolveServicePort(mgr, serviceInfo) { port, host ->
                    if (port in 1..65535) {
                        _discovered.update { state ->
                            if (serviceType == SERVICE_PAIRING) {
                                state.copy(
                                    pairingPort = port,
                                    hostAddress = host ?: state.hostAddress,
                                    lastUpdatedMs = System.currentTimeMillis(),
                                )
                            } else {
                                state.copy(
                                    connectPort = port,
                                    hostAddress = host ?: state.hostAddress,
                                    lastUpdatedMs = System.currentTimeMillis(),
                                )
                            }
                        }
                    }
                }
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                _discovered.update { state ->
                    if (serviceType == SERVICE_PAIRING) {
                        state.copy(pairingPort = null, lastUpdatedMs = System.currentTimeMillis())
                    } else {
                        state.copy(connectPort = null, lastUpdatedMs = System.currentTimeMillis())
                    }
                }
            }
        }

    private fun resolveServicePort(
        mgr: NsdManager,
        serviceInfo: NsdServiceInfo,
        onResolved: (port: Int, host: String?) -> Unit,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val cb = object : NsdManager.ServiceInfoCallback {
                override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) = Unit
                override fun onServiceUpdated(updated: NsdServiceInfo) {
                    val host = updated.hostAddresses.firstOrNull { it is Inet4Address }?.hostAddress
                        ?: updated.hostAddresses.firstOrNull()?.hostAddress
                    onResolved(updated.port, host)
                }

                override fun onServiceLost() = Unit
                override fun onServiceInfoCallbackUnregistered() = Unit
            }
            activeServiceCallbacks.add(cb)
            runCatching { mgr.registerServiceInfoCallback(serviceInfo, callbackExecutor, cb) }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                mgr.resolveService(
                    serviceInfo,
                    object : NsdManager.ResolveListener {
                        override fun onResolveFailed(info: NsdServiceInfo?, errorCode: Int) = Unit
                        override fun onServiceResolved(resolved: NsdServiceInfo) {
                            onResolved(resolved.port, resolved.host?.hostAddress)
                        }
                    },
                )
            }
        }
    }

    companion object {
        const val SERVICE_PAIRING = "_adb-tls-pairing._tcp."
        const val SERVICE_CONNECT = "_adb-tls-connect._tcp."
    }
}
