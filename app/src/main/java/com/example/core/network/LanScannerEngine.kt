package com.example.core.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

enum class ScannableServicePort(val port: Int, val label: String, val suggestedOs: String) {
    RDP(3389, "RDP", "WINDOWS"),
    SSH(22, "SSH", "LINUX_XRDP"),
    SMB(445, "SMB", "WINDOWS"),
    VNC(5900, "VNC", "LINUX_XRDP"),
}

data class DiscoveredLanHost(
    val ip: String,
    val hostname: String,
    val openPorts: List<Int>,
    val bestRttMs: Int,
    val suggestedOsKind: String,
    val discoveredAt: Long = System.currentTimeMillis(),
) {
    val primaryPort: Int
        get() = when {
            3389 in openPorts -> 3389
            22 in openPorts -> 22
            5900 in openPorts -> 5900
            else -> openPorts.firstOrNull() ?: 3389
        }
}

data class PingSample(
    val timestampMs: Long,
    val rttMs: Int,
    val reachable: Boolean,
)

data class LivePingState(
    val isRunning: Boolean = false,
    val targetHost: String = "",
    val targetPort: Int = 3389,
    val samples: List<PingSample> = emptyList(),
    val currentRttMs: Int = 0,
    val minRttMs: Int = 0,
    val maxRttMs: Int = 0,
    val avgRttMs: Int = 0,
    val jitterMs: Int = 0,
    val lossPercent: Float = 0f,
    val sentCount: Int = 0,
    val failedCount: Int = 0,
)

data class LanScannerState(
    val isScanning: Boolean = false,
    val subnetPrefix: String = "192.168.1",
    val localIp: String = "",
    val scannedHosts: Int = 0,
    val totalHosts: Int = 254,
    val selectedPorts: Set<Int> = setOf(3389, 22, 445),
    val hosts: List<DiscoveredLanHost> = emptyList(),
    val statusMessage: String = "Listo para escanear la red local",
    val lastScanDurationMs: Long = 0L,
) {
    val progress: Float
        get() = if (totalHosts <= 0) 0f else (scannedHosts.toFloat() / totalHosts).coerceIn(0f, 1f)
}

/**
 * Escáner LAN real paralelo (TCP socket sweep con límite de concurrencia)
 * y Monitor Ping continuo en vivo con estadísticas de RTT, jitter y pérdida.
 */
class LanScannerEngine(private val scope: CoroutineScope) {

    private val _scannerState = MutableStateFlow(LanScannerState())
    val scannerState: StateFlow<LanScannerState> = _scannerState.asStateFlow()

    private val _pingState = MutableStateFlow(LivePingState())
    val pingState: StateFlow<LivePingState> = _pingState.asStateFlow()

    private var scanJob: Job? = null
    private var pingJob: Job? = null

    init {
        refreshLocalSubnet()
    }

    fun refreshLocalSubnet() {
        val detectedIp = detectLocalIpv4Address()
        val prefix = detectedIp?.substringBeforeLast('.') ?: "192.168.1"
        _scannerState.update {
            it.copy(
                localIp = detectedIp.orEmpty(),
                subnetPrefix = prefix,
            )
        }
    }

    fun updateSubnetPrefix(prefix: String) {
        val sanitized = prefix.trim().trimEnd('.')
        _scannerState.update { it.copy(subnetPrefix = sanitized) }
    }

    fun togglePort(port: Int) {
        _scannerState.update { cur ->
            val next = cur.selectedPorts.toMutableSet()
            if (port in next && next.size > 1) {
                next.remove(port)
            } else {
                next.add(port)
            }
            cur.copy(selectedPorts = next)
        }
    }

    fun startSubnetScan() {
        val snapshot = _scannerState.value
        val prefix = snapshot.subnetPrefix.trim().trimEnd('.')
        val parts = prefix.split('.')
        if (parts.size != 3 || parts.any { it.toIntOrNull() !in 0..255 }) {
            _scannerState.update {
                it.copy(statusMessage = "Prefijo inválido. Usa formato como 192.168.1 o 10.0.0")
            }
            return
        }

        val ports = snapshot.selectedPorts.toList().sorted()
        if (ports.isEmpty()) return

        scanJob?.cancel()
        val startedAt = System.currentTimeMillis()
        val scannedCounter = AtomicInteger(0)

        _scannerState.update {
            it.copy(
                isScanning = true,
                scannedHosts = 0,
                totalHosts = 254,
                hosts = emptyList(),
                statusMessage = "Escaneando $prefix.1–254 en puertos ${ports.joinToString(", ")}...",
            )
        }

        scanJob = scope.launch(Dispatchers.IO) {
            val semaphore = Semaphore(28)
            val discovered = mutableListOf<DiscoveredLanHost>()

            val jobs = (1..254).map { hostOctet ->
                async {
                    semaphore.withPermit {
                        if (!isActive) return@withPermit
                        val ip = "$prefix.$hostOctet"
                        val open = mutableListOf<Int>()
                        var bestRtt = Int.MAX_VALUE

                        for (port in ports) {
                            val rtt = probePortMs(ip, port, PORT_TIMEOUT_MS)
                            if (rtt != null) {
                                open.add(port)
                                if (rtt < bestRtt) bestRtt = rtt
                            }
                        }

                        if (open.isNotEmpty()) {
                            val resolved = resolveHostName(ip)
                            val osGuess = when {
                                3389 in open || 445 in open -> "WINDOWS"
                                22 in open || 5900 in open -> "LINUX_XRDP"
                                else -> "WINDOWS"
                            }
                            val entry = DiscoveredLanHost(
                                ip = ip,
                                hostname = resolved,
                                openPorts = open.sorted(),
                                bestRttMs = if (bestRtt == Int.MAX_VALUE) 1 else bestRtt,
                                suggestedOsKind = osGuess,
                            )
                            synchronized(discovered) {
                                discovered.add(entry)
                                val sortedSnapshot = discovered.sortedBy { it.bestRttMs }
                                _scannerState.update { it.copy(hosts = sortedSnapshot) }
                            }
                        }

                        val done = scannedCounter.incrementAndGet()
                        if (done % 4 == 0 || done == 254) {
                            _scannerState.update { it.copy(scannedHosts = done) }
                        }
                    }
                }
            }

            jobs.awaitAll()
            val elapsed = System.currentTimeMillis() - startedAt
            _scannerState.update {
                it.copy(
                    isScanning = false,
                    scannedHosts = 254,
                    lastScanDurationMs = elapsed,
                    statusMessage = if (it.hosts.isEmpty()) {
                        "Escaneo finalizado (${elapsed / 1000.0}s) · Sin puertos abiertos detectados"
                    } else {
                        "${it.hosts.size} equipo${if (it.hosts.size == 1) "" else "s"} encontrado${if (it.hosts.size == 1) "" else "s"} en ${elapsed / 1000.0}s"
                    },
                )
            }
        }
    }

