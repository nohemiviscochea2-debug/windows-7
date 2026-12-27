package com.example.ui.screens

import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.rdp.BitmapCacheStats
import com.example.core.rdp.RdpEngineBridge
import com.example.core.tv.DeviceFormFactor
import com.example.data.db.MacroEntity
import com.example.data.db.SessionHistoryEntity
import com.example.data.prefs.NexoPreferences
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.VioletAccent

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsAndSettingsScreen(
    isTvMode: Boolean,
    detectedFormFactor: DeviceFormFactor,
    preferences: NexoPreferences,
    cacheStats: BitmapCacheStats,
    macros: List<MacroEntity>,
    history: List<SessionHistoryEntity>,
    lastExportedRdpx: String,
    onUpdateGlobalCap: (Int) -> Unit,
    onUpdateDataAlertMb: (Int) -> Unit,
    onUpdateCacheQuotaMb: (Int) -> Unit,
    onClearCache: () -> Unit,
    onUpdateOpusFloor: (Int) -> Unit,
    onUpdateClipboardOnDemand: (Boolean) -> Unit,
    onUpdateKeystrokeQueue: (Boolean) -> Unit,
    onUpdateLocalCursorEcho: (Boolean) -> Unit,
    onUpdateShowHud: (Boolean) -> Unit,
    onUpdateForceTvMode: (Boolean) -> Unit,
    onUpdateDynamicColor: (Boolean) -> Unit,
    onUpdateAutoSurvivalCellular: (Boolean) -> Unit,
    onUpdateBiometric: (Boolean) -> Unit,
    onSavePin: (String) -> Unit,
    onAddMacro: (title: String, sequence: String, category: String) -> Unit,
    onDeleteMacro: (MacroEntity) -> Unit,
    onExportRdpx: (passphrase: String) -> Unit,
    onImportRdpx: (encoded: String, passphrase: String) -> Unit,
    onClearHistory: () -> Unit,
    onNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    var newPin by remember { mutableStateOf("") }
    var macroTitle by remember { mutableStateOf("") }
    var macroSeq by remember { mutableStateOf("") }
    var rdpxPass by remember { mutableStateOf("") }
    var rdpxImportText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = if (isTvMode) 48.dp else 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 780.dp)) {
                Text("Motor Windows 7", style = MaterialTheme.typography.headlineMedium, color = androidx.compose.ui.graphics.Color.White)
                Text(
                    text = "Aero Glass · AdaptiveLinkManager, caché persistente, macros y respaldos .rdpx.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Estado Nativo FreeRDP / DevOps
        item {
            SettingsCard(title = "Motor RDP & ABI Universal", icon = Icons.Rounded.Memory) {
                InfoRow("Dispositivo detectado", detectedFormFactor.label)
                InfoRow("ABIs del dispositivo", RdpEngineBridge.supportedAbis.joinToString(", "))
                InfoRow("Codec HW preferido", RdpEngineBridge.preferredHardwareCodec)
                InfoRow(
                    "Build FreeRDP 3.x JNI",
                    if (RdpEngineBridge.hasFreeRdp3Symbols) "Enlazado (libnexordp_jni.so)"
                    else "Bridge listo (activar con -PenableNativeRdp=true en CI)",
                    valueColor = if (RdpEngineBridge.hasFreeRdp3Symbols) EmeraldLive else AmberWarn,
                )
                InfoRow("Workflow GitHub Actions", ".github/workflows/build-apk.yml · v${BuildConfig.VERSION_NAME}")
            }
        }

        // Consumo de datos, Límite y Audio Opus
        item {
            SettingsCard(title = "Control de Datos y Audio Opus", icon = Icons.Rounded.Code) {
                Text("Tope global de ancho de banda: ${if (preferences.globalBandwidthCapKbps == 0) "Automático" else "${preferences.globalBandwidthCapKbps} kbps"}", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Auto", 250 to "250 kbps", 500 to "500 kbps", 1000 to "1 Mbps", 2500 to "2.5 Mbps").forEach { (kbps, label) ->
                        FilterChip(
                            selected = preferences.globalBandwidthCapKbps == kbps,
                            onClick = { onUpdateGlobalCap(kbps) },
                            label = { Text(label) },
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("Alerta de consumo por sesión: ${preferences.dataAlertLimitMb} MB", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = preferences.dataAlertLimitMb.toFloat(),
                    onValueChange = { onUpdateDataAlertMb(it.toInt()) },
                    valueRange = 20f..1000f,
                )
                Text("Piso adaptativo de audio Opus: ${preferences.opusFloorKbps} kbps mono", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(8, 16, 32, 64).forEach { rate ->
                        FilterChip(
                            selected = preferences.opusFloorKbps == rate,
                            onClick = { onUpdateOpusFloor(rate) },
                            label = { Text("$rate kbps") },
                        )
                    }
                }
                ToggleRow("Auto-Supervivencia en datos móviles", preferences.autoSurvivalOnCellular, onUpdateAutoSurvivalCellular)
                ToggleRow("Portapapeles solo bajo demanda", preferences.clipboardOnDemandOnly, onUpdateClipboardOnDemand)
                ToggleRow("Cola de teclas durante microcortes", preferences.keystrokeQueueEnabled, onUpdateKeystrokeQueue)
                ToggleRow("Cursor local inmediato (Zero-Lag)", preferences.localCursorEchoEnabled, onUpdateLocalCursorEcho)
                ToggleRow("Mostrar HUD de telemetría en sesión", preferences.showTelemetryHud, onUpdateShowHud)
            }
        }

        // Caché Persistente de Bitmaps en Disco
        item {
            SettingsCard(title = "Caché Persistente de Bitmaps", icon = Icons.Rounded.Storage) {
                val ratio = if (cacheStats.maxQuotaMb <= 0) 0f else (cacheStats.usedMb / cacheStats.maxQuotaMb).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { ratio },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    color = VioletAccent,
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${"%.2f".format(cacheStats.usedMb)} MB usados · ${cacheStats.entryCount} bloques", style = MaterialTheme.typography.labelMedium)
                    Text("Aciertos: ${cacheStats.hitRatePercent}%", style = MaterialTheme.typography.labelMedium, color = EmeraldLive)
                }
                Text("Cuota máxima: ${preferences.bitmapCacheQuotaMb} MB (200 MB – 2 GB)", style = MaterialTheme.typography.bodyMedium)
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
                    modifier = Modifier.testTag("settings_clear_cache_button"),
                ) {
                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Vaciar caché de bitmaps")
                }
            }
        }

        // Interfaz TV & Material You
        item {
            SettingsCard(title = "Interfaz Universal & Tema", icon = Icons.Rounded.Tv) {
                ToggleRow("Forzar vista Android TV (10-foot UI)", preferences.forceTvMode, onUpdateForceTvMode)
                ToggleRow("Colores dinámicos Material You (Android 12+)", preferences.useDynamicColor, onUpdateDynamicColor)
            }
        }

        // Seguridad Biométrica y PIN
        item {
            SettingsCard(title = "Bóveda AES-256 & Bloqueo", icon = Icons.Rounded.Security) {
                ToggleRow("Bloqueo biométrico (huella / rostro)", preferences.biometricLockEnabled, onUpdateBiometric)
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { newPin = it.filter(Char::isDigit).take(8) },
                    label = { Text(if (preferences.pinHash.isNotEmpty()) "Cambiar PIN (vacío para desactivar)" else "Establecer PIN de bóveda") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth().testTag("settings_pin_input"),
                )
                Button(
                    onClick = {
                        onSavePin(newPin)
                        newPin = ""
                    },
                    modifier = Modifier.testTag("settings_save_pin_button"),
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (newPin.isBlank()) "Quitar PIN" else "Guardar PIN")
                }
            }
        }

        // Respaldos cifrados .rdpx
        item {
            SettingsCard(title = "Exportar / Importar (.rdpx cifrado)", icon = Icons.Rounded.Upload) {
                OutlinedTextField(
                    value = rdpxPass,
                    onValueChange = { rdpxPass = it },
                    label = { Text("Contraseña de respaldo .rdpx (mín. 4 chars)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onExportRdpx(rdpxPass) },
                        enabled = rdpxPass.length >= 4,
                        modifier = Modifier.weight(1f).testTag("rdpx_export_button"),
                    ) {
                        Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Exportar")
                    }
                    if (lastExportedRdpx.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(lastExportedRdpx))
                                onNotice("Respaldo .rdpx copiado al portapapeles")
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Copiar .rdpx")
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                OutlinedTextField(
                    value = rdpxImportText,
                    onValueChange = { rdpxImportText = it },
                    label = { Text("Pegar archivo .rdpx cifrado para importar") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = { onImportRdpx(rdpxImportText, rdpxPass) },
                    enabled = rdpxImportText.isNotBlank() && rdpxPass.length >= 4,
                    modifier = Modifier.fillMaxWidth().testTag("rdpx_import_button"),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Descifrar e importar equipos")
                }
            }
        }

        // Macros programables
        item {
            SettingsCard(title = "Macros y Accesos Rápidos", icon = Icons.Rounded.Palette) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = macroTitle,
                        onValueChange = { macroTitle = it },
                        label = { Text("Nombre") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = macroSeq,
                        onValueChange = { macroSeq = it },
                        label = { Text("Teclas") },
                        placeholder = { Text("CTRL+C") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedButton(
                    onClick = {
                        onAddMacro(macroTitle, macroSeq, "CUSTOM")
                        macroTitle = ""
                        macroSeq = ""
                    },
                    enabled = macroTitle.isNotBlank() && macroSeq.isNotBlank(),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Crear macro")
                }
                macros.forEach { macro ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(macro.title, style = MaterialTheme.typography.bodyMedium)
                            Text(macro.keySequence, style = MaterialTheme.typography.labelSmall, color = CyanPrimary)
                        }
                        if (!macro.isBuiltIn) {
                            IconButton(onClick = { onDeleteMacro(macro) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar macro", tint = CrimsonAlert, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // Historial real de consumo por sesión
        if (history.isNotEmpty()) {
            item {
                SettingsCard(title = "Historial de Consumo (${history.size})", icon = Icons.Rounded.Storage) {
                    history.take(8).forEach { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.profileName, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "${entry.finalTier} · ${entry.transport} · ${entry.averageRttMs} ms",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = "${"%.1f".format(entry.totalBytes / (1024f * 1024f))} MB",
                                style = MaterialTheme.typography.labelMedium,
                                color = CyanPrimary,
                            )
                        }
                    }
                    OutlinedButton(onClick = onClearHistory) {
                        Text("Limpiar historial")
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit,
) {
    com.example.ui.components.AeroGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 780.dp),
        cornerRadius = 22.dp,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleLarge, color = androidx.compose.ui.graphics.Color.White)
            }
            content()
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium, color = valueColor)
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
