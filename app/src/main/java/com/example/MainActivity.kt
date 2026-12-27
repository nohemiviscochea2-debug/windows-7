package com.example

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.security.AppLockManager
import com.example.core.tv.DeviceFormFactor
import com.example.ui.components.AuroraGlassBackground
import com.example.ui.screens.ActiveSessionScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LanScannerScreen
import com.example.ui.screens.LockScreen
import com.example.ui.screens.ProfileEditorDialog
import com.example.ui.screens.QrPairingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ToolsAndSettingsScreen
import com.example.ui.state.AppDestination
import com.example.ui.state.NexoViewModel
import com.example.ui.theme.AeroGlassHighlight
import com.example.ui.theme.AeroGlassRim
import com.example.ui.theme.AeroIceCyan
import com.example.ui.theme.AeroSapphire
import com.example.ui.theme.NexoRDPTheme

class MainActivity : FragmentActivity() {

    private val viewModel: NexoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        viewModel.attachPointerCaptureView(window.decorView)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            window.decorView.setOnCapturedPointerListener { _, event ->
                viewModel.handleCapturedPointerEvent(event)
            }
        }

        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            NexoRDPTheme(
                darkTheme = true,
                dynamicColor = prefs.useDynamicColor,
            ) {
                Windows7RootApp(
                    viewModel = viewModel,
                    onTriggerBiometric = {
                        if (AppLockManager.canAuthenticateBiometric(this)) {
                            AppLockManager.showBiometricPrompt(
                                activity = this,
                                onSuccess = { viewModel.unlockApp() },
                                onError = { msg -> viewModel.showBanner("Biometría: $msg") },
                            )
                        } else {
                            viewModel.showBanner("Biometría no disponible en este dispositivo; usa PIN.")
                        }
                    },
                )
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (viewModel.handleHardwareKey(event)) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        val decor = window.decorView
        if (viewModel.handleGenericMotion(ev, decor.width, decor.height)) {
            return true
        }
        return super.dispatchGenericMotionEvent(ev)
    }

    override fun onPointerCaptureChanged(hasCapture: Boolean) {
        super.onPointerCaptureChanged(hasCapture)
        viewModel.onPointerCaptureChanged(hasCapture)
    }

    override fun onDestroy() {
        viewModel.attachPointerCaptureView(null)
        super.onDestroy()
    }
}

