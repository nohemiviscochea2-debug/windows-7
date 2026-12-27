package com.example.core.rdp

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

enum class LinkTier(
    val displayName: String,
    val badge: String,
) {
    ULTRA_HD("Ultra HD", "LAN/Fibra"),
    BALANCED("Equilibrado", "Wi-Fi/4G"),
    SAVER("Ahorro Activo", "4G Débil"),
    SURVIVAL("Supervivencia", "2G/3G"),
}

enum class TransportProtocol(val shortLabel: String) {
    UDP_MULTITRANSPORT("UDP"),
    TCP_RELIABLE("TCP"),
}

enum class SessionConnectionState(val label: String) {
    CONNECTED("Conectado"),
    FROZEN_RECONNECTING("Frame congelado · Reconectando"),
    HANDSHAKING("Negociando TLS/NLA"),
    DISCONNECTED("Desconectado"),
}

data class QualityProfile(
    val tier: LinkTier,
    val width: Int,
    val height: Int,
    val fps: Int,
    val colorDepthBpp: Int,
    val opusBitrateKbps: Int,
    val disableVisualEffects: Boolean,
    val crispTextGrayscale: Boolean,
    val recommendedMaxKbps: Int,
) {
    val resolutionLabel: String get() = "${width}×${height}"

    companion object {
        fun forTier(tier: LinkTier, grayscaleOverride: Boolean = false): QualityProfile = when (tier) {
            LinkTier.ULTRA_HD -> QualityProfile(
                tier = tier,
                width = 1920,
                height = 1080,
                fps = 60,
                colorDepthBpp = 32,
                opusBitrateKbps = 96,
                disableVisualEffects = false,
                crispTextGrayscale = grayscaleOverride,
                recommendedMaxKbps = 8000,
            )
            LinkTier.BALANCED -> QualityProfile(
                tier = tier,
                width = 1280,
                height = 720,
                fps = 30,
                colorDepthBpp = 24,
                opusBitrateKbps = 32,
                disableVisualEffects = false,
                crispTextGrayscale = grayscaleOverride,
                recommendedMaxKbps = 1500,
            )
            LinkTier.SAVER -> QualityProfile(
                tier = tier,
                width = 960,
                height = 540,
                fps = 15,
                colorDepthBpp = 16,
                opusBitrateKbps = 16,
                disableVisualEffects = true,
                crispTextGrayscale = grayscaleOverride,
                recommendedMaxKbps = 650,
            )
            LinkTier.SURVIVAL -> QualityProfile(
                tier = tier,
                width = 640,
                height = 360,
                fps = 5,
                colorDepthBpp = 8,
                opusBitrateKbps = 8,
                disableVisualEffects = true,
                crispTextGrayscale = true,
                recommendedMaxKbps = 220,
            )
        }
    }
}

data class LinkSample(
    val rttMs: Int,
    val jitterMs: Int,
    val packetLossPercent: Float,
    val throughputKbps: Int,
    val isLinkReachable: Boolean,
    val bytesTransferredDelta: Long = 0L,
)

data class AdaptiveLinkState(
    val connectionState: SessionConnectionState = SessionConnectionState.CONNECTED,
    val currentProfile: QualityProfile = QualityProfile.forTier(LinkTier.BALANCED),
    val transport: TransportProtocol = TransportProtocol.UDP_MULTITRANSPORT,
    val manualSurvivalLocked: Boolean = false,
    val grayscaleTextMode: Boolean = false,
    val bandwidthCapKbps: Int = 0, // 0 = sin límite
    val dataAlertLimitMb: Int = 250,
    val rttMs: Int = 28,
    val emaRttMs: Double = 28.0,
    val jitterMs: Int = 4,
    val packetLossPercent: Float = 0.0f,
    val measuredKbps: Int = 0,
    val effectiveFps: Int = 30,
    val sessionBytesTotal: Long = 0L,
    val reconnectAttempt: Int = 0,
    val nextRetryDelayMs: Long = 0L,
    val queuedKeystrokes: Int = 0,
    val activeCodec: String = RdpEngineBridge.preferredHardwareCodec,
    val lastTransitionReason: String = "Inicio adaptativo equilibrado",
    val dataLimitExceeded: Boolean = false,
) {
    val sessionMbTotal: Float get() = sessionBytesTotal / (1024f * 1024f)
}

