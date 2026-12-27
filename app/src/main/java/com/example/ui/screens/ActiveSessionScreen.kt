package com.example.ui.screens

import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.LinearScale
import androidx.compose.material.icons.rounded.Mouse
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.rdp.AdaptiveLinkState
import com.example.core.rdp.BitmapCacheStats
import com.example.core.rdp.CompressionCodec
import com.example.core.rdp.FileTransferTask
import com.example.core.rdp.RdpEngineBridge
import com.example.core.gaming.GamingInputState
import com.example.core.rdp.SessionConnectionState
import com.example.core.rdp.TransferDirection
import com.example.core.tv.TvCursorState
import com.example.data.db.MacroEntity
import com.example.ui.state.ActiveSessionTab
import com.example.ui.state.DiagnosticNetworkPreset
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.VioletAccent
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActiveSessionScreen(
    isTvMode: Boolean,
    tabs: List<ActiveSessionTab>,
    activeTab: ActiveSessionTab?,
    linkState: AdaptiveLinkState,
    cursorState: TvCursorState,
    gamingState: GamingInputState,
    cacheStats: BitmapCacheStats,
    macros: List<MacroEntity>,
    transfers: List<FileTransferTask>,
    rdpdrFolderName: String,
    showHud: Boolean,
    diagnosticPreset: DiagnosticNetworkPreset,
    onBackHome: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onToggleSurvival: () -> Unit,
    onToggleGrayscale: () -> Unit,
    onTogglePointerCapture: () -> Unit,
    onCycleMonitor: () -> Unit,
    onToggleToolbar: () -> Unit,
    onCaptureSnapshot: () -> Unit,
    onSyncClipboard: () -> Unit,
    onSendMacro: (label: String, scancode: Int) -> Unit,
    onCursorDragDelta: (dxNorm: Float, dyNorm: Float) -> Unit,
    onCursorTapAt: (normX: Float, normY: Float) -> Unit,
    onCursorRightClick: () -> Unit,
    onSelectDiagnosticPreset: (DiagnosticNetworkPreset) -> Unit,
    onPickSafFiles: () -> Unit,
    onPickRdpdrFolder: () -> Unit,
    onEnqueueTransfer: (fileName: String, sizeMb: Int, dir: TransferDirection, codec: CompressionCodec) -> Unit,
    onToggleTransferPause: (String) -> Unit,
    onRemoveTransfer: (String) -> Unit,
    onOpenAddConnection: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Mantener pantalla encendida durante sesiones remotas activas (clave en TV y escritorio)
    val view = LocalView.current
    DisposableEffect(Unit) {
        val prev = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = prev }
    }

    var showKeyboardDock by remember { mutableStateOf(false) }
    var showTransfersPanel by remember { mutableStateOf(false) }
    var showDpadVirtualPad by remember { mutableStateOf(isTvMode) }
    var hudOffsetX by remember { mutableFloatStateOf(16f) }
    var hudOffsetY by remember { mutableFloatStateOf(16f) }

    BackHandler {
        when {
            showTransfersPanel -> showTransfersPanel = false
            showKeyboardDock -> showKeyboardDock = false
            else -> onBackHome()
        }
    }

    if (activeTab == null) {
        EmptySessionFallback(onBackHome = onBackHome, onOpenAddConnection = onOpenAddConnection)
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
    ) {
        // Barra superior de pestañas multi-sesión
        SessionTabBar(
            tabs = tabs,
            selectedTabId = activeTab.tabId,
            onBackHome = onBackHome,
            onSelectTab = onSelectTab,
            onCloseTab = onCloseTab,
            onToggleToolbar = onToggleToolbar,
            onOpenAddConnection = onOpenAddConnection,
        )

        // Preset selector cuando se ejecuta el Banco de Pruebas Local
        if (activeTab.isDiagnosticLoopback) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SlateSurface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Simular enlace:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                DiagnosticNetworkPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = diagnosticPreset == preset,
                        onClick = { onSelectDiagnosticPreset(preset) },
                        label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
        }

        // Viewport principal del escritorio remoto con HUD movible y cursor local
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF060A12)),
        ) {
            val vpW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val vpH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

            // Superficie nativa ANativeWindow para FreeRDP 3.x cuando está enlazado
            if (RdpEngineBridge.hasFreeRdp3Symbols && !activeTab.isDiagnosticLoopback) {
                AndroidView(
                    factory = { ctx ->
                        SurfaceView(ctx).apply {
                            holder.addCallback(object : SurfaceHolder.Callback {
                                override fun surfaceCreated(holder: SurfaceHolder) {
                                    RdpEngineBridge.attachSurface(activeTab.nativeHandle, holder.surface)
                                }

                                override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                                    RdpEngineBridge.attachSurface(activeTab.nativeHandle, holder.surface)
                                }

                                override fun surfaceDestroyed(holder: SurfaceHolder) {
                                    RdpEngineBridge.attachSurface(activeTab.nativeHandle, null)
                                }
                            })
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Lienzo interactivo de escritorio / diagnóstico + cursor local instantáneo (Local Cursor Echo)
            RemoteDesktopCanvas(
                activeTab = activeTab,
                linkState = linkState,
                cursorState = cursorState,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(activeTab.tabId) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onCursorDragDelta(dragAmount.x / vpW, dragAmount.y / vpH)
                        }
                    }
                    .pointerInput(activeTab.tabId) {
                        detectTapGestures(
                            onTap = { pos ->
                                onCursorTapAt(pos.x / vpW, pos.y / vpH)
                            },
                            onLongPress = { onCursorRightClick() },
                        )
                    },
            )

            // HUD de Telemetría en Vivo (movible con el dedo/mouse)
            if (showHud) {
                TelemetryHudOverlay(
                    linkState = linkState,
                    cacheStats = cacheStats,
                    activeTab = activeTab,
                    modifier = Modifier
                        .offset { IntOffset(hudOffsetX.roundToInt(), hudOffsetY.roundToInt()) }
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                hudOffsetX = (hudOffsetX + dragAmount.x).coerceIn(0f, (vpW - 220f).coerceAtLeast(0f))
                                hudOffsetY = (hudOffsetY + dragAmount.y).coerceIn(0f, (vpH - 120f).coerceAtLeast(0f))
                            }
                        },
                )
            }

            // Banner de Frame Congelado + Exponential Backoff ante cortes
            if (linkState.connectionState == SessionConnectionState.FROZEN_RECONNECTING) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                        .border(1.5.dp, AmberWarn, MaterialTheme.shapes.large),
                    shape = MaterialTheme.shapes.large,
                    color = ObsidianBg.copy(alpha = 0.90f),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = AmberWarn, modifier = Modifier.size(30.dp))
                        Text("Último frame congelado", style = MaterialTheme.typography.titleLarge, color = AmberWarn)
                        Text(
                            text = "Intento #${linkState.reconnectAttempt} · Próximo reintento en ${linkState.nextRetryDelayMs / 1000.0}s",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (linkState.queuedKeystrokes > 0) {
                            Text(
                                text = "${linkState.queuedKeystrokes} teclas en cola segura",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanPrimary,
                            )
                        }
                    }
                }
            }

            // Alerta de límite de consumo MB
            if (linkState.dataLimitExceeded) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .border(1.dp, CrimsonAlert, RoundedCornerShape(12.dp)),
                    shape = RoundedCornerShape(12.dp),
                    color = CrimsonAlert.copy(alpha = 0.22f),
                ) {
                    Text(
                        text = "ALERTA: ${"%.1f".format(linkState.sessionMbTotal)} / ${linkState.dataAlertLimitMb} MB",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }

            // Panel flotante opcional de control rápido (Ctrl+Alt+Supr, Monitor, Captura, Portapapeles)
            androidx.compose.animation.AnimatedVisibility(
                visible = activeTab.showRemoteToolbar,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp),
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = SlateSurface.copy(alpha = 0.96f),
                    modifier = Modifier.border(1.dp, SlateBorder, MaterialTheme.shapes.large),
                ) {
                    FlowRow(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        QuickPillAction("Monitor ${activeTab.monitorIndex}/${activeTab.monitorCount}", Icons.Rounded.DesktopWindows, onCycleMonitor)
                        QuickPillAction("Captura", Icons.Rounded.CameraAlt, onCaptureSnapshot)
                        QuickPillAction("Portapapeles", Icons.Rounded.ContentPaste, onSyncClipboard)
                        QuickPillAction(
                            if (linkState.grayscaleTextMode) "Grises ON" else "Texto nítido",
                            Icons.Rounded.Contrast,
                            onToggleGrayscale,
                        )
                        QuickPillAction(
                            if (showDpadVirtualPad) "Ocultar Pad" else "Pad TV",
                            Icons.Rounded.Mouse,
                            { showDpadVirtualPad = !showDpadVirtualPad },
                        )
                    }
                }
            }

            // Touchpad / indicador virtual compacto si el usuario lo activa
            if (showDpadVirtualPad) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                        .border(1.dp, CyanPrimary.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                    shape = RoundedCornerShape(14.dp),
                    color = SlateSurface.copy(alpha = 0.88f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(onClick = { onCursorTapAt(cursorState.x, cursorState.y) }) {
                            Text("L", style = MaterialTheme.typography.labelMedium, color = CyanPrimary)
                        }
                        IconButton(onClick = onCursorRightClick) {
                            Text("R", style = MaterialTheme.typography.labelMedium, color = VioletAccent)
                        }
                        Text(
                            text = "${(cursorState.x * linkState.currentProfile.width).toInt()},${(cursorState.y * linkState.currentProfile.height).toInt()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 6.dp),
                        )
                    }
                }
            }
        }

        // Dock de teclado flotante y macros
        AnimatedVisibility(visible = showKeyboardDock) {
            KeyboardAndMacrosDock(
                macros = macros,
                onSendMacro = onSendMacro,
            )
        }

        // Panel de transferencia por fragmentos (Chunked Resume + SAF TV/USB + rdpdr)
        AnimatedVisibility(visible = showTransfersPanel) {
            ChunkedTransfersDock(
                transfers = transfers,
                rdpdrFolderName = rdpdrFolderName,
                onPickSafFiles = onPickSafFiles,
                onPickRdpdrFolder = onPickRdpdrFolder,
                onEnqueue = onEnqueueTransfer,
                onTogglePause = onToggleTransferPause,
                onRemove = onRemoveTransfer,
            )
        }

        // Indicador discreto de Modo Gaming (cámara 360° real / teclas sostenidas)
        if (gamingState.isGamingModeEnabled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xD9071A2F))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (gamingState.isPointerCaptured) {
                        "360° CAPTURADO · Alt+Shift+M liberar${if (gamingState.heldKeyLabels.isNotEmpty()) " · [${gamingState.heldKeyLabels}]" else ""}"
                    } else {
                        "GAMING LISTO · Alt+Shift+M capturar mouse"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (gamingState.isPointerCaptured) EmeraldLive else CyanPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = onTogglePointerCapture,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("session_gaming_capture_toggle"),
                ) {
                    Text(if (gamingState.isPointerCaptured) "Liberar" else "360°", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // Barra inferior de acciones de sesión
        SessionControlBar(
            survivalActive = linkState.manualSurvivalLocked,
            keyboardOpen = showKeyboardDock,
            transfersOpen = showTransfersPanel,
            onToggleSurvival = onToggleSurvival,
            onToggleKeyboard = {
                showKeyboardDock = !showKeyboardDock
                if (showKeyboardDock) showTransfersPanel = false
            },
            onToggleTransfers = {
                showTransfersPanel = !showTransfersPanel
                if (showTransfersPanel) showKeyboardDock = false
            },
            onToggleToolbar = onToggleToolbar,
            onCapture = onCaptureSnapshot,
        )
    }
}