@Composable
private fun Windows7RootApp(
    viewModel: NexoViewModel,
    onTriggerBiometric: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val macros by viewModel.macros.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val cacheStats by viewModel.cacheStats.collectAsStateWithLifecycle()
    val transfers by viewModel.transfers.collectAsStateWithLifecycle()
    val deviceNetwork by viewModel.deviceNetwork.collectAsStateWithLifecycle()
    val linkState by viewModel.linkState.collectAsStateWithLifecycle()
    val cursorState by viewModel.cursorState.collectAsStateWithLifecycle()
    val gamingState by viewModel.gamingState.collectAsStateWithLifecycle()
    val scannerState by viewModel.lanScannerState.collectAsStateWithLifecycle()
    val pingState by viewModel.livePingState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val folderTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
            viewModel.setRdpdrSharedFolder(uri)
        }
    }

    val filesPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.enqueueSafFiles(uris)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.bannerMessage) {
        val msg = uiState.bannerMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearBanner()
    }

    if (!uiState.isUnlocked) {
        LockScreen(
            hasPin = prefs.pinHash.isNotEmpty(),
            hasBiometric = prefs.biometricLockEnabled,
            onSubmitPin = viewModel::verifyAndUnlockWithPin,
            onRequestBiometric = onTriggerBiometric,
        )
        return
    }

    val isTvMode = prefs.forceTvMode || uiState.detectedFormFactor == DeviceFormFactor.ANDROID_TV
    val useSideRail = isTvMode || uiState.detectedFormFactor == DeviceFormFactor.TABLET
    val hideChrome = (uiState.destination == AppDestination.SESSIONS && uiState.activeTab != null) ||
        uiState.destination == AppDestination.SETTINGS

    val navDestinations = remember {
        listOf(
            Triple(AppDestination.HOME, "Equipos", Icons.Rounded.Computer),
            Triple(AppDestination.LAN_SCANNER, "Red LAN", Icons.Rounded.Radar),
            Triple(AppDestination.SESSIONS, "Sesiones", Icons.Rounded.DesktopWindows),
            Triple(AppDestination.QR_PAIRING, "QR TV", Icons.Rounded.QrCode2),
            Triple(AppDestination.TOOLS, "Motor", Icons.Rounded.Tune),
        )
    }

    AuroraGlassBackground {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (uiState.destination == AppDestination.HOME && !isTvMode) {
                    FloatingActionButton(
                        onClick = viewModel::openNewProfileEditor,
                        containerColor = AeroSapphire,
                        contentColor = Color.White,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .border(1.dp, AeroGlassHighlight, RoundedCornerShape(18.dp))
                            .testTag("fab_new_profile"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Añadir equipo remoto")
                    }
                }
            },
            bottomBar = {
                if (!useSideRail && !hideChrome) {
                    AeroFloatingTaskbar(
                        destinations = navDestinations,
                        selected = uiState.destination,
                        onSelect = viewModel::navigateTo,
                    )
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useSideRail && !hideChrome) {
                    NavigationRail(
                        containerColor = Color(0xCC081529),
                        modifier = Modifier.border(width = 1.dp, brush = Brush.verticalGradient(listOf(AeroGlassHighlight, Color.Transparent)), shape = RoundedCornerShape(0.dp)),
                    ) {
                        navDestinations.forEach { (dest, label, icon) ->
                            NavigationRailItem(
                                selected = uiState.destination == dest,
                                onClick = { viewModel.navigateTo(dest) },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("rail_${dest.name.lowercase()}"),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    AnimatedContent(
                        targetState = uiState.destination,
                        transitionSpec = {
                            (fadeIn(tween(240)) + scaleIn(
                                initialScale = 0.965f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMedium,
                                ),
                            )) togetherWith fadeOut(tween(170))
                        },
                        label = "aero_tab_transition",
                    ) { destination ->
                        when (destination) {
                            AppDestination.HOME -> HomeScreen(
                                isTvMode = isTvMode,
                                profiles = profiles,
                                activeTabs = uiState.activeTabs,
                                deviceNetwork = deviceNetwork,
                                linkState = linkState,
                                cacheStats = cacheStats,
                                discoveredHostsCount = scannerState.hosts.size,
                                onAddProfile = viewModel::openNewProfileEditor,
                                onConnectProfile = viewModel::openSessionForProfile,
                                onEditProfile = viewModel::openEditProfileEditor,
                                onDeleteProfile = viewModel::deleteProfile,
                                onWakeOnLan = viewModel::sendWakeOnLan,
                                onToggleSurvival = viewModel::toggleSurvivalMode,
                                onOpenDiagnosticSession = viewModel::openDiagnosticTestSession,
                                onResumeTab = viewModel::selectTab,
                                onOpenQrPairing = { viewModel.navigateTo(AppDestination.QR_PAIRING) },
                                onOpenLanScanner = { viewModel.navigateTo(AppDestination.LAN_SCANNER) },
                                onOpenSettings = { viewModel.navigateTo(AppDestination.SETTINGS) },
                                onLockVault = viewModel::lockAppNow,
                            )

                            AppDestination.LAN_SCANNER -> LanScannerScreen(
                                isTvMode = isTvMode,
                                scannerState = scannerState,
                                pingState = pingState,
                                onRefreshSubnet = viewModel::refreshLanSubnet,
                                onUpdatePrefix = viewModel::updateLanSubnetPrefix,
                                onTogglePort = viewModel::toggleLanPort,
                                onStartScan = viewModel::startLanScan,
                                onStopScan = viewModel::stopLanScan,
                                onStartPing = viewModel::startLivePing,
                                onStopPing = viewModel::stopLivePing,
                                onSaveHost = viewModel::saveDiscoveredHost,
                                onConnectHost = viewModel::connectDiscoveredHost,
                            )

                            AppDestination.SESSIONS -> ActiveSessionScreen(
                                isTvMode = isTvMode,
                                tabs = uiState.activeTabs,
                                activeTab = uiState.activeTab,
                                linkState = linkState,
                                cursorState = cursorState,
                                gamingState = gamingState,
                                cacheStats = cacheStats,
                                macros = macros,
                                transfers = transfers,
                                showHud = prefs.showTelemetryHud,
                                rdpdrFolderName = prefs.rdpdrFolderName,
                                diagnosticPreset = uiState.diagnosticPreset,
                                onBackHome = { viewModel.navigateTo(AppDestination.HOME) },
                                onSelectTab = viewModel::selectTab,
                                onCloseTab = viewModel::closeTab,
                                onToggleSurvival = viewModel::toggleSurvivalMode,
                                onToggleGrayscale = viewModel::toggleGrayscaleMode,
                                onCycleMonitor = viewModel::cycleMonitor,
                                onToggleToolbar = { viewModel.toggleRemoteToolbar() },
                                onTogglePointerCapture = viewModel::toggleGamingPointerCapture,
                                onCaptureSnapshot = viewModel::captureLocalSnapshot,
                                onSyncClipboard = viewModel::syncClipboardOnDemand,
                                onSendMacro = viewModel::sendKeyOrMacro,
                                onCursorDragDelta = { dx, dy -> viewModel.tvCursorController.moveByDelta(dx, dy, "Touchpad") },
                                onCursorTapAt = { x, y ->
                                    viewModel.tvCursorController.moveNormalizedTo(x, y, "Táctil")
                                    viewModel.tvCursorController.performLeftClick()
                                },
                                onCursorRightClick = { viewModel.tvCursorController.performRightClick() },
                                onSelectDiagnosticPreset = viewModel::setDiagnosticPreset,
                                onEnqueueTransfer = viewModel::enqueueChunkedTransfer,
                                onPickSafFiles = { filesPickerLauncher.launch(arrayOf("*/*")) },
                                onPickRdpdrFolder = { folderTreeLauncher.launch(null) },
                                onToggleTransferPause = viewModel::toggleTransferPause,
                                onRemoveTransfer = viewModel::removeTransfer,
                                onOpenAddConnection = viewModel::openNewProfileEditor,
                            )

                            AppDestination.QR_PAIRING -> QrPairingScreen(
                                isTvMode = isTvMode,
                                profiles = profiles,
                                qrState = uiState.qrState,
                                onSelectProfileForQr = viewModel::regenerateQrPairingPacket,
                                onImportPayload = viewModel::importFromQrPayload,
                                onCopiedNotice = viewModel::showBanner,
                            )

                            AppDestination.TOOLS -> ToolsAndSettingsScreen(
                                isTvMode = isTvMode,
                                detectedFormFactor = uiState.detectedFormFactor,
                                preferences = prefs,
                                cacheStats = cacheStats,
                                macros = macros,
                                history = history,
                                lastExportedRdpx = uiState.lastExportedRdpx,
                                onUpdateGlobalCap = viewModel::updateGlobalCap,
                                onUpdateDataAlertMb = viewModel::updateDataAlertMb,
                                onUpdateCacheQuotaMb = viewModel::updateCacheQuotaMb,
                                onClearCache = viewModel::clearBitmapCache,
                                onUpdateOpusFloor = viewModel::updateOpusFloor,
                                onUpdateClipboardOnDemand = viewModel::updateClipboardOnDemand,
                                onUpdateKeystrokeQueue = viewModel::updateKeystrokeQueue,
                                onUpdateLocalCursorEcho = viewModel::updateLocalCursorEcho,
                                onUpdateShowHud = viewModel::updateShowHud,
                                onUpdateForceTvMode = viewModel::updateForceTvMode,
                                onUpdateDynamicColor = viewModel::updateDynamicColor,
                                onUpdateAutoSurvivalCellular = viewModel::updateAutoSurvivalCellular,
                                onUpdateBiometric = viewModel::updateBiometricEnabled,
                                onSavePin = viewModel::saveSecurityPin,
                                onAddMacro = viewModel::saveCustomMacro,
                                onDeleteMacro = viewModel::deleteMacro,
                                onExportRdpx = viewModel::exportRdpx,
                                onImportRdpx = viewModel::importRdpx,
                                onClearHistory = viewModel::clearSessionHistory,
                                onNotice = viewModel::showBanner,
                            )

                            AppDestination.SETTINGS -> SettingsScreen(
                                isTvMode = isTvMode,
                                preferences = prefs,
                                cacheStats = cacheStats,
                                survivalActive = linkState.manualSurvivalLocked,
                                onBack = { viewModel.navigateTo(AppDestination.HOME) },
                                onToggleSurvival = viewModel::toggleSurvivalMode,
                                onUpdateAutoScaling = viewModel::updateAutoScaling,
                                onUpdateGamingMode = viewModel::updateGamingMode,
                                onUpdateGamingSensitivity = viewModel::updateGamingSensitivity,
                                onUpdateCaptureSystemKeys = viewModel::updateCaptureSystemKeys,
                                onUpdateCacheEnabled = viewModel::updateCacheEnabled,
                                onUpdateCacheQuotaMb = viewModel::updateCacheQuotaMb,
                                onClearCache = viewModel::clearBitmapCache,
                                onUpdateShowHud = viewModel::updateShowHud,
                                onUpdateAudioMode = viewModel::updateAudioOutputMode,
                                onUpdateClipboardMode = viewModel::updateClipboardSyncMode,
                                onUpdateFolderRedirection = viewModel::updateFolderRedirection,
                                onPickRdpdrFolder = { folderTreeLauncher.launch(null) },
                                onUpdateWindowsEffects = viewModel::updateWindowsVisualEffects,
                                onUpdateKeystrokeQueue = viewModel::updateKeystrokeQueue,
                                onUpdateGlobalCap = viewModel::updateGlobalCap,
                                onUpdateIntegratedTunnel = viewModel::updateIntegratedTunnel,
                            )
                        }
                    }
                }
            }
        }
    }

    if (uiState.isEditorVisible) {
        ProfileEditorDialog(
            initial = uiState.editingProfile,
            onDismiss = viewModel::closeProfileEditor,
            onSave = viewModel::saveProfile,
        )
    }
}

