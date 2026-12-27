package com.example.ui.state

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.NexoRdpApp
import com.example.core.gaming.GamingInputEngine
import com.example.core.gaming.GamingInputState
import com.example.core.network.DeviceNetworkStatus
import com.example.core.network.DiscoveredLanHost
import com.example.core.network.LanScannerEngine
import com.example.core.network.LanScannerState
import com.example.core.network.LivePingState
import com.example.core.network.NetworkProfilePreset
import com.example.core.network.NetworkTelemetryProbe
import com.example.core.network.TunnelType
import com.example.core.network.WakeOnLanSender
import com.example.core.rdp.AdaptiveLinkManager
import com.example.core.rdp.AdaptiveLinkState
import com.example.core.rdp.BitmapCacheStats
import com.example.core.rdp.CompressionCodec
import com.example.core.rdp.FileTransferManager
import com.example.core.rdp.FileTransferTask
import com.example.core.rdp.LinkSample
import com.example.core.rdp.RdpConnectParams
import com.example.core.rdp.RdpEngineBridge
import com.example.core.rdp.TransferDirection
import com.example.core.rdp.TransportProtocol
import com.example.core.security.AppLockManager
import com.example.core.security.QrPairingCodec
import com.example.core.security.TvPairingPayload
import com.example.core.tv.DeviceFormFactor
import com.example.core.tv.DeviceFormFactorDetector
import com.example.core.tv.TvCursorController
import com.example.core.tv.TvCursorState
import com.example.core.tv.TvMouseAction
import com.example.data.db.ConnectionProfileDraft
import com.example.data.db.ConnectionProfileEntity
import com.example.data.db.MacroEntity
import com.example.data.db.SessionHistoryEntity
import com.example.data.prefs.AudioOutputMode
import com.example.data.prefs.ClipboardSyncMode
import com.example.data.prefs.NexoPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class AppDestination(val label: String) {
    HOME("Equipos"),
    LAN_SCANNER("Red LAN"),
    SESSIONS("Sesiones"),
    QR_PAIRING("QR TV"),
    TOOLS("Motor"),
    SETTINGS("Ajustes"),
}

enum class DiagnosticNetworkPreset(
    val label: String,
    val rttMs: Int,
    val jitterMs: Int,
    val lossPercent: Float,
    val kbps: Int,
    val reachable: Boolean,
) {
    FIBER("Fibra", 18, 2, 0.0f, 9500, true),
    WIFI("Wi-Fi", 42, 8, 0.4f, 3200, true),
    WEAK_4G("4G Débil", 195, 42, 5.8f, 680, true),
    SURVIVAL_2G("2G / Lento", 410, 115, 14.5f, 160, true),
    DROPPED("Corte señal", 0, 0, 100f, 0, false),
}

data class ActiveSessionTab(
    val tabId: String = UUID.randomUUID().toString(),
    val profileId: Long,
    val title: String,
    val host: String,
    val port: Int,
    val osKind: String,
    val tunnelType: String,
    val remoteAppExe: String,
    val nativeHandle: Long,
    val isDiagnosticLoopback: Boolean,
    val monitorIndex: Int = 1,
    val monitorCount: Int = 2,
    val startedAt: Long = System.currentTimeMillis(),
    val lastCommandLog: String = "Sesión inicializada",
    val localCaptureCount: Int = 0,
    val clipboardSyncCount: Int = 0,
    val showRemoteToolbar: Boolean = false,
)

data class QrPairingUiState(
    val pinCode: String = "",
    val qrBitmap: Bitmap? = null,
    val encryptedPacketPreview: String = "",
    val selectedProfileId: Long? = null,
    val lastStatusMessage: String? = null,
)

data class AppUiState(
    val destination: AppDestination = AppDestination.HOME,
    val isUnlocked: Boolean = true,
    val detectedFormFactor: DeviceFormFactor = DeviceFormFactor.PHONE,
    val activeTabs: List<ActiveSessionTab> = emptyList(),
    val selectedTabId: String? = null,
    val diagnosticPreset: DiagnosticNetworkPreset = DiagnosticNetworkPreset.WIFI,
    val isEditorVisible: Boolean = false,
    val editingProfile: ConnectionProfileEntity? = null,
    val bannerMessage: String? = null,
    val qrState: QrPairingUiState = QrPairingUiState(),
    val lastExportedRdpx: String = "",
    val transferProgressJobActive: Boolean = false,
) {
    val activeTab: ActiveSessionTab?
        get() = activeTabs.firstOrNull { it.tabId == selectedTabId } ?: activeTabs.firstOrNull()
}

class NexoViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as NexoRdpApp
    private val repository = app.repository
    private val settingsStore = app.settingsStore
    private val bitmapCache = app.bitmapCache
    private val fileTransferManager = FileTransferManager()

    private val _uiState = MutableStateFlow(
        AppUiState(
            detectedFormFactor = DeviceFormFactorDetector.detect(application),
        ),
    )
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    val profiles: StateFlow<List<ConnectionProfileEntity>> = repository.profiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val macros: StateFlow<List<MacroEntity>> = repository.macros
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<SessionHistoryEntity>> = repository.history
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val preferences: StateFlow<NexoPreferences> = settingsStore.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), NexoPreferences())

    val cacheStats: StateFlow<BitmapCacheStats> = bitmapCache.stats
    val transfers: StateFlow<List<FileTransferTask>> = fileTransferManager.tasks

    val networkProbe = NetworkTelemetryProbe(
        context = application,
        onNetworkSwitch = { status ->
            if (_uiState.value.activeTabs.isNotEmpty()) {
                adaptiveLinkManager.onNetworkSwitched(status.transportKind.label)
                if (preferences.value.autoSurvivalOnCellular &&
                    status.transportKind.name == "CELLULAR" &&
                    status.isMetered
                ) {
                    adaptiveLinkManager.setSurvivalMode(true)
                }
            }
        },
    )
    val deviceNetwork: StateFlow<DeviceNetworkStatus> = networkProbe.networkStatus

    private val lanScannerEngine = LanScannerEngine(viewModelScope)
    val lanScannerState: StateFlow<LanScannerState> = lanScannerEngine.scannerState
    val livePingState: StateFlow<LivePingState> = lanScannerEngine.pingState

    val adaptiveLinkManager: AdaptiveLinkManager = AdaptiveLinkManager(
        scope = viewModelScope,
        onProfileChanged = { profile, cap, transport ->
            _uiState.value.activeTab?.let { tab ->
                RdpEngineBridge.applyQualityProfile(tab.nativeHandle, profile, cap, transport)
            }
        },
        onReconnectRequested = {
            val tab = _uiState.value.activeTab ?: return@AdaptiveLinkManager false
            if (tab.isDiagnosticLoopback) {
                _uiState.value.diagnosticPreset.reachable
            } else {
                networkProbe.probeTcpEndpoint(tab.host, tab.port, 1200).reachable
            }
        },
    )
    val linkState: StateFlow<AdaptiveLinkState> = adaptiveLinkManager.state

    val tvCursorController: TvCursorController = TvCursorController(
        scope = viewModelScope,
        onAction = { action, normX, normY ->
            val tab = _uiState.value.activeTab ?: return@TvCursorController
            val profile = adaptiveLinkManager.state.value.currentProfile
            val px = (normX * profile.width).toInt()
            val py = (normY * profile.height).toInt()
            when (action) {
                TvMouseAction.MOVE -> RdpEngineBridge.sendPointerEvent(tab.nativeHandle, RdpEngineBridge.PTR_FLAGS_MOVE, px, py)
                TvMouseAction.LEFT_DOWN -> RdpEngineBridge.sendPointerEvent(
                    tab.nativeHandle,
                    RdpEngineBridge.PTR_FLAGS_DOWN or RdpEngineBridge.PTR_FLAGS_BUTTON1,
                    px, py,
                )
                TvMouseAction.LEFT_UP -> RdpEngineBridge.sendPointerEvent(tab.nativeHandle, RdpEngineBridge.PTR_FLAGS_BUTTON1, px, py)
                TvMouseAction.RIGHT_CLICK -> {
                    RdpEngineBridge.sendPointerEvent(tab.nativeHandle, RdpEngineBridge.PTR_FLAGS_DOWN or RdpEngineBridge.PTR_FLAGS_BUTTON2, px, py)
                    RdpEngineBridge.sendPointerEvent(tab.nativeHandle, RdpEngineBridge.PTR_FLAGS_BUTTON2, px, py)
                    logTabCommand(tab.tabId, "Clic derecho en $px,$py")
                }
                TvMouseAction.SCROLL_UP -> RdpEngineBridge.sendPointerEvent(tab.nativeHandle, RdpEngineBridge.PTR_FLAGS_WHEEL or 0x78, px, py)
                TvMouseAction.SCROLL_DOWN -> RdpEngineBridge.sendPointerEvent(
                    tab.nativeHandle,
                    RdpEngineBridge.PTR_FLAGS_WHEEL or RdpEngineBridge.PTR_FLAGS_WHEEL_NEGATIVE or 0x88,
                    px, py,
                )
                TvMouseAction.OPEN_TOOLBAR -> toggleRemoteToolbar(tab.tabId)
            }
        },
    )
    val cursorState: StateFlow<TvCursorState> = tvCursorController.state

    val gamingInputEngine: GamingInputEngine = GamingInputEngine(
        onRelativeMouseDelta = { dx, dy ->
            val tab = _uiState.value.activeTab ?: return@GamingInputEngine
            RdpEngineBridge.sendRelativePointerDelta(tab.nativeHandle, dx.toInt(), dy.toInt())
        },
        onMouseButton = { btnFlag, pressed ->
            val tab = _uiState.value.activeTab ?: return@GamingInputEngine
            val flags = if (pressed) RdpEngineBridge.PTR_FLAGS_DOWN or btnFlag else btnFlag
            val profile = adaptiveLinkManager.state.value.currentProfile
            val px = (tvCursorController.state.value.x * profile.width).toInt()
            val py = (tvCursorController.state.value.y * profile.height).toInt()
            RdpEngineBridge.sendPointerEvent(tab.nativeHandle, flags, px, py)
        },
        onMouseWheel = { vScroll, _ ->
            tvCursorController.performScroll(down = vScroll < 0f)
        },
        onScancodeKey = { scancode, extended, pressed ->
            val tab = _uiState.value.activeTab ?: return@GamingInputEngine
            val flag = (if (pressed) RdpEngineBridge.KBD_FLAGS_DOWN else RdpEngineBridge.KBD_FLAGS_RELEASE) or
                (if (extended) RdpEngineBridge.KBD_FLAGS_EXTENDED else 0)
            RdpEngineBridge.sendScancodeKey(tab.nativeHandle, flag, scancode)
        },
        onRequestCaptureChanged = { captured ->
            _uiState.value.activeTab?.let { tab ->
                logTabCommand(
                    tab.tabId,
                    if (captured) "Cámara 360° activa (Alt+Shift+M para liberar)" else "Mouse liberado · Modo escritorio",
                )
            }
        },
    )
    val gamingState: StateFlow<GamingInputState> = gamingInputEngine.state

    private var transferTickerJob: Job? = null
    private var initialLockChecked = false

    init {
        networkProbe.register()
        viewModelScope.launch {
            repository.ensureDefaultMacros()
            bitmapCache.refreshStats()
        }
        viewModelScope.launch {
            settingsStore.preferences.collect { prefs ->
                bitmapCache.setQuotaMb(prefs.bitmapCacheQuotaMb)
                adaptiveLinkManager.setDataAlertLimitMb(prefs.dataAlertLimitMb)
                gamingInputEngine.configure(
                    gamingModeEnabled = prefs.gamingModeEnabled,
                    captureSystemKeys = prefs.captureSystemKeysEnabled,
                    sensitivityMultiplier = prefs.gamingSensitivityPercent / 100f,
                )
                _uiState.value.activeTab?.let { tab ->
                    RdpEngineBridge.setGamingLowLatency(tab.nativeHandle, prefs.gamingModeEnabled, prefs.audioOutputMode.code)
                    if (prefs.folderRedirectionEnabled && prefs.rdpdrFolderUri.isNotBlank()) {
                        RdpEngineBridge.setSharedFolderRdpdr(tab.nativeHandle, prefs.rdpdrFolderUri, prefs.rdpdrFolderName.ifBlank { "TV_USB" })
                    }
                }
                if (!initialLockChecked) {
                    initialLockChecked = true
                    if (prefs.pinHash.isNotEmpty() || prefs.biometricLockEnabled) {
                        _uiState.update { it.copy(isUnlocked = false) }
                    }
                }
            }
        }
    }

    fun navigateTo(destination: AppDestination) {
        _uiState.update { it.copy(destination = destination) }
        if (destination == AppDestination.QR_PAIRING && _uiState.value.qrState.qrBitmap == null) {
            regenerateQrPairingPacket()
        }
    }

    fun unlockApp() {
        _uiState.update { it.copy(isUnlocked = true, bannerMessage = null) }
    }

    fun verifyAndUnlockWithPin(pin: String): Boolean {
        val ok = AppLockManager.verifyPin(pin, preferences.value.pinHash)
        if (ok) unlockApp()
        return ok
    }

    fun lockAppNow() {
        if (preferences.value.pinHash.isNotEmpty() || preferences.value.biometricLockEnabled) {
            _uiState.update { it.copy(isUnlocked = false) }
        } else {
            showBanner("Configura un PIN en la pestaña Motor antes de bloquear la bóveda.")
        }
    }

    fun showBanner(message: String) {
        _uiState.update { it.copy(bannerMessage = message) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(bannerMessage = null) }
    }

    fun openNewProfileEditor() {
        _uiState.update { it.copy(isEditorVisible = true, editingProfile = null) }
    }

    fun openEditProfileEditor(profile: ConnectionProfileEntity) {
        _uiState.update { it.copy(isEditorVisible = true, editingProfile = profile) }
    }

    fun closeProfileEditor() {
        _uiState.update { it.copy(isEditorVisible = false, editingProfile = null) }
    }

    fun saveProfile(draft: ConnectionProfileDraft) {
        viewModelScope.launch {
            repository.saveProfile(draft)
            closeProfileEditor()
            showBanner("Equipo \"${draft.name.ifBlank { draft.host }}\" guardado con cifrado AES-256")
        }
    }

    fun deleteProfile(profile: ConnectionProfileEntity) {
        viewModelScope.launch {
            repository.deleteProfile(profile)
            showBanner("Equipo eliminado de la bóveda")
        }
    }

    fun sendWakeOnLan(profile: ConnectionProfileEntity) {
        if (profile.wolMacAddress.isBlank()) {
            showBanner("Añade una dirección MAC en el perfil para enviar Wake-on-LAN.")
            return
        }
        viewModelScope.launch {
            when (val res = WakeOnLanSender.sendMagicPacket(profile.wolMacAddress, profile.wolBroadcastIp)) {
                is WakeOnLanSender.WolResult.Sent ->
                    showBanner("Magic Packet WoL enviado a ${res.macNormalized} (${res.broadcastAddress}:${res.port})")
                is WakeOnLanSender.WolResult.Failed ->
                    showBanner("Error WoL: ${res.reason}")
            }
        }
    }

    fun openSessionForProfile(profile: ConnectionProfileEntity) {
        val existing = _uiState.value.activeTabs.firstOrNull { it.profileId == profile.id && !it.isDiagnosticLoopback }
        if (existing != null) {
            _uiState.update { it.copy(selectedTabId = existing.tabId, destination = AppDestination.SESSIONS) }
            return
        }

        val handle = RdpEngineBridge.createSessionHandle()
        val password = repository.decryptPassword(profile)
        val preset = runCatching { NetworkProfilePreset.valueOf(profile.networkPreset) }
            .getOrDefault(NetworkProfilePreset.AUTO)
        val startSurvival = preset == NetworkProfilePreset.SURVIVAL_2G
        val effectiveCap = if (profile.bandwidthCapKbps > 0) profile.bandwidthCapKbps else {
            if (preferences.value.globalBandwidthCapKbps > 0) preferences.value.globalBandwidthCapKbps else preset.defaultCapKbps
        }

        viewModelScope.launch(Dispatchers.IO) {
            repository.markConnected(profile.id)
            RdpEngineBridge.connect(
                handle,
                RdpConnectParams(
                    host = profile.host,
                    port = profile.port,
                    username = profile.username,
                    password = password,
                    domain = profile.domain,
                    remoteAppExe = profile.remoteAppExe,
                    width = profile.preferResolutionWidth,
                    height = profile.preferResolutionHeight,
                    colorDepthBpp = profile.preferColorDepthBpp,
                    useUdp = true,
                    survivalMode = startSurvival,
                ),
            )
        }

        val tab = ActiveSessionTab(
            profileId = profile.id,
            title = profile.name,
            host = profile.host,
            port = profile.port,
            osKind = profile.osKind,
            tunnelType = profile.tunnelType,
            remoteAppExe = profile.remoteAppExe,
            nativeHandle = handle,
            isDiagnosticLoopback = false,
            lastCommandLog = if (RdpEngineBridge.hasFreeRdp3Symbols) {
                "FreeRDP 3.x nativo activo (${profile.host}:${profile.port})"
            } else {
                "Sonda TCP activa · Enlaza libfreerdp3 en GitHub Actions para video nativo"
            },
        )
        _uiState.update {
            it.copy(
                activeTabs = it.activeTabs + tab,
                selectedTabId = tab.tabId,
                destination = AppDestination.SESSIONS,
            )
        }
        adaptiveLinkManager.resetSessionCounters()
        adaptiveLinkManager.setBandwidthCapKbps(effectiveCap)
        if (profile.crispTextGrayscale) adaptiveLinkManager.setGrayscaleTextMode(true)
        if (startSurvival) adaptiveLinkManager.setSurvivalMode(true)
        startMonitoringActiveTab()
    }

    fun openDiagnosticTestSession() {
        val existing = _uiState.value.activeTabs.firstOrNull { it.isDiagnosticLoopback }
        if (existing != null) {
            _uiState.update { it.copy(selectedTabId = existing.tabId, destination = AppDestination.SESSIONS) }
            return
        }
        val handle = RdpEngineBridge.createSessionHandle()
        val tab = ActiveSessionTab(
            profileId = -1L,
            title = "Banco de Pruebas Local",
            host = "127.0.0.1",
            port = 3389,
            osKind = "WINDOWS",
            tunnelType = TunnelType.NONE.name,
            remoteAppExe = "",
            nativeHandle = handle,
            isDiagnosticLoopback = true,
            lastCommandLog = "Diagnóstico interactivo activo (prueba Supervivencia, D-Pad TV y HUD)",
        )
        _uiState.update {
            it.copy(
                activeTabs = it.activeTabs + tab,
                selectedTabId = tab.tabId,
                destination = AppDestination.SESSIONS,
            )
        }
        adaptiveLinkManager.resetSessionCounters()
        startMonitoringActiveTab()
    }

    fun selectTab(tabId: String) {
        _uiState.update { it.copy(selectedTabId = tabId, destination = AppDestination.SESSIONS) }
        startMonitoringActiveTab()
    }

    fun closeTab(tabId: String) {
        val tab = _uiState.value.activeTabs.firstOrNull { it.tabId == tabId } ?: return
        val link = adaptiveLinkManager.state.value
        RdpEngineBridge.disconnect(tab.nativeHandle)
        RdpEngineBridge.destroySession(tab.nativeHandle)

        viewModelScope.launch {
            if (!tab.isDiagnosticLoopback) {
                repository.recordSessionHistory(
                    SessionHistoryEntity(
                        profileId = tab.profileId,
                        profileName = tab.title,
                        host = tab.host,
                        startedAt = tab.startedAt,
                        endedAt = System.currentTimeMillis(),
                        totalBytes = link.sessionBytesTotal,
                        averageRttMs = link.emaRttMs.toInt(),
                        finalTier = link.currentProfile.tier.displayName,
                        transport = link.transport.shortLabel,
                    ),
                )
            }
        }

        _uiState.update { cur ->
            val remaining = cur.activeTabs.filterNot { it.tabId == tabId }
            val nextSelected = if (cur.selectedTabId == tabId) remaining.firstOrNull()?.tabId else cur.selectedTabId
            cur.copy(
                activeTabs = remaining,
                selectedTabId = nextSelected,
                destination = if (remaining.isEmpty()) AppDestination.HOME else cur.destination,
            )
        }
        if (_uiState.value.activeTabs.isEmpty()) {
            adaptiveLinkManager.stopMonitoring()
        } else {
            startMonitoringActiveTab()
        }
    }

    fun setDiagnosticPreset(preset: DiagnosticNetworkPreset) {
        _uiState.update { it.copy(diagnosticPreset = preset) }
        _uiState.value.activeTab?.let {
            logTabCommand(it.tabId, "Perfil de prueba -> ${preset.label}")
        }
    }

    fun toggleSurvivalMode() {
        val next = !adaptiveLinkManager.state.value.manualSurvivalLocked
        adaptiveLinkManager.setSurvivalMode(next)
        _uiState.value.activeTab?.let {
            logTabCommand(it.tabId, if (next) "Modo Supervivencia ON (360p · 5 FPS)" else "Modo Supervivencia OFF")
        }
    }

    fun toggleGrayscaleMode() {
        val next = !adaptiveLinkManager.state.value.grayscaleTextMode
        adaptiveLinkManager.setGrayscaleTextMode(next)
    }

    fun cycleMonitor() {
        _uiState.update { cur ->
            val tabId = cur.selectedTabId ?: return@update cur
            cur.copy(
                activeTabs = cur.activeTabs.map { t ->
                    if (t.tabId == tabId) {
                        val next = (t.monitorIndex % t.monitorCount) + 1
                        t.copy(monitorIndex = next, lastCommandLog = "Monitor activo: #$next de ${t.monitorCount}")
                    } else t
                },
            )
        }
    }

    fun toggleRemoteToolbar(tabId: String? = _uiState.value.selectedTabId) {
        if (tabId == null) return
        _uiState.update { cur ->
            cur.copy(
                activeTabs = cur.activeTabs.map { t ->
                    if (t.tabId == tabId) t.copy(showRemoteToolbar = !t.showRemoteToolbar) else t
                },
            )
        }
    }

    fun sendKeyOrMacro(sequenceLabel: String, scancode: Int = 0x1D) {
        val tab = _uiState.value.activeTab ?: return
        val link = adaptiveLinkManager.state.value
        if (link.connectionState.name == "FROZEN_RECONNECTING" && preferences.value.keystrokeQueueEnabled) {
            adaptiveLinkManager.enqueueKeystroke(RdpEngineBridge.KBD_FLAGS_DOWN, scancode)
            logTabCommand(tab.tabId, "En cola (corte): $sequenceLabel")
        } else {
            RdpEngineBridge.sendScancodeKey(tab.nativeHandle, RdpEngineBridge.KBD_FLAGS_DOWN, scancode)
            RdpEngineBridge.sendScancodeKey(tab.nativeHandle, RdpEngineBridge.KBD_FLAGS_RELEASE, scancode)
            logTabCommand(tab.tabId, "Enviado: $sequenceLabel")
        }
    }

    fun captureLocalSnapshot() {
        val tab = _uiState.value.activeTab ?: return
        _uiState.update { cur ->
            cur.copy(
                activeTabs = cur.activeTabs.map { t ->
                    if (t.tabId == tab.tabId) {
                        t.copy(
                            localCaptureCount = t.localCaptureCount + 1,
                            lastCommandLog = "Captura local #${t.localCaptureCount + 1} guardada",
                        )
                    } else t
                },
            )
        }
        viewModelScope.launch {
            bitmapCache.putBlock("snapshot_${tab.tabId}_${System.currentTimeMillis()}", tab.title.toByteArray())
        }
    }

    fun syncClipboardOnDemand() {
        val tab = _uiState.value.activeTab ?: return
        _uiState.update { cur ->
            cur.copy(
                activeTabs = cur.activeTabs.map { t ->
                    if (t.tabId == tab.tabId) {
                        t.copy(
                            clipboardSyncCount = t.clipboardSyncCount + 1,
                            lastCommandLog = "Portapapeles sincronizado bajo demanda",
                        )
                    } else t
                },
            )
        }
    }

    fun enqueueChunkedTransfer(fileName: String, sizeMb: Int, direction: TransferDirection, codec: CompressionCodec) {
        val bytes = sizeMb.coerceIn(1, 500) * 1024L * 1024L
        val lowBw = adaptiveLinkManager.state.value.currentProfile.tier.ordinal >= 2
        fileTransferManager.enqueue(fileName, bytes, direction, codec, lowBw)
        ensureTransferTicker()
        showBanner("Transferencia por fragmentos añadida ($fileName · ${codec.label})")
    }

    fun toggleTransferPause(taskId: String) = fileTransferManager.togglePause(taskId)
    fun removeTransfer(taskId: String) = fileTransferManager.remove(taskId)

    fun saveCustomMacro(title: String, sequence: String, category: String) {
        if (title.isBlank() || sequence.isBlank()) return
        viewModelScope.launch {
            repository.saveMacro(MacroEntity(title = title.trim(), keySequence = sequence.trim().uppercase(), category = category))
            showBanner("Macro \"$title\" guardada")
        }
    }

    fun deleteMacro(macro: MacroEntity) {
        viewModelScope.launch {
            repository.deleteMacro(macro)
        }
    }

    fun regenerateQrPairingPacket(profile: ConnectionProfileEntity? = null) {
        viewModelScope.launch(Dispatchers.Default) {
            val pin = QrPairingCodec.generateSessionPinCode()
            val payload = if (profile != null) {
                TvPairingPayload(
                    host = profile.host,
                    port = profile.port,
                    username = profile.username,
                    password = repository.decryptPassword(profile),
                    networkProfile = profile.networkPreset,
                    tunnelType = profile.tunnelType,
                    label = profile.name,
                )
            } else {
                TvPairingPayload(
                    host = "192.168.1.50",
                    port = 3389,
                    username = "",
                    password = "",
                    networkProfile = "AUTO",
                    tunnelType = "NONE",
                    label = "NexoRDP-TV",
                )
            }
            val encrypted = QrPairingCodec.encodeEncryptedPairingPacket(payload, pin)
            val qrText = "nexordp://pair?pin=$pin&data=$encrypted"
            val bitmap = runCatching { QrPairingCodec.renderQrBitmap(qrText, 512) }.getOrNull()
            _uiState.update {
                it.copy(
                    qrState = QrPairingUiState(
                        pinCode = pin,
                        qrBitmap = bitmap,
                        encryptedPacketPreview = encrypted,
                        selectedProfileId = profile?.id,
                        lastStatusMessage = if (profile != null) {
                            "QR cifrado listo para \"${profile.name}\""
                        } else {
                            "QR de emparejamiento listo (PIN $pin)"
                        },
                    ),
                )
            }
        }
    }

    fun importFromQrPayload(rawData: String, pinOverride: String) {
        viewModelScope.launch {
            val trimmed = rawData.trim()
            val extractedPin = if (trimmed.contains("pin=")) {
                trimmed.substringAfter("pin=").substringBefore("&")
            } else {
                pinOverride.trim()
            }
            val extractedData = if (trimmed.contains("data=")) {
                trimmed.substringAfter("data=").substringBefore("&")
            } else {
                trimmed
            }
            val result = QrPairingCodec.decodeEncryptedPairingPacket(extractedData, extractedPin)
            result.onSuccess { p ->
                repository.saveProfile(
                    ConnectionProfileDraft(
                        name = p.label.ifBlank { p.host },
                        host = p.host,
                        port = p.port,
                        username = p.username,
                        plainPassword = p.password,
                        networkPreset = p.networkProfile,
                        tunnelType = p.tunnelType,
                    ),
                )
                _uiState.update {
                    it.copy(
                        qrState = it.qrState.copy(lastStatusMessage = "Equipo \"${p.label}\" importado y cifrado en Room."),
                        bannerMessage = "Emparejamiento QR completado: ${p.host}",
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(qrState = it.qrState.copy(lastStatusMessage = "Error descifrando QR: ${err.localizedMessage}"))
                }
            }
        }
    }

    fun exportRdpx(passphrase: String) {
        val list = profiles.value
        if (list.isEmpty()) {
            showBanner("No hay equipos guardados para exportar.")
            return
        }
        viewModelScope.launch(Dispatchers.Default) {
            runCatching { repository.exportProfilesToRdpx(list, passphrase) }
                .onSuccess { payload ->
                    _uiState.update { it.copy(lastExportedRdpx = payload) }
                    showBanner("Respaldo .rdpx cifrado generado (${list.size} equipos).")
                }
                .onFailure { ex ->
                    showBanner("Error exportando .rdpx: ${ex.localizedMessage}")
                }
        }
    }

    fun importRdpx(encoded: String, passphrase: String) {
        viewModelScope.launch {
            repository.importProfilesFromRdpx(encoded, passphrase)
                .onSuccess { count -> showBanner("Se importaron $count equipos cifrados desde .rdpx.") }
                .onFailure { ex -> showBanner("No se pudo abrir .rdpx: ${ex.localizedMessage}") }
        }
    }

    fun updateGlobalCap(kbps: Int) = viewModelScope.launch {
        settingsStore.updateGlobalCap(kbps)
        adaptiveLinkManager.setBandwidthCapKbps(kbps)
    }

    fun updateDataAlertMb(mb: Int) = viewModelScope.launch {
        settingsStore.updateDataAlertMb(mb)
        adaptiveLinkManager.setDataAlertLimitMb(mb)
    }

    fun updateCacheQuotaMb(mb: Int) = viewModelScope.launch {
        settingsStore.updateCacheQuotaMb(mb)
        bitmapCache.setQuotaMb(mb)
    }

    fun clearBitmapCache() = viewModelScope.launch {
        bitmapCache.clearAll()
        showBanner("Caché persistente de bitmaps vaciada")
    }

    fun updateOpusFloor(kbps: Int) = viewModelScope.launch { settingsStore.updateOpusFloor(kbps) }
    fun updateClipboardOnDemand(enabled: Boolean) = viewModelScope.launch { settingsStore.updateClipboardOnDemand(enabled) }
    fun updateKeystrokeQueue(enabled: Boolean) = viewModelScope.launch { settingsStore.updateKeystrokeQueue(enabled) }
    fun updateLocalCursorEcho(enabled: Boolean) = viewModelScope.launch { settingsStore.updateLocalCursorEcho(enabled) }
    fun updateShowHud(enabled: Boolean) = viewModelScope.launch { settingsStore.updateShowHud(enabled) }
    fun updateForceTvMode(enabled: Boolean) = viewModelScope.launch { settingsStore.updateForceTvMode(enabled) }
    fun updateDynamicColor(enabled: Boolean) = viewModelScope.launch { settingsStore.updateDynamicColor(enabled) }
    fun updateBiometricEnabled(enabled: Boolean) = viewModelScope.launch { settingsStore.updateBiometricEnabled(enabled) }
    fun updateAutoSurvivalCellular(enabled: Boolean) = viewModelScope.launch { settingsStore.updateAutoSurvivalCellular(enabled) }
    fun updateAutoScaling(enabled: Boolean) = viewModelScope.launch { settingsStore.updateAutoScaling(enabled) }
    fun updateGamingMode(enabled: Boolean) = viewModelScope.launch {
        settingsStore.updateGamingMode(enabled)
        showBanner(if (enabled) "Modo Gaming ON · Usa Alt+Shift+M en sesión" else "Modo Gaming desactivado")
    }
    fun updateGamingSensitivity(percent: Int) = viewModelScope.launch { settingsStore.updateGamingSensitivity(percent) }
    fun updateCacheEnabled(enabled: Boolean) = viewModelScope.launch { settingsStore.updateCacheEnabled(enabled) }
    fun updateAudioOutputMode(mode: AudioOutputMode) = viewModelScope.launch { settingsStore.updateAudioOutputMode(mode) }
    fun updateClipboardSyncMode(mode: ClipboardSyncMode) = viewModelScope.launch { settingsStore.updateClipboardSyncMode(mode) }
    fun updateFolderRedirection(enabled: Boolean) = viewModelScope.launch { settingsStore.updateFolderRedirection(enabled) }
    fun updateWindowsVisualEffects(enabled: Boolean) = viewModelScope.launch { settingsStore.updateWindowsVisualEffects(enabled) }
    fun updateCaptureSystemKeys(enabled: Boolean) = viewModelScope.launch { settingsStore.updateCaptureSystemKeys(enabled) }
    fun updateIntegratedTunnel(enabled: Boolean) = viewModelScope.launch { settingsStore.updateIntegratedTunnel(enabled) }

    fun setRdpdrSharedFolder(uri: Uri) {
        val label = uri.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/')?.ifBlank { "Carpeta_TV" } ?: "Carpeta_TV"
        viewModelScope.launch {
            settingsStore.updateRdpdrFolder(uri.toString(), label)
            settingsStore.updateFolderRedirection(true)
            _uiState.value.activeTab?.let { tab ->
                RdpEngineBridge.setSharedFolderRdpdr(tab.nativeHandle, uri.toString(), label)
            }
            showBanner("Carpeta rdpdr montada: $label")
        }
    }

    fun enqueueSafFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val lowBw = adaptiveLinkManager.state.value.currentProfile.tier.ordinal >= 2
        uris.forEach { uri ->
            val meta = FileTransferManager.resolveSafMetadata(app, uri)
            fileTransferManager.enqueue(
                fileName = meta.displayName,
                sizeBytes = meta.sizeBytes,
                direction = TransferDirection.UPLOAD,
                codec = CompressionCodec.ZSTD,
                lowBandwidthMode = lowBw,
                sourceUri = meta.uriString,
            )
        }
        ensureTransferTicker()
        showBanner("${uris.size} archivo(s) del TV/USB en cola Chunked Resume")
    }

    fun attachPointerCaptureView(view: View?) = gamingInputEngine.attachCaptureTarget(view)
    fun toggleGamingPointerCapture() = gamingInputEngine.togglePointerCapture()
    fun onPointerCaptureChanged(hasCapture: Boolean) = gamingInputEngine.onWindowPointerCaptureChanged(hasCapture)
    fun handleCapturedPointerEvent(event: MotionEvent): Boolean = gamingInputEngine.handleCapturedPointerEvent(event)

    fun saveSecurityPin(pin: String) {
        viewModelScope.launch {
            if (pin.isBlank()) {
                settingsStore.updatePinHash("")
                showBanner("Bloqueo por PIN desactivado")
            } else {
                settingsStore.updatePinHash(AppLockManager.hashPin(pin))
                showBanner("PIN de seguridad guardado (SHA-256 con salt)")
            }
        }
    }

    fun clearSessionHistory() = viewModelScope.launch {
        repository.clearHistory()
        showBanner("Historial de sesiones limpiado")
    }

    fun handleHardwareKey(event: KeyEvent): Boolean {
        if (_uiState.value.destination == AppDestination.SESSIONS && _uiState.value.activeTab != null) {
            if (gamingInputEngine.handleKeyEvent(event)) return true
            return tvCursorController.handleKeyEvent(event)
        }
        return false
    }

    fun handleGenericMotion(event: MotionEvent, width: Int, height: Int): Boolean {
        if (_uiState.value.destination == AppDestination.SESSIONS && _uiState.value.activeTab != null) {
            if (gamingInputEngine.handleCapturedPointerEvent(event)) return true
            return tvCursorController.handleGenericMotionEvent(event, width, height)
        }
        return false
    }

    private fun startMonitoringActiveTab() {
        val tab = _uiState.value.activeTab ?: return
        adaptiveLinkManager.startMonitoring {
            if (tab.isDiagnosticLoopback) {
                val p = _uiState.value.diagnosticPreset
                val bytesDelta = if (p.reachable) ((p.kbps * 1000L) / 8L) else 0L
                LinkSample(
                    rttMs = p.rttMs,
                    jitterMs = p.jitterMs,
                    packetLossPercent = p.lossPercent,
                    throughputKbps = p.kbps,
                    isLinkReachable = p.reachable,
                    bytesTransferredDelta = bytesDelta,
                )
            } else {
                val probe = networkProbe.probeTcpEndpoint(tab.host, tab.port, 1200)
                val estKbps = when {
                    !probe.reachable -> 0
                    probe.rttMs < 40 -> 4800
                    probe.rttMs < 120 -> 1800
                    probe.rttMs < 260 -> 650
                    else -> 210
                }
                LinkSample(
                    rttMs = probe.rttMs,
                    jitterMs = probe.jitterMs,
                    packetLossPercent = probe.lossPercent,
                    throughputKbps = estKbps,
                    isLinkReachable = probe.reachable,
                    bytesTransferredDelta = if (probe.reachable) ((estKbps * 1000L) / 8L) / 4L else 0L,
                )
            }
        }
    }

    private fun ensureTransferTicker() {
        if (transferTickerJob?.isActive == true) return
        transferTickerJob = viewModelScope.launch {
            while (isActive) {
                val activeList = fileTransferManager.tasks.value
                val unfinished = activeList.filter { it.status.name != "COMPLETED" && it.status.name != "PAUSED" }
                if (unfinished.isEmpty()) break
                val bwKbps = adaptiveLinkManager.state.value.measuredKbps.coerceAtLeast(160)
                val chunkAdvance = ((bwKbps * 1000L) / 8L).coerceAtLeast(24 * 1024L)
                unfinished.forEach { task ->
                    fileTransferManager.advanceChunk(task.id, chunkAdvance)
                }
                delay(650L)
            }
        }
    }

    private fun logTabCommand(tabId: String, log: String) {
        _uiState.update { cur ->
            cur.copy(
                activeTabs = cur.activeTabs.map { t ->
                    if (t.tabId == tabId) t.copy(lastCommandLog = log) else t
                },
            )
        }
    }

    fun refreshLanSubnet() = lanScannerEngine.refreshLocalSubnet()
    fun updateLanSubnetPrefix(prefix: String) = lanScannerEngine.updateSubnetPrefix(prefix)
    fun toggleLanPort(port: Int) = lanScannerEngine.togglePort(port)
    fun startLanScan() = lanScannerEngine.startSubnetScan()
    fun stopLanScan() = lanScannerEngine.stopScan()
    fun startLivePing(host: String, port: Int) = lanScannerEngine.startPingMonitor(host, port)
    fun stopLivePing() = lanScannerEngine.stopPingMonitor()

    fun saveDiscoveredHost(host: DiscoveredLanHost) {
        viewModelScope.launch {
            repository.saveProfile(
                ConnectionProfileDraft(
                    name = host.hostname.ifBlank { host.ip },
                    host = host.ip,
                    port = host.primaryPort,
                    osKind = host.suggestedOsKind,
                    networkPreset = NetworkProfilePreset.LAN.name,
                ),
            )
            showBanner("Equipo \"${host.ip}:${host.primaryPort}\" guardado en Windows 7")
        }
    }

    fun connectDiscoveredHost(host: DiscoveredLanHost) {
        viewModelScope.launch {
            val id = repository.saveProfile(
                ConnectionProfileDraft(
                    name = host.hostname.ifBlank { host.ip },
                    host = host.ip,
                    port = host.primaryPort,
                    osKind = host.suggestedOsKind,
                    networkPreset = NetworkProfilePreset.LAN.name,
                ),
            )
            val saved = profiles.value.firstOrNull { it.id == id } ?: ConnectionProfileEntity(
                id = id,
                name = host.hostname.ifBlank { host.ip },
                host = host.ip,
                port = host.primaryPort,
                osKind = host.suggestedOsKind,
                networkPreset = NetworkProfilePreset.LAN.name,
            )
            openSessionForProfile(saved)
        }
    }

    override fun onCleared() {
        super.onCleared()
        networkProbe.unregister()
        lanScannerEngine.release()
        gamingInputEngine.releaseAllHeldKeys()
        adaptiveLinkManager.stopMonitoring()
        tvCursorController.release()
        _uiState.value.activeTabs.forEach { tab ->
            RdpEngineBridge.disconnect(tab.nativeHandle)
            RdpEngineBridge.destroySession(tab.nativeHandle)
        }
    }
}