@Composable
private fun SessionTabBar(
    tabs: List<ActiveSessionTab>,
    selectedTabId: String,
    onBackHome: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onToggleToolbar: () -> Unit,
    onOpenAddConnection: () -> Unit,
) {
    Surface(
        color = SlateSurface,
        tonalElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(onClick = onBackHome, modifier = Modifier.testTag("session_back_home")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver a equipos")
            }
            tabs.forEach { tab ->
                val selected = tab.tabId == selectedTabId
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) CyanPrimary.copy(alpha = 0.2f) else SlateSurfaceElevated,
                    modifier = Modifier
                        .border(
                            1.dp,
                            if (selected) CyanPrimary else SlateBorder,
                            RoundedCornerShape(10.dp),
                        )
                        .clickable { onSelectTab(tab.tabId) },
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = tab.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) CyanPrimary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        IconButton(onClick = { onCloseTab(tab.tabId) }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cerrar ${tab.title}", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            IconButton(onClick = onOpenAddConnection) {
                Icon(Icons.Rounded.Add, contentDescription = "Nueva conexión", tint = CyanPrimary)
            }
            IconButton(onClick = onToggleToolbar) {
                Icon(Icons.Rounded.Tune, contentDescription = "Herramientas remotas")
            }
        }
    }
}

