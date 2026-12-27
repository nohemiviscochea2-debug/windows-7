package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.rdp.BitmapCacheStats
import com.example.data.prefs.AudioOutputMode
import com.example.data.prefs.ClipboardSyncMode
import com.example.data.prefs.NexoPreferences
import com.example.ui.components.AeroGlassCard
import com.example.ui.components.AeroGlassPill
import com.example.ui.theme.AeroIceCyan
import com.example.ui.theme.AeroSapphire
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.VioletAccent

/**
 * Pantalla dedicada de Ajustes (accesible únicamente desde el botón en la cabecera de Equipos;
 * oculta dentro de sesiones remotas y juegos para no interferir con la pantalla ni el mouse capturado).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    isTvMode: Boolean,
    preferences: NexoPreferences,
    cacheStats: BitmapCacheStats,
    survivalActive: Boolean,
    onBack: () -> Unit,
    onToggleSurvival: () -> Unit,
    onUpdateAutoScaling: (Boolean) -> Unit,
    onUpdateGamingMode: (Boolean) -> Unit,
    onUpdateGamingSensitivity: (Int) -> Unit,
    onUpdateCaptureSystemKeys: (Boolean) -> Unit,
    onUpdateCacheEnabled: (Boolean) -> Unit,
    onUpdateCacheQuotaMb: (Int) -> Unit,
    onClearCache: () -> Unit,
    onUpdateShowHud: (Boolean) -> Unit,
    onUpdateAudioMode: (AudioOutputMode) -> Unit,
    onUpdateClipboardMode: (ClipboardSyncMode) -> Unit,
    onUpdateFolderRedirection: (Boolean) -> Unit,
    onPickRdpdrFolder: () -> Unit,
    onUpdateWindowsEffects: (Boolean) -> Unit,
    onUpdateKeystrokeQueue: (Boolean) -> Unit,
    onUpdateGlobalCap: (Int) -> Unit,
    onUpdateIntegratedTunnel: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = if (isTvMode) 48.dp else 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Cabecera con volver
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 820.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Volver a Equipos",
                        tint = Color.White,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Ajustes de Windows 7", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                    Text(
                        text = "Solo visibles en la interfaz principal (ocultos en juego/sesión).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Modo Gaming Real (Minecraft 360°)
        item {
            AeroSettingGroupCard(
                title = "Modo Gaming (Minecraft 360°)",
                icon = Icons.Rounded.SportsEsports,
                accent = EmeraldLive,
            ) {
                AeroSettingToggle(
                    title = "Captura relativa del mouse (360° sin bordes)",
                    subtitle = "Usa requestPointerCapture() · Atajo: Alt + Shift + M",
                    checked = preferences.gamingModeEnabled,
                    onCheckedChange = onUpdateGamingMode,
                    testTag = "toggle_gaming_mode",
                )
                Text(
                    text = "Sensibilidad de cámara: ${preferences.gamingSensitivityPercent}%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                )
                Slider(
                    value = preferences.gamingSensitivityPercent.toFloat(),
                    onValueChange = { onUpdateGamingSensitivity(it.toInt()) },
                    valueRange = 30f..250f,
                )
                AeroSettingToggle(
                    title = "Capturar teclas del sistema en Android TV",
                    subtitle = "Bloquea Esc, Tab, Alt, Win, F1–F12, Supr y Atrás dentro de la sesión",
                    checked = preferences.captureSystemKeysEnabled,
                    onCheckedChange = onUpdateCaptureSystemKeys,
                    testTag = "toggle_capture_system_keys",
                )
            }
        }

        // Internet lento / Supervivencia & Ancho de banda
        item {
            AeroSettingGroupCard(
                title = "Red Lenta & Supervivencia",
                icon = Icons.Rounded.NetworkCheck,
                accent = AmberWarn,
            ) {
                AeroSettingToggle(
                    title = "Modo Supervivencia (360p · 5 FPS · 8-bit)",
                    subtitle = "Actívalo para redes 2G/3G o muy inestables",
                    checked = survivalActive,
                    onCheckedChange = { onToggleSurvival() },
                    testTag = "toggle_survival_mode",
                )
                AeroSettingToggle(
                    title = "Escalado automático de resolución y FPS",
                    subtitle = "Ajusta calidad en vivo según RTT, jitter y pérdida",
                    checked = preferences.autoScalingEnabled,
                    onCheckedChange = onUpdateAutoScaling,
                    testTag = "toggle_auto_scaling",
                )
                AeroSettingToggle(
                    title = "Cola de teclas para microcortes",
                    subtitle = "Retiene pulsaciones en modo oficina y las envía al reconectar",
                    checked = preferences.keystrokeQueueEnabled,
                    onCheckedChange = onUpdateKeystrokeQueue,
                    testTag = "toggle_keystroke_queue",
                )
                Text(
                    text = "Límite máximo de ancho de banda: ${if (preferences.globalBandwidthCapKbps == 0) "Automático" else "${preferences.globalBandwidthCapKbps} kbps"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Auto", 250 to "250 kbps", 500 to "500 kbps", 1000 to "1 Mbps", 3000 to "3 Mbps").forEach { (cap, label) ->
                        FilterChip(
                            selected = preferences.globalBandwidthCapKbps == cap,
                            onClick = { onUpdateGlobalCap(cap) },
                            label = { Text(label) },
                        )
                    }
                }
            }
        }

        // Transferencia TV ↔ PC & Carpeta compartida rdpdr
        item {
            AeroSettingGroupCard(
                title = "Archivos TV ↔ PC (rdpdr + USB)",
                icon = Icons.Rounded.FolderOpen,
                accent = AeroIceCyan,
            ) {
                AeroSettingToggle(
                    title = "Redirección de carpetas / transferencia TV ↔ PC",
                    subtitle = "Monta una carpeta del TV o memoria USB como unidad en Windows",
                    checked = preferences.folderRedirectionEnabled,
                    onCheckedChange = onUpdateFolderRedirection,
                    testTag = "toggle_folder_redirection",
                )
                if (preferences.rdpdrFolderName.isNotBlank()) {
                    AeroGlassPill(
                        text = "Carpeta montada: ${preferences.rdpdrFolderName}",
                        accent = EmeraldLive,
                    )
                }
                Button(
                    onClick = onPickRdpdrFolder,
                    colors = ButtonDefaults.buttonColors(containerColor = AeroSapphire, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_pick_rdpdr_folder"),
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (preferences.rdpdrFolderName.isBlank()) "Elegir carpeta del TV / USB" else "Cambiar carpeta compartida")
                }
            }
        }

        // Caché persistente de bitmaps
        item {
            AeroSettingGroupCard(
                title = "Caché Persistente de Bitmaps",
                icon = Icons.Rounded.Storage,
                accent = VioletAccent,
            ) {
                AeroSettingToggle(
                    title = "Guardar bitmaps e íconos en disco",
                    subtitle = "Evita re-descargar interfaz estática de Windows al reconectar",
                    checked = preferences.bitmapCacheEnabled,
                    onCheckedChange = onUpdateCacheEnabled,
                    testTag = "toggle_bitmap_cache",
                )
                val ratio = if (cacheStats.maxQuotaMb <= 0) 0f else (cacheStats.usedMb / cacheStats.maxQuotaMb).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { ratio },
                    modifier = Modifier.fillMaxWidth().height(7.dp),
                    color = VioletAccent,
                )
                Text(
                    text = "${"%.2f".format(cacheStats.usedMb)} MB / ${preferences.bitmapCacheQuotaMb} MB · Aciertos ${cacheStats.hitRatePercent}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(200, 512, 1024, 2048).forEach { mb ->
                        FilterChip(
                            selected = preferences.bitmapCacheQuotaMb == mb,
                            onClick = { onUpdateCacheQuotaMb(mb) },
                            label = { Text(if (mb >= 1024) "${mb / 1024} GB" else "$mb MB") },
                        )
                    }
                }
                OutlinedButton(
                    onClick = onClearCache,
                    modifier = Modifier.testTag("settings_screen_clear_cache"),
                ) {
                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Limpiar caché en disco")
                }
            }
        }

        // HUD, Audio, Portapapeles, Efectos de Windows y Túnel
        item {
            AeroSettingGroupCard(
                title = "Audio, Portapapeles y Escritorio",
                icon = Icons.Rounded.DesktopWindows,
                accent = AeroIceCyan,
            ) {
                AeroSettingToggle(
                    title = "HUD de diagnóstico en pantalla",
                    subtitle = "Ping, pérdida, FPS, kbps, MB y estado de caché",
                    checked = preferences.showTelemetryHud,
                    onCheckedChange = onUpdateShowHud,
                    testTag = "toggle_show_hud",
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = AeroIceCyan, modifier = Modifier.size(18.dp))
                    Text("Audio remoto (Opus)", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AudioOutputMode.entries.forEach { mode ->
                        FilterChip(
                            selected = preferences.audioOutputMode == mode,
                            onClick = { onUpdateAudioMode(mode) },
                            label = { Text(mode.label) },
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = AeroIceCyan, modifier = Modifier.size(18.dp))
                    Text("Sincronización de portapapeles", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ClipboardSyncMode.entries.forEach { mode ->
                        FilterChip(
                            selected = preferences.clipboardSyncMode == mode,
                            onClick = { onUpdateClipboardMode(mode) },
                            label = { Text(mode.label) },
                        )
                    }
                }
                AeroSettingToggle(
                    title = "Efectos visuales de Windows",
                    subtitle = "Fondo de pantalla, animaciones, ClearType y sombras",
                    checked = preferences.windowsVisualEffectsEnabled,
                    onCheckedChange = onUpdateWindowsEffects,
                    testTag = "toggle_windows_effects",
                )
                AeroSettingToggle(
                    title = "Túnel de red integrado (SSH / WireGuard / Proxy)",
                    subtitle = "Habilita conexiones sin abrir puertos detrás de CGNAT",
                    checked = preferences.integratedTunnelEnabled,
                    onCheckedChange = onUpdateIntegratedTunnel,
                    testTag = "toggle_integrated_tunnel",
                )
            }
        }

        item { Spacer(Modifier.height(36.dp)) }
    }
}

@Composable
private fun AeroSettingGroupCard(
    title: String,
    icon: ImageVector,
    accent: Color,
    content: @Composable () -> Unit,
) {
    AeroGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 820.dp),
        cornerRadius = 22.dp,
        accentGlow = accent,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White)
            }
            content()
        }
    }
}

@Composable
private fun AeroSettingToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = Color.White)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}
