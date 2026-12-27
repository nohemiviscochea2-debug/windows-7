package com.example.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.abs

enum class NetworkTransportKind(val label: String) {
    WIFI("Wi-Fi"),
    ETHERNET("Ethernet"),
    CELLULAR("Datos móviles"),
    VPN("VPN / Túnel"),
    OFFLINE("Sin conexión"),
}

data class DeviceNetworkStatus(
    val isOnline: Boolean = true,
    val transportKind: NetworkTransportKind = NetworkTransportKind.WIFI,
    val downstreamKbps: Int = 0,
    val upstreamKbps: Int = 0,
    val isMetered: Boolean = false,
)

/**
 * Monitor real de red Android (Wi-Fi <-> Datos móviles <-> VPN) y sonda TCP RTT/Jitter/Pérdida.
 */
class NetworkTelemetryProbe(
    context: Context,
    private val onNetworkSwitch: (DeviceNetworkStatus) -> Unit = {},
) {
    private val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val _networkStatus = MutableStateFlow(readCurrentStatus())
    val networkStatus: StateFlow<DeviceNetworkStatus> = _networkStatus.asStateFlow()

    private var lastTransport: NetworkTransportKind = _networkStatus.value.transportKind
    private var previousRttMs: Int? = null
    private var callbackRegistered = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = emitChange()
        override fun onLost(network: Network) = emitChange()
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = emitChange()
    }

    fun register() {
        if (callbackRegistered) return
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching {
            cm.registerNetworkCallback(request, networkCallback)
            callbackRegistered = true
        }
    }

    fun unregister() {
        if (!callbackRegistered) return
        runCatching {
            cm.unregisterNetworkCallback(networkCallback)
            callbackRegistered = false
        }
    }

    fun readCurrentStatus(): DeviceNetworkStatus {
        val active = cm.activeNetwork ?: return DeviceNetworkStatus(isOnline = false, transportKind = NetworkTransportKind.OFFLINE)
        val caps = cm.getNetworkCapabilities(active)
            ?: return DeviceNetworkStatus(isOnline = false, transportKind = NetworkTransportKind.OFFLINE)

        val kind = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> NetworkTransportKind.VPN
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkTransportKind.ETHERNET
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkTransportKind.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkTransportKind.CELLULAR
            else -> NetworkTransportKind.OFFLINE
        }

        return DeviceNetworkStatus(
            isOnline = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
            transportKind = kind,
            downstreamKbps = caps.linkDownstreamBandwidthKbps.coerceAtLeast(0),
            upstreamKbps = caps.linkUpstreamBandwidthKbps.coerceAtLeast(0),
            isMetered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
        )
    }

    data class TcpProbeResult(
        val reachable: Boolean,
        val rttMs: Int,
        val jitterMs: Int,
        val lossPercent: Float,
    )

    suspend fun probeTcpEndpoint(host: String, port: Int, timeoutMs: Int = 1500): TcpProbeResult =
        withContext(Dispatchers.IO) {
            if (host.isBlank()) {
                return@withContext TcpProbeResult(false, 0, 0, 100f)
            }
            val startNs = System.nanoTime()
            val ok = runCatching {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(host.trim(), port.coerceIn(1, 65535)), timeoutMs)
                }
                true
            }.getOrDefault(false)
            val rttMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
            val jitterMs = previousRttMs?.let { abs(rttMs - it) } ?: 0
            if (ok) previousRttMs = rttMs
            TcpProbeResult(
                reachable = ok,
                rttMs = if (ok) rttMs else 0,
                jitterMs = if (ok) jitterMs else 0,
                lossPercent = if (ok) 0f else 100f,
            )
        }

    private fun emitChange() {
        val current = readCurrentStatus()
        _networkStatus.value = current
        if (current.transportKind != lastTransport) {
            lastTransport = current.transportKind
            onNetworkSwitch(current)
        }
    }
}