@Composable
private fun RemoteDesktopCanvas(
    activeTab: ActiveSessionTab,
    linkState: AdaptiveLinkState,
    cursorState: TvCursorState,
    modifier: Modifier = Modifier,
) {
    val isGray = linkState.currentProfile.crispTextGrayscale
    val isSurvival = linkState.manualSurvivalLocked || linkState.currentProfile.tier.ordinal == 3
    val tintBg = when {
        isGray -> Color(0xFF141619)
        isSurvival -> Color(0xFF0E141C)
        else -> Color(0xFF0A1628)
    }
    val accent = when {
        isGray -> Color(0xFFD1D5DB)
        isSurvival -> AmberWarn
        else -> CyanPrimary
    }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Fondo de escritorio adaptativo (sin efectos pesados en Supervivencia)
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(tintBg, Color(0xFF070C14)),
                ),
            )

            // Rejilla sutil que refleja la escala de resolución activa
            val cols = when (linkState.currentProfile.height) {
                1080 -> 16
                720 -> 12
                540 -> 9
                else -> 6
            }
            val stepX = size.width / cols
            val gridColor = accent.copy(alpha = 0.08f)
            for (i in 0..cols) {
                drawLine(gridColor, Offset(i * stepX, 0f), Offset(i * stepX, size.height), strokeWidth = 1f)
            }
            val rows = (size.height / stepX).toInt()
            for (j in 0..rows) {
                drawLine(gridColor, Offset(0f, j * stepX), Offset(size.width, j * stepX), strokeWidth = 1f)
            }

            // Ventana remota de referencia / RemoteApp layout
            val winW = size.width * (if (activeTab.remoteAppExe.isNotBlank()) 0.88f else 0.62f)
            val winH = size.height * (if (activeTab.remoteAppExe.isNotBlank()) 0.78f else 0.50f)
            val winX = (size.width - winW) / 2f
            val winY = (size.height - winH) / 2f

            drawRoundRect(
                color = Color(0xFF101B2D).copy(alpha = 0.82f),
                topLeft = Offset(winX, winY),
                size = Size(winW, winH),
                cornerRadius = CornerRadius(18f, 18f),
            )
            drawRoundRect(
                color = accent.copy(alpha = 0.45f),
                topLeft = Offset(winX, winY),
                size = Size(winW, winH),
                cornerRadius = CornerRadius(18f, 18f),
                style = Stroke(width = 2.5f),
            )

            // Barra de título simulada de ventana / RemoteApp
            drawRoundRect(
                color = accent.copy(alpha = 0.16f),
                topLeft = Offset(winX + 2f, winY + 2f),
                size = Size(winW - 4f, 44f),
                cornerRadius = CornerRadius(16f, 16f),
            )

            // Cursor Local (Local Cursor Echo) — movimiento inmediato cero-lag
            val cx = cursorState.x * size.width
            val cy = cursorState.y * size.height
            if (cursorState.isVisible) {
                if (cursorState.isDragging) {
                    drawCircle(
                        color = AmberWarn.copy(alpha = 0.25f),
                        radius = 30f,
                        center = Offset(cx, cy),
                    )
                }
                val pointerPath = Path().apply {
                    moveTo(cx, cy)
                    lineTo(cx, cy + 32f)
                    lineTo(cx + 9f, cy + 24f)
                    lineTo(cx + 22f, cy + 24f)
                    close()
                }
                drawPath(pointerPath, color = Color.White)
                drawPath(pointerPath, color = Color.Black, style = Stroke(width = 2.5f))
                drawCircle(
                    color = accent.copy(alpha = 0.6f),
                    radius = 6f,
                    center = Offset(cx + 2f, cy + 2f),
                )
            }
        }

        // Texto central informativo en la ventana del viewport
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = if (activeTab.remoteAppExe.isNotBlank()) "RemoteApp: ${activeTab.remoteAppExe}" else "${activeTab.host}:${activeTab.port} · Monitor #${activeTab.monitorIndex}",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
            )
            Text(
                text = "${linkState.currentProfile.resolutionLabel} · ${linkState.effectiveFps} FPS · ${linkState.currentProfile.colorDepthBpp}-bit · Opus ${linkState.currentProfile.opusBitrateKbps} kbps",
                style = MaterialTheme.typography.labelMedium,
                color = accent,
            )
            Text(
                text = activeTab.lastCommandLog,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF94A3B8),
            )
            if (activeTab.isDiagnosticLoopback) {
                Text(
                    text = "Toca/arrastra o usa el D-Pad para mover el cursor local · Mantén pulsado para clic derecho",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF64748B),
                )
            }
        }
    }
}

