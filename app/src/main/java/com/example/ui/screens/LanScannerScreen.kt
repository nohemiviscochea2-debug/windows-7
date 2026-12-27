package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.NetworkPing
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.network.DiscoveredLanHost
import com.example.core.network.LanScannerState
import com.example.core.network.LivePingState
import com.example.core.network.ScannableServicePort
import com.example.ui.components.AeroGlassCard
import com.example.ui.components.AeroGlassPill
import com.example.ui.components.AeroPingGraphCanvas
import com.example.ui.components.AeroRadarPulse
import com.example.ui.components.StaggeredAeroReveal
import com.example.ui.theme.AeroIceCyan
import com.example.ui.theme.AeroSapphire
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.VioletAccent

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LanScannerScreen(
    isTvMode: Boolean,
    scannerState: LanScannerState,
    pingState: LivePingState,
    onRefreshSubnet: () -> Unit,
    onUpdatePrefix: (String) -> Unit,
    onTogglePort: (Int) -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onStartPing: (host: String, port: Int) -> Unit,
    onStopPing: () -> Unit,
    onSaveHost: (DiscoveredLanHost) -> Unit,
    onConnectHost: (DiscoveredLanHost) -> Unit,
    modifier: Modifier = Modifier,
) {
    var customPingHost by remember(scannerState.localIp) {
        mutableStateOf(pingState.targetHost.ifBlank { scannerState.localIp.ifBlank { "${scannerState.subnetPrefix}.1" } })
    }
    var customPingPort by remember { mutableStateOf("3389") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = if (isTvMode) 48.dp else 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Cabecera
        item {
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 820.dp)) {
                Text(
                    text = "Escáner LAN & Monitor Ping",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                )
                Text(
                    text = "Descubre PCs Windows/Linux en tu red local y vigila la latencia, jitter y pérdida en tiempo real.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Tarjeta Radar Aero Glass
        item {
            AeroGlassCard(
                modifier = Modifier.fillMaxWidth().widthIn(max = 820.dp),
                enableShimmer = scannerState.isScanning,
                strongFill = true,
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AeroRadarPulse(
                            isScanning = scannerState.isScanning,
                            progress = scannerState.progress,
                            modifier = Modifier.size(92.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            AeroGlassPill(
                                text = if (scannerState.isScanning) "ESCANEANDO SUBRED" else "RADAR EN ESPERA",
                                accent = if (scannerState.isScanning) AeroIceCyan else EmeraldLive,
                            )
                            Text(
                                text = "${scannerState.subnetPrefix}.1 – ${scannerState.subnetPrefix}.254",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                            )
                            Text(
                                text = scannerState.statusMessage,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (scannerState.localIp.isNotEmpty()) {
                                Text(
                                    text = "IP local: ${scannerState.localIp} · Revisados ${scannerState.scannedHosts}/${scannerState.totalHosts}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AeroIceCyan,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = scannerState.subnetPrefix,
                            onValueChange = onUpdatePrefix,
                            label = { Text("Prefijo /24") },
                            placeholder = { Text("192.168.1") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("lan_prefix_input"),
                        )
                        IconButton(
                            onClick = onRefreshSubnet,
                            modifier = Modifier.testTag("lan_refresh_subnet"),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Detectar subred local", tint = AeroIceCyan)
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ScannableServicePort.entries.forEach { svc ->
                            FilterChip(
                                selected = svc.port in scannerState.selectedPorts,
                                onClick = { onTogglePort(svc.port) },
                                label = { Text("${svc.label} ${svc.port}", style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { if (scannerState.isScanning) onStopScan() else onStartScan() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (scannerState.isScanning) CrimsonAlert else AeroSapphire,
                                contentColor = Color.White,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("lan_scan_toggle_button"),
                        ) {
                            Icon(
                                imageVector = if (scannerState.isScanning) Icons.Rounded.Stop else Icons.Rounded.Radar,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (scannerState.isScanning) "Detener escaneo" else "Escanear red ahora")
                        }
                    }
                }
            }
        }

        // Tarjeta Monitor Ping en Vivo
        item {
            AeroGlassCard(
                modifier = Modifier.fillMaxWidth().widthIn(max = 820.dp),
                accentGlow = EmeraldLive,
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.NetworkPing, contentDescription = null, tint = AeroIceCyan)
                            Text("Monitor Ping en Vivo", style = MaterialTheme.typography.titleLarge)
                        }
                        if (pingState.isRunning) {
                            AeroGlassPill(text = "EN VIVO", accent = EmeraldLive)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = customPingHost,
                            onValueChange = { customPingHost = it },
                            label = { Text("IP / Host") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("ping_host_input"),
                        )
                        OutlinedTextField(
                            value = customPingPort,
                            onValueChange = { customPingPort = it.filter(Char::isDigit).take(5) },
                            label = { Text("Puerto") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(0.42f),
                        )
                    }

                    Button(
                        onClick = {
                            if (pingState.isRunning) {
                                onStopPing()
                            } else {
                                onStartPing(customPingHost, customPingPort.toIntOrNull() ?: 3389)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (pingState.isRunning) AmberWarn else AeroIceCyan,
                            contentColor = Color(0xFF041426),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("ping_toggle_button"),
                    ) {
                        Icon(
                            imageVector = if (pingState.isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (pingState.isRunning) "Detener monitor (${pingState.targetHost})" else "Vigilar ping en vivo")
                    }

                    // Gráfica animada en tiempo real
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0x99040B16))
                            .border(1.dp, Color(0x287DD3FC), RoundedCornerShape(16.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        if (pingState.samples.isEmpty()) {
                            Text(
                                text = "Inicia el monitor para ver la curva de latencia RTT en tiempo real",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.Center),
                            )
                        } else {
                            AeroPingGraphCanvas(
                                samples = pingState.samples,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PingStatChip("Actual", "${pingState.currentRttMs} ms", AeroIceCyan, Modifier.weight(1f))
                        PingStatChip("Mín/Máx", "${pingState.minRttMs}/${pingState.maxRttMs}", EmeraldLive, Modifier.weight(1f))
                        PingStatChip("Jitter", "${pingState.jitterMs} ms", VioletAccent, Modifier.weight(1f))
                        PingStatChip(
                            "Pérdida",
                            "${"%.0f".format(pingState.lossPercent)}%",
                            if (pingState.lossPercent > 0f) CrimsonAlert else EmeraldLive,
                            Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Resultados descubiertos
        item {
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 820.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Equipos detectados (${scannerState.hosts.size})",
                    style = MaterialTheme.typography.titleLarge,
                )
            }
        }

        if (scannerState.hosts.isEmpty() && !scannerState.isScanning) {
            item {
                AeroGlassCard(modifier = Modifier.fillMaxWidth().widthIn(max = 820.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.Radar, contentDescription = null, tint = AeroIceCyan, modifier = Modifier.size(32.dp))
                        Text("Pulsa \"Escanear red ahora\"", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Detecta automáticamente equipos con Escritorio Remoto (3389), SSH (22), SMB (445) o VNC (5900).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            itemsIndexed(scannerState.hosts, key = { _, h -> h.ip }) { index, host ->
                StaggeredAeroReveal(
                    index = index,
                    modifier = Modifier.fillMaxWidth().widthIn(max = 820.dp),
                ) {
                    DiscoveredHostCard(
                        host = host,
                        onPing = {
                            customPingHost = host.ip
                            customPingPort = host.primaryPort.toString()
                            onStartPing(host.ip, host.primaryPort)
                        },
                        onSave = { onSaveHost(host) },
                        onConnect = { onConnectHost(host) },
                    )
                }
            }
        }

        item { Spacer(Modifier.height(92.dp)) }
    }
}

@Composable
private fun PingStatChip(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x660B182E))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(value, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiscoveredHostCard(
    host: DiscoveredLanHost,
    onPing: () -> Unit,
    onSave: () -> Unit,
    onConnect: () -> Unit,
) {
    val isLinux = host.suggestedOsKind == "LINUX_XRDP"
    val accent = if (isLinux) VioletAccent else AeroIceCyan

    AeroGlassCard(
        modifier = Modifier.fillMaxWidth(),
        accentGlow = accent,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.16f))
                            .border(1.dp, accent.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isLinux) Icons.Rounded.Terminal else Icons.Rounded.Computer,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = host.hostname,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${host.ip} · ${host.bestRttMs} ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldLive,
                        )
                    }
                }
                AeroGlassPill(text = "${host.bestRttMs} ms", accent = EmeraldLive)
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                host.openPorts.forEach { port ->
                    val label = when (port) {
                        3389 -> "RDP 3389"
                        22 -> "SSH 22"
                        445 -> "SMB 445"
                        5900 -> "VNC 5900"
                        else -> ":$port"
                    }
                    AeroGlassPill(text = label, accent = accent)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onPing,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Rounded.NetworkPing, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Ping", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onSave,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Guardar", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = onConnect,
                    modifier = Modifier.weight(1.1f),
                    colors = ButtonDefaults.buttonColors(containerColor = AeroSapphire, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Text("Conectar", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