/**
 * Barra de tareas flotante inspirada en Windows 7 Aero Glass.
 * Respeta WindowInsets.navigationBars y garantiza objetivos táctiles >= 48.dp.
 */
@Composable
private fun AeroFloatingTaskbar(
    destinations: List<Triple<AppDestination, String, ImageVector>>,
    selected: AppDestination,
    onSelect: (AppDestination) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xE0132744),
                            Color(0xEB081426),
                        ),
                    ),
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(listOf(AeroGlassHighlight, AeroGlassRim, Color(0x14FFFFFF))),
                    shape = RoundedCornerShape(24.dp),
                )
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            destinations.forEach { (dest, label, icon) ->
                val isSelected = selected == dest
                val itemScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.06f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "taskbar_item_scale",
                )
                val pillColor = if (isSelected) {
                    Brush.verticalGradient(
                        listOf(
                            AeroIceCyan.copy(alpha = 0.28f),
                            AeroSapphire.copy(alpha = 0.24f),
                        ),
                    )
                } else {
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .graphicsLayer {
                            scaleX = itemScale
                            scaleY = itemScale
                        }
                        .clip(RoundedCornerShape(16.dp))
                        .background(pillColor)
                        .then(
                            if (isSelected) {
                                Modifier.border(
                                    width = 1.dp,
                                    color = AeroIceCyan.copy(alpha = 0.52f),
                                    shape = RoundedCornerShape(16.dp),
                                )
                            } else Modifier,
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(dest) },
                        )
                        .testTag("nav_${dest.name.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (isSelected) AeroIceCyan else Color(0xFFA0B8D8),
                            modifier = Modifier.size(21.dp),
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) Color.White else Color(0xFF9EB5D4),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