/**
 * Motor avanzado para conexiones lentas, alta latencia, jitter y microcortes.
 * Evalúa RTT, jitter, pérdida y ancho de banda cada segundo con histéresis para evitar oscilaciones.
 * Incluye:
 *  - Degradación inmediata y recuperación gradual.
 *  - Modo Supervivencia en 1 toque o automático.
 *  - Tope configurable de ancho de banda con cálculo de presupuesto por segundo.
 *  - Fallback automático UDP <-> TCP según pérdida y latencia.
 *  - Session Freeze + Exponential Backoff ante pérdida de señal.
 *  - Cola de teclas para microcortes (Input First).
 */
class AdaptiveLinkManager(
    private val scope: CoroutineScope,
    private val onProfileChanged: (QualityProfile, Int, TransportProtocol) -> Unit = { _, _, _ -> },
    private val onReconnectRequested: suspend () -> Boolean = { true },
) {
    private val _state = MutableStateFlow(AdaptiveLinkState())
    val state: StateFlow<AdaptiveLinkState> = _state.asStateFlow()

    private var monitorJob: Job? = null
    private var reconnectJob: Job? = null
    private var stableSecondsCount = 0
    private var degradedSecondsCount = 0
    private var lastGoodRttMs = 28.0

    // Cola FIFO de scancodes retenidos durante microcortes
    private val keystrokeQueue = ArrayDeque<Pair<Int, Int>>()

    // Presupuesto del bucket de ancho de banda (bytes/seg)
    private var bucketBytesAvailable = Long.MAX_VALUE

    fun startMonitoring(sampleProvider: suspend () -> LinkSample) {
        monitorJob?.cancel()
        monitorJob = scope.launch {
            while (isActive) {
                val sample = sampleProvider()
                processSample(sample)
                delay(MONITOR_INTERVAL_MS)
            }
        }
    }

    fun stopMonitoring() {
        monitorJob?.cancel()
        reconnectJob?.cancel()
        monitorJob = null
        reconnectJob = null
    }

    fun setSurvivalMode(enabled: Boolean) {
        _state.update { current ->
            val targetTier = if (enabled) LinkTier.SURVIVAL else LinkTier.BALANCED
            val nextProfile = QualityProfile.forTier(
                tier = targetTier,
                grayscaleOverride = if (enabled) true else current.grayscaleTextMode,
            )
            onProfileChanged(nextProfile, current.bandwidthCapKbps, current.transport)
            current.copy(
                manualSurvivalLocked = enabled,
                currentProfile = nextProfile,
                effectiveFps = nextProfile.fps,
                lastTransitionReason = if (enabled) {
                    "Modo Supervivencia activado manualmente (360p · 5 FPS · 8-bit · Opus 8 kbps)"
                } else {
                    "Modo Supervivencia desactivado · Recuperación adaptativa"
                },
            )
        }
        stableSecondsCount = 0
        degradedSecondsCount = 0
    }

    fun setGrayscaleTextMode(enabled: Boolean) {
        _state.update { current ->
            val updated = current.currentProfile.copy(crispTextGrayscale = enabled)
            onProfileChanged(updated, current.bandwidthCapKbps, current.transport)
            current.copy(
                grayscaleTextMode = enabled,
                currentProfile = updated,
                lastTransitionReason = if (enabled) {
                    "Texto Nítido / Escala de Grises activado"
                } else {
                    "Color estándar restaurado"
                },
            )
        }
    }

    fun setBandwidthCapKbps(capKbps: Int) {
        val sanitized = capKbps.coerceAtLeast(0)
        bucketBytesAvailable = if (sanitized == 0) Long.MAX_VALUE else (sanitized * 1000L) / 8L
        _state.update { current ->
            val nextTier = when {
                current.manualSurvivalLocked -> LinkTier.SURVIVAL
                sanitized in 1..300 -> LinkTier.SURVIVAL
                sanitized in 301..800 -> LinkTier.SAVER
                sanitized in 801..2500 -> LinkTier.BALANCED
                else -> current.currentProfile.tier
            }
            val nextProfile = QualityProfile.forTier(nextTier, current.grayscaleTextMode)
            onProfileChanged(nextProfile, sanitized, current.transport)
            current.copy(
                bandwidthCapKbps = sanitized,
                currentProfile = nextProfile,
                effectiveFps = min(current.effectiveFps, nextProfile.fps),
                lastTransitionReason = if (sanitized == 0) {
                    "Límite de ancho de banda eliminado"
                } else {
                    "Tope de ancho de banda fijado en $sanitized kbps"
                },
            )
        }
    }

    fun setDataAlertLimitMb(limitMb: Int) {
        _state.update {
            it.copy(
                dataAlertLimitMb = limitMb.coerceAtLeast(10),
                dataLimitExceeded = it.sessionMbTotal >= limitMb.coerceAtLeast(10),
            )
        }
    }

    fun setForceTransport(protocol: TransportProtocol) {
        _state.update { current ->
            onProfileChanged(current.currentProfile, current.bandwidthCapKbps, protocol)
            current.copy(
                transport = protocol,
                lastTransitionReason = "Transporte cambiado a ${protocol.shortLabel}",
            )
        }
    }

    fun onNetworkSwitched(newNetworkLabel: String) {
        _state.update { current ->
            current.copy(
                connectionState = SessionConnectionState.FROZEN_RECONNECTING,
                lastTransitionReason = "Cambio de red ($newNetworkLabel) · Congelando último frame",
            )
        }
        triggerAutoResume()
    }

    fun enqueueKeystroke(flags: Int, scancode: Int) {
        synchronized(keystrokeQueue) {
            if (keystrokeQueue.size < MAX_KEYSTROKE_QUEUE) {
                keystrokeQueue.addLast(flags to scancode)
            }
            _state.update { it.copy(queuedKeystrokes = keystrokeQueue.size) }
        }
    }

    fun drainQueuedKeystrokes(sender: (flags: Int, scancode: Int) -> Unit) {
        val batch = mutableListOf<Pair<Int, Int>>()
        synchronized(keystrokeQueue) {
            while (keystrokeQueue.isNotEmpty()) {
                batch.add(keystrokeQueue.removeFirst())
            }
            _state.update { it.copy(queuedKeystrokes = 0) }
        }
        batch.forEach { (flags, scancode) -> sender(flags, scancode) }
    }

    fun resetSessionCounters() {
        _state.update {
            it.copy(
                sessionBytesTotal = 0L,
                dataLimitExceeded = false,
                reconnectAttempt = 0,
            )
        }
    }

    fun processSample(sample: LinkSample) {
        val current = _state.value

        // Actualizar bytes consumidos con respeto al token bucket
        val deltaBytes = sample.bytesTransferredDelta.coerceAtLeast(0L)
        val newTotalBytes = current.sessionBytesTotal + deltaBytes
        val limitExceeded = (newTotalBytes / (1024f * 1024f)) >= current.dataAlertLimitMb

        // Si el enlace cayó, congelar frame y disparar auto-resume con exponential backoff
        if (!sample.isLinkReachable) {
            degradedSecondsCount++
            stableSecondsCount = 0
            if (current.connectionState != SessionConnectionState.FROZEN_RECONNECTING) {
                _state.update {
                    it.copy(
                        connectionState = SessionConnectionState.FROZEN_RECONNECTING,
                        packetLossPercent = 100f,
                        effectiveFps = 0,
                        measuredKbps = 0,
                        sessionBytesTotal = newTotalBytes,
                        dataLimitExceeded = limitExceeded,
                        lastTransitionReason = "Corte detectado · Último frame congelado",
                    )
                }
                triggerAutoResume()
            }
            return
        }

        // Exponential Moving Average (EMA) para suavizar picos momentáneos de RTT
        val emaRtt = if (current.emaRttMs <= 0.0) {
            sample.rttMs.toDouble()
        } else {
            (EMA_ALPHA * sample.rttMs) + ((1.0 - EMA_ALPHA) * current.emaRttMs)
        }
        lastGoodRttMs = emaRtt

        // Evaluación automática de transporte UDP <-> TCP
        val nextTransport = evaluateTransport(current.transport, emaRtt, sample.packetLossPercent)

        // Si está bloqueado en Supervivencia manual, solo actualizamos telemetría y transporte
        val (nextTier, reason) = if (current.manualSurvivalLocked) {
            LinkTier.SURVIVAL to current.lastTransitionReason
        } else {
            evaluateTierWithHysteresis(
                currentTier = current.currentProfile.tier,
                emaRttMs = emaRtt,
                jitterMs = sample.jitterMs,
                lossPercent = sample.packetLossPercent,
                bandwidthCapKbps = current.bandwidthCapKbps,
                fallbackReason = current.lastTransitionReason,
            )
        }

        val targetProfile = QualityProfile.forTier(
            tier = nextTier,
            grayscaleOverride = current.grayscaleTextMode || nextTier == LinkTier.SURVIVAL,
        )

        val effectiveThroughputKbps = if (current.bandwidthCapKbps > 0) {
            min(sample.throughputKbps, current.bandwidthCapKbps)
        } else {
            sample.throughputKbps
        }

        // Ajuste fino del FPS real según cap y pérdida
        val throttledFps = computeEffectiveFps(
            baseFps = targetProfile.fps,
            lossPercent = sample.packetLossPercent,
            throughputKbps = effectiveThroughputKbps,
            recommendedKbps = targetProfile.recommendedMaxKbps,
        )

        val profileChanged = targetProfile != current.currentProfile || nextTransport != current.transport
        if (profileChanged) {
            onProfileChanged(targetProfile, current.bandwidthCapKbps, nextTransport)
        }

        _state.update {
            it.copy(
                connectionState = SessionConnectionState.CONNECTED,
                currentProfile = targetProfile,
                transport = nextTransport,
                rttMs = sample.rttMs,
                emaRttMs = emaRtt,
                jitterMs = sample.jitterMs,
                packetLossPercent = sample.packetLossPercent,
                measuredKbps = effectiveThroughputKbps,
                effectiveFps = throttledFps,
                sessionBytesTotal = newTotalBytes,
                dataLimitExceeded = limitExceeded,
                reconnectAttempt = 0,
                nextRetryDelayMs = 0L,
                lastTransitionReason = reason,
            )
        }
    }

    private fun evaluateTransport(
        current: TransportProtocol,
        emaRttMs: Double,
        lossPercent: Float,
    ): TransportProtocol {
        return when {
            // Si la pérdida supera el 8% o hay latencia extrema sostenida, TCP evita corrupción visual
            current == TransportProtocol.UDP_MULTITRANSPORT && (lossPercent >= 8.0f || emaRttMs >= 380.0) ->
                TransportProtocol.TCP_RELIABLE
            // Con red limpia y RTT moderado, UDP Multi-Transport ofrece menor head-of-line blocking
            current == TransportProtocol.TCP_RELIABLE && lossPercent <= 1.5f && emaRttMs <= 140.0 ->
                TransportProtocol.UDP_MULTITRANSPORT
            else -> current
        }
    }

    private fun evaluateTierWithHysteresis(
        currentTier: LinkTier,
        emaRttMs: Double,
        jitterMs: Int,
        lossPercent: Float,
        bandwidthCapKbps: Int,
        fallbackReason: String,
    ): Pair<LinkTier, String> {
        val desiredRaw = when {
            (bandwidthCapKbps in 1..300) || lossPercent >= 12f || emaRttMs >= 350.0 || jitterMs >= 120 ->
                LinkTier.SURVIVAL
            (bandwidthCapKbps in 301..800) || lossPercent >= 5f || emaRttMs >= 180.0 || jitterMs >= 55 ->
                LinkTier.SAVER
            (bandwidthCapKbps in 801..2500) || lossPercent >= 1.5f || emaRttMs >= 75.0 || jitterMs >= 20 ->
                LinkTier.BALANCED
            else -> LinkTier.ULTRA_HD
        }

        // Degradación rápida (2 seg) para proteger interactividad; recuperación gradual (8 seg)
        return when {
            desiredRaw.ordinal > currentTier.ordinal -> {
                degradedSecondsCount++
                stableSecondsCount = 0
                if (degradedSecondsCount >= DEGRADE_HYSTERESIS_SECONDS) {
                    degradedSecondsCount = 0
                    desiredRaw to "Degradación automática -> ${desiredRaw.displayName} (RTT ${emaRttMs.toInt()} ms · Pérd. ${"%.1f".format(lossPercent)}%)"
                } else {
                    currentTier to fallbackReason
                }
            }
            desiredRaw.ordinal < currentTier.ordinal -> {
                stableSecondsCount++
                degradedSecondsCount = 0
                if (stableSecondsCount >= RECOVER_HYSTERESIS_SECONDS) {
                    stableSecondsCount = 0
                    val stepUp = LinkTier.entries[max(0, currentTier.ordinal - 1)]
                    stepUp to "Recuperación gradual -> ${stepUp.displayName} (enlace estable)"
                } else {
                    currentTier to fallbackReason
                }
            }
            else -> {
                degradedSecondsCount = 0
                stableSecondsCount = 0
                currentTier to fallbackReason
            }
        }
    }

    private fun computeEffectiveFps(
        baseFps: Int,
        lossPercent: Float,
        throughputKbps: Int,
        recommendedKbps: Int,
    ): Int {
        var fps = baseFps
        if (lossPercent >= 10f) fps = min(fps, 5)
        else if (lossPercent >= 4f) fps = min(fps, 15)
        if (throughputKbps > 0 && throughputKbps < recommendedKbps / 2) {
            fps = max(5, (fps * 0.6f).toInt())
        }
        return fps
    }

    private fun triggerAutoResume() {
        if (reconnectJob?.isActive == true) return
        reconnectJob = scope.launch {
            var attempt = 1
            while (isActive && attempt <= MAX_RECONNECT_ATTEMPTS) {
                val backoffMs = min(
                    MAX_BACKOFF_MS,
                    (BASE_BACKOFF_MS * 2.0.pow((attempt - 1).toDouble())).toLong(),
                )
                _state.update {
                    it.copy(
                        reconnectAttempt = attempt,
                        nextRetryDelayMs = backoffMs,
                        lastTransitionReason = "Reintento #$attempt en ${backoffMs / 1000.0}s (backoff exponencial)",
                    )
                }
                delay(backoffMs)
                val ok = runCatching { onReconnectRequested() }.getOrDefault(false)
                if (ok) {
                    _state.update {
                        it.copy(
                            connectionState = SessionConnectionState.CONNECTED,
                            reconnectAttempt = 0,
                            nextRetryDelayMs = 0L,
                            lastTransitionReason = "Sesión reanudada en el intento #$attempt",
                        )
                    }
                    break
                }
                attempt++
            }
        }
    }

    companion object {
        private const val MONITOR_INTERVAL_MS = 1_000L
        private const val EMA_ALPHA = 0.30
        private const val DEGRADE_HYSTERESIS_SECONDS = 2
        private const val RECOVER_HYSTERESIS_SECONDS = 8
        private const val BASE_BACKOFF_MS = 1_000L
        private const val MAX_BACKOFF_MS = 30_000L
        private const val MAX_RECONNECT_ATTEMPTS = 12
        private const val MAX_KEYSTROKE_QUEUE = 256
    }
}