@Composable
private fun TelemetryHudOverlay(
    linkState: AdaptiveLinkState,
    cacheStats: BitmapCacheStats,
    activeTab: ActiveSessionTab,
    modifier: Modifier = Modifier,
) {
    val tierColor = when {
        linkState.connectionState == SessionConnectionState.FROZEN_RECONNECTING -> CrimsonAlert
        linkState.currentProfile.tier.ordinal == 3 -> AmberWarn
        linkState.currentProfile.tier.ordinal == 2 -> Color(0xFFFBBF24)
        else -> EmeraldLive
    }

    Surface(
        modifier = modifier
            .border(
                width = 1.2.dp,
                brush = Brush.verticalGradient(listOf(tierColor.copy(alpha = 0.85f), tierColor.copy(alpha = 0.25f))),
                shape = RoundedCornerShape(16.dp),
            )
            .testTag("telemetry_hud"),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xCC061121),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(tierColor))
                Text(
                    text = "${linkState.currentProfile.tier.badge} · ${linkState.transport.shortLabel}",
                    style = MaterialTheme.typography.labelMedium,
                    color = tierColor,
                )
            }
            Text(
                text = "Ping ${linkState.rttMs}ms · Jitter ${linkState.jitterMs}ms · Pérd ${"%.1f".format(linkState.packetLossPercent)}%",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
            )
            Text(
                text = "${linkState.effectiveFps} FPS · ${linkState.measuredKbps} kbps · ${"%.2f".format(linkState.sessionMbTotal)} MB",
                style = MaterialTheme.typography.labelSmall,
                color = CyanPrimary,
            )
            Text(
                text = "Caché ${cacheStats.hitRatePercent}% · Capturas ${activeTab.localCaptureCount} · ${if (linkState.grayscaleTextMode) "GRAY" else "RGB"}",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF94A3B8),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeyboardAndMacrosDock(
    macros: List<MacroEntity>,
    onSendMacro: (label: String, scancode: Int) -> Unit,
) {
    Surface(
        color = SlateSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, SlateBorder),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("Teclas especiales y macros", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("ESC", "TAB", "CTRL", "ALT", "WIN", "SUPR", "F1", "F2", "F5", "F11", "F12").forEachIndexed { idx, key ->
                    OutlinedButton(
                        onClick = { onSendMacro(key, 0x01 + idx) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text(key, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                macros.take(6).forEach { macro ->
                    FilterChip(
                        selected = false,
                        onClick = { onSendMacro(macro.keySequence, 0x53) },
                        label = { Text(macro.title, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChunkedTransfersDock(
    transfers: List<FileTransferTask>,
    rdpdrFolderName: String,
    onPickSafFiles: () -> Unit,
    onPickRdpdrFolder: () -> Unit,
    onEnqueue: (String, Int, TransferDirection, CompressionCodec) -> Unit,
    onTogglePause: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    Surface(
        color = SlateSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, SlateBorder),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Transferencia TV ↔ PC", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (rdpdrFolderName.isNotBlank()) "rdpdr montada: $rdpdrFolderName" else "Carpeta rdpdr sin montar",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (rdpdrFolderName.isNotBlank()) EmeraldLive else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onPickSafFiles,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f).testTag("dock_pick_tv_files"),
                ) {
                    Text("Elegir TV/USB", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = onPickRdpdrFolder,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f).testTag("dock_mount_rdpdr"),
                ) {
                    Text("Montar rdpdr", style = MaterialTheme.typography.labelSmall)
                }
            }
            if (transfers.isEmpty()) {
                Text(
                    text = "Selecciona archivos reales del TV o pendrive USB para enviarlos por fragmentos LZ4/Zstd con CRC32.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                transfers.take(3).forEach { task ->
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${task.fileName} (${task.chunkIndex}/${task.totalChunks} chunks · ${task.codec.name})",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            IconButton(onClick = { onTogglePause(task.id) }) {
                                Icon(
                                    imageVector = if (task.status.name == "PAUSED") Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                    contentDescription = "Pausar/reanudar transferencia",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(onClick = { onRemove(task.id) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Quitar transferencia", modifier = Modifier.size(16.dp))
                            }
                        }
                        LinearProgressIndicator(
                            progress = { task.progress },
                            modifier = Modifier.fillMaxWidth().height(5.dp),
                            color = if (task.status.name == "COMPLETED") EmeraldLive else CyanPrimary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionControlBar(
    survivalActive: Boolean,
    keyboardOpen: Boolean,
    transfersOpen: Boolean,
    onToggleSurvival: () -> Unit,
    onToggleKeyboard: () -> Unit,
    onToggleTransfers: () -> Unit,
    onToggleToolbar: () -> Unit,
    onCapture: () -> Unit,
) {
    Surface(
        color = SlateSurface,
        tonalElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = onToggleSurvival,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (survivalActive) AmberWarn else SlateSurfaceElevated,
                    contentColor = if (survivalActive) Color.Black else CyanPrimary,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("session_survival_button"),
            ) {
                Icon(Icons.Rounded.FlashOn, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (survivalActive) "360p ON" else "Superviv.", style = MaterialTheme.typography.labelMedium)
            }
            IconButton(onClick = onToggleKeyboard, modifier = Modifier.testTag("session_keyboard_button")) {
                Icon(
                    Icons.Rounded.Keyboard,
                    contentDescription = "Teclado y macros",
                    tint = if (keyboardOpen) CyanPrimary else MaterialTheme.colorScheme.onSurface,
                )
            }
            IconButton(onClick = onToggleTransfers, modifier = Modifier.testTag("session_transfers_button")) {
                Icon(
                    Icons.Rounded.FolderZip,
                    contentDescription = "Transferencias por fragmentos",
                    tint = if (transfersOpen) CyanPrimary else MaterialTheme.colorScheme.onSurface,
                )
            }
            IconButton(onClick = onCapture, modifier = Modifier.testTag("session_capture_button")) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = "Guardar captura local")
            }
            IconButton(onClick = onToggleToolbar, modifier = Modifier.testTag("session_toolbar_button")) {
                Icon(Icons.Rounded.LinearScale, contentDescription = "Opciones rápidas")
            }
        }
    }
}

@Composable
private fun QuickPillAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = SlateSurfaceElevated,
        modifier = Modifier
            .border(1.dp, SlateBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun EmptySessionFallback(
    onBackHome: () -> Unit,
    onOpenAddConnection: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(24.dp),
        ) {
            Icon(Icons.Rounded.DesktopWindows, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(48.dp))
            Text("Sin sesiones activas", style = MaterialTheme.typography.headlineSmall)
            Text("Conecta un equipo o abre el banco de pruebas local para ver el motor adaptativo en acción.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onBackHome) { Text("Ver equipos") }
                OutlinedButton(onClick = onOpenAddConnection) { Text("Nuevo equipo") }
            }
        }
    }
}
