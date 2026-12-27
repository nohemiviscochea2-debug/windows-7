package com.example.ui.screens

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.network.DeviceNetworkStatus
import com.example.core.rdp.AdaptiveLinkState
import com.example.core.rdp.BitmapCacheStats
import com.example.core.rdp.RdpEngineBridge
import com.example.data.db.ConnectionProfileEntity
import com.example.ui.components.AeroGlassCard
import com.example.ui.components.AeroGlassPill
import com.example.ui.components.StaggeredAeroReveal
import com.example.ui.state.ActiveSessionTab
import com.example.ui.theme.AeroIceCyan
import com.example.ui.theme.AeroSapphire
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.VioletAccent

@Composable
fun HomeScreen(
    isTvMode: Boolean,
    profiles: List<ConnectionProfileEntity>,
    activeTabs: List<ActiveSessionTab>,
    deviceNetwork: DeviceNetworkStatus,
    linkState: AdaptiveLinkState,
    cacheStats: BitmapCacheStats,
    discoveredHostsCount: Int,
    onAddProfile: () -> Unit,
    onConnectProfile: (ConnectionProfileEntity) -> Unit,
    onEditProfile: (ConnectionProfileEntity) -> Unit,
    onDeleteProfile: (ConnectionProfileEntity) -> Unit,
    onWakeOnLan: (ConnectionProfileEntity) -> Unit,
    onToggleSurvival: () -> Unit,
    onOpenDiagnosticSession: () -> Unit,
    onResumeTab: (String) -> Unit,
    onOpenQrPairing: () -> Unit,
    onOpenLanScanner: () -> Unit,
    onOpenSettings: () -> Unit,
    onLockVault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val horizontalPad = if (isTvMode) 48.dp else 16.dp

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Hero Banner Aero Glass oscuro "Windows 7"
        item {
            StaggeredAeroReveal(index = 0) {
                HeroAeroBannerCard(
                    isTvMode = isTvMode,
                    deviceNetwork = deviceNetwork,
                    survivalActive = linkState.manualSurvivalLocked,
                    nativeReady = RdpEngineBridge.hasFreeRdp3Symbols,
                    onToggleSurvival = onToggleSurvival,
                    onOpenLanScanner = onOpenLanScanner,
                    onOpenDiagnosticSession = onOpenDiagnosticSession,
                    onOpenSettings = onOpenSettings,
                    onLockVault = onLockVault,
                )
            }
        }

        // Tira de indicadores cristalinos
        item {
            StaggeredAeroReveal(index = 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GlassMetricTile(
                        title = "Enlace",
                        value = linkState.currentProfile.tier.displayName,
                        accent = if (linkState.manualSurvivalLocked) AmberWarn else AeroIceCyan,
                        modifier = Modifier.weight(1f),
                    )
                    GlassMetricTile(
                        title = "Red LAN",
                        value = if (discoveredHostsCount > 0) "$discoveredHostsCount equipos" else "Escanear",
                        accent = EmeraldLive,
                        onClick = onOpenLanScanner,
                        modifier = Modifier.weight(1f),
                    )
                    GlassMetricTile(
                        title = "Caché",
                        value = "${"%.0f".format(cacheStats.usedMb)}/${cacheStats.maxQuotaMb}M",
                        accent = VioletAccent,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Banner de reanudación de sesiones abiertas
        if (activeTabs.isNotEmpty()) {
            item {
                StaggeredAeroReveal(index = 2) {
                    AeroGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("resume_sessions_banner"),
                        accentGlow = EmeraldLive,
                        enableShimmer = true,
                        onClick = { onResumeTab(activeTabs.first().tabId) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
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
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(EmeraldLive),
                                )
                                Column {
                                    Text(
                                        text = "${activeTabs.size} sesión${if (activeTabs.size > 1) "es" else ""} en paralelo",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                    )
                                    Text(
                                        text = activeTabs.joinToString(" · ") { it.title },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Ir a sesiones activas",
                                tint = EmeraldLive,
                            )
                        }
                    }
                }
            }
        }

        // Encabezado de equipos
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Mis equipos",
                        style = if (isTvMode) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
                        color = Color.White,
                    )
                    Text(
                        text = if (isTvMode) "D-Pad + OK · Resplandor Aero activo" else "Bóveda cifrada AES-256-GCM",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (profiles.isNotEmpty()) {
                    FilledTonalButton(
                        onClick = onAddProfile,
                        modifier = Modifier.testTag("home_add_profile_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Añadir")
                    }
                }
            }
        }

        // Estado vacío o grid/lista con revelación escalonada
        if (profiles.isEmpty()) {
            item {
                StaggeredAeroReveal(index = 3) {
                    EmptyAeroProfilesCard(
                        onAddProfile = onAddProfile,
                        onOpenLanScanner = onOpenLanScanner,
                        onOpenQrPairing = onOpenQrPairing,
                        onOpenDiagnosticSession = onOpenDiagnosticSession,
                    )
                }
            }
        } else if (isTvMode) {
            item {
                val rows = profiles.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    rows.forEachIndexed { rowIdx, rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            rowItems.forEachIndexed { colIdx, profile ->
                                StaggeredAeroReveal(
                                    index = rowIdx * 2 + colIdx,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    AeroProfileCard(
                                        profile = profile,
                                        isTvMode = true,
                                        onConnect = { onConnectProfile(profile) },
                                        onEdit = { onEditProfile(profile) },
                                        onDelete = { onDeleteProfile(profile) },
                                        onWake = { onWakeOnLan(profile) },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                            if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
            itemsIndexed(profiles, key = { _, p -> p.id }) { index, profile ->
                StaggeredAeroReveal(index = index) {
                    AeroProfileCard(
                        profile = profile,
                        isTvMode = false,
                        onConnect = { onConnectProfile(profile) },
                        onEdit = { onEditProfile(profile) },
                        onDelete = { onDeleteProfile(profile) },
                        onWake = { onWakeOnLan(profile) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        item { Spacer(Modifier.height(96.dp)) }
    }
}

@Composable
private fun HeroAeroBannerCard(
    isTvMode: Boolean,
    deviceNetwork: DeviceNetworkStatus,
    survivalActive: Boolean,
    nativeReady: Boolean,
    onToggleSurvival: () -> Unit,
    onOpenLanScanner: () -> Unit,
    onOpenDiagnosticSession: () -> Unit,
    onOpenSettings: () -> Unit,
    onLockVault: () -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_banner)
    } else null

    AeroGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 26.dp,
        enableShimmer = true,
        strongFill = true,
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            AsyncImage(
                model = R.drawable.img_hero_banner,
                contentDescription = "Fondo Aero Glass Windows 7",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (isTvMode) 21f / 7.4f else 16f / 9.2f),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                ObsidianBg.copy(alpha = 0.92f),
                                ObsidianBg.copy(alpha = 0.68f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
            Column(
                modifier = Modifier
                    .matchParentSize()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AeroGlassPill(
                        text = "${deviceNetwork.transportKind.label}${if (isTvMode) " · TV" else " · AERO GLASS"}",
                        accent = if (deviceNetwork.isOnline) EmeraldLive else CrimsonAlert,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("home_settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Ajustes",
                                tint = AeroIceCyan,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        IconButton(
                            onClick = onLockVault,
                            modifier = Modifier.testTag("home_lock_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Bloquear bóveda",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = "Windows 7",
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White,
                    )
                    Text(
                        text = if (nativeReady) {
                            "FreeRDP 3.x nativo · Cristal HW 60 FPS"
                        } else {
                            "Motor adaptativo · Escáner LAN integrado"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFD5E6FA),
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onOpenLanScanner,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AeroSapphire,
                                contentColor = Color.White,
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("hero_lan_scan_button"),
                        ) {
                            Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Escáner LAN", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = onToggleSurvival,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("hero_survival_toggle"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FlashOn,
                                contentDescription = null,
                                tint = if (survivalActive) AmberWarn else AeroIceCyan,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (survivalActive) "360p ON" else "Superviv.",
                                color = if (survivalActive) AmberWarn else AeroIceCyan,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        if (isTvMode) {
                            OutlinedButton(
                                onClick = onOpenDiagnosticSession,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Icon(Icons.Rounded.NetworkCheck, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Banco", color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassMetricTile(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    AeroGlassCard(
        modifier = modifier,
        cornerRadius = 16.dp,
        accentGlow = accent,
        onClick = onClick,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AeroProfileCard(
    profile: ConnectionProfileEntity,
    isTvMode: Boolean,
    onConnect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onWake: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = when (profile.osKind) {
        "LINUX_XRDP" -> VioletAccent
        "WINDOWS_365" -> EmeraldLive
        else -> AeroIceCyan
    }

    AeroGlassCard(
        modifier = modifier.testTag("profile_card_${profile.id}"),
        accentGlow = accent,
        onClick = onConnect,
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
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(accent.copy(alpha = 0.28f), AeroSapphire.copy(alpha = 0.14f)),
                                ),
                            )
                            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (profile.osKind == "LINUX_XRDP") Icons.Rounded.Terminal else Icons.Rounded.Computer,
                            contentDescription = profile.osKind,
                            tint = accent,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.name,
                            style = if (isTvMode) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${profile.host}:${profile.port}${if (profile.username.isNotBlank()) " · ${profile.username}" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (profile.encryptedPassword.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = "Credencial cifrada AES-256",
                        tint = EmeraldLive,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AeroGlassPill(text = profile.osKind.replace("_", " "), accent = accent)
                if (profile.tunnelType != "NONE") AeroGlassPill(text = profile.tunnelType, accent = VioletAccent)
                if (profile.remoteAppExe.isNotBlank()) AeroGlassPill(text = "RemoteApp", accent = EmeraldLive)
                if (profile.bandwidthCapKbps > 0) AeroGlassPill(text = "${profile.bandwidthCapKbps} kbps", accent = AmberWarn)
                AeroGlassPill(
                    text = "${profile.preferResolutionWidth}×${profile.preferResolutionHeight}",
                    accent = Color(0xFFBBD2EC),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row {
                    if (profile.wolMacAddress.isNotBlank()) {
                        IconButton(onClick = onWake, modifier = Modifier.testTag("profile_wol_${profile.id}")) {
                            Icon(Icons.Rounded.PowerSettingsNew, contentDescription = "Encender con Wake-on-LAN", tint = AmberWarn, modifier = Modifier.size(20.dp))
                        }
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("profile_edit_${profile.id}")) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Editar perfil", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.testTag("profile_delete_${profile.id}")) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar perfil", tint = CrimsonAlert.copy(alpha = 0.85f), modifier = Modifier.size(20.dp))
                    }
                }
                Button(
                    onClick = onConnect,
                    colors = ButtonDefaults.buttonColors(containerColor = AeroSapphire, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("profile_connect_${profile.id}"),
                ) {
                    Text("Conectar")
                }
            }
        }
    }
}

@Composable
private fun EmptyAeroProfilesCard(
    onAddProfile: () -> Unit,
    onOpenLanScanner: () -> Unit,
    onOpenQrPairing: () -> Unit,
    onOpenDiagnosticSession: () -> Unit,
) {
    AeroGlassCard(
        modifier = Modifier.fillMaxWidth(),
        enableShimmer = true,
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(AeroIceCyan.copy(alpha = 0.35f), AeroSapphire.copy(alpha = 0.12f)),
                        ),
                    )
                    .border(1.dp, AeroIceCyan.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Router, contentDescription = null, tint = AeroIceCyan, modifier = Modifier.size(28.dp))
            }
            Text("Bienvenido a Windows 7", style = MaterialTheme.typography.titleLarge, color = Color.White)
            Text(
                text = "Descubre tus PCs al instante con el Escáner LAN o añade manualmente un equipo Windows, Windows 365 o Linux xRDP.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(2.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Button(
                    onClick = onOpenLanScanner,
                    colors = ButtonDefaults.buttonColors(containerColor = AeroSapphire, contentColor = Color.White),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("empty_open_lan_scanner"),
                ) {
                    Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Red LAN")
                }
                OutlinedButton(
                    onClick = onAddProfile,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("empty_add_profile"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Manual")
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                FilledTonalButton(
                    onClick = onOpenDiagnosticSession,
                    modifier = Modifier.weight(1.3f).height(48.dp).testTag("empty_open_testbench"),
                ) {
                    Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Banco local")
                }
                OutlinedButton(
                    onClick = onOpenQrPairing,
                    modifier = Modifier.weight(0.9f).height(48.dp).testTag("empty_qr_pair"),
                ) {
                    Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("QR TV")
                }
            }
        }
    }
}