    fun stopScan() {
        scanJob?.cancel()
        scanJob = null
        _scannerState.update {
            it.copy(
                isScanning = false,
                statusMessage = "Escaneo detenido (${it.hosts.size} hallazgos)",
            )
        }
    }

    fun startPingMonitor(host: String, port: Int) {
        val cleanHost = host.trim()
        if (cleanHost.isEmpty()) return
        val cleanPort = port.coerceIn(1, 65535)

        pingJob?.cancel()
        _pingState.value = LivePingState(
            isRunning = true,
            targetHost = cleanHost,
            targetPort = cleanPort,
        )

        pingJob = scope.launch(Dispatchers.IO) {
            var prevRtt: Int? = null
            var minRtt = Int.MAX_VALUE
            var maxRtt = 0
            var rttSum = 0L
            var okCount = 0
            var failCount = 0

            while (isActive) {
                val rtt = probePortMs(cleanHost, cleanPort, PING_TIMEOUT_MS)
                val now = System.currentTimeMillis()
                val reachable = rtt != null
                val actualRtt = rtt ?: 0

                if (reachable) {
                    okCount++
                    rttSum += actualRtt
                    if (actualRtt < minRtt) minRtt = actualRtt
                    if (actualRtt > maxRtt) maxRtt = actualRtt
                } else {
                    failCount++
                }

                val jitter = if (reachable && prevRtt != null) abs(actualRtt - prevRtt!!) else 0
                if (reachable) prevRtt = actualRtt

                val total = okCount + failCount
                val loss = if (total == 0) 0f else (failCount * 100f) / total
                val avg = if (okCount == 0) 0 else (rttSum / okCount).toInt()

                _pingState.update { cur ->
                    val nextSamples = (cur.samples + PingSample(now, actualRtt, reachable))
                        .takeLast(MAX_PING_HISTORY)
                    cur.copy(
                        isRunning = true,
                        samples = nextSamples,
                        currentRttMs = actualRtt,
                        minRttMs = if (minRtt == Int.MAX_VALUE) 0 else minRtt,
                        maxRttMs = maxRtt,
                        avgRttMs = avg,
                        jitterMs = jitter,
                        lossPercent = loss,
                        sentCount = total,
                        failedCount = failCount,
                    )
                }
                delay(PING_INTERVAL_MS)
            }
        }
    }

    fun stopPingMonitor() {
        pingJob?.cancel()
        pingJob = null
        _pingState.update { it.copy(isRunning = false) }
    }

    fun release() {
        scanJob?.cancel()
        pingJob?.cancel()
    }

    private suspend fun probePortMs(host: String, port: Int, timeoutMs: Int): Int? =
        withContext(Dispatchers.IO) {
            val startNs = System.nanoTime()
            val ok = runCatching {
                Socket().use { s ->
                    s.connect(InetSocketAddress(host, port), timeoutMs)
                }
                true
            }.getOrDefault(false)
            if (ok) {
                ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
            } else {
                null
            }
        }

    private fun resolveHostName(ip: String): String {
        return runCatching {
            val addr = InetAddress.getByName(ip)
            val name = addr.canonicalHostName
            if (name.isNullOrBlank() || name == ip) "Equipo $ip" else name
        }.getOrDefault("Equipo $ip")
    }

    private fun detectLocalIpv4Address(): String? {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching null
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        return@runCatching addr.hostAddress
                    }
                }
            }
            null
        }.getOrNull()
    }

    companion object {
        private const val PORT_TIMEOUT_MS = 320
        private const val PING_TIMEOUT_MS = 950
        private const val PING_INTERVAL_MS = 1_000L
        private const val MAX_PING_HISTORY = 40
    }
}
