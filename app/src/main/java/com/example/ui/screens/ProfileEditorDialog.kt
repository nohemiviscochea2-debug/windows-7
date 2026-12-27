package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Surface
import com.example.core.network.NetworkProfilePreset
import com.example.core.network.TargetOsKind
import com.example.core.network.TunnelType
import com.example.data.db.ConnectionProfileDraft
import com.example.data.db.ConnectionProfileEntity

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileEditorDialog(
    initial: ConnectionProfileEntity?,
    onDismiss: () -> Unit,
    onSave: (ConnectionProfileDraft) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var host by remember { mutableStateOf(initial?.host ?: "") }
    var port by remember { mutableStateOf((initial?.port ?: 3389).toString()) }
    var username by remember { mutableStateOf(initial?.username ?: "") }
    var domain by remember { mutableStateOf(initial?.domain ?: "") }
    var password by remember { mutableStateOf("") }
    var osKind by remember { mutableStateOf(initial?.osKind ?: TargetOsKind.WINDOWS.name) }
    var remoteAppExe by remember { mutableStateOf(initial?.remoteAppExe ?: "") }
    var tunnelType by remember { mutableStateOf(initial?.tunnelType ?: TunnelType.NONE.name) }
    var tunnelEndpoint by remember { mutableStateOf(initial?.tunnelEndpoint ?: "") }
    var wolMac by remember { mutableStateOf(initial?.wolMacAddress ?: "") }
    var wolBroadcast by remember { mutableStateOf(initial?.wolBroadcastIp ?: "255.255.255.255") }
    var networkPreset by remember { mutableStateOf(initial?.networkPreset ?: NetworkProfilePreset.AUTO.name) }
    var capKbps by remember { mutableStateOf((initial?.bandwidthCapKbps ?: 0).toString()) }
    var useHwCodec by remember { mutableStateOf(initial?.useHardwareCodec ?: true) }
    var grayscale by remember { mutableStateOf(initial?.crispTextGrayscale ?: false) }
    var resolution by remember {
        mutableStateOf(
            when (initial?.preferResolutionHeight) {
                1080 -> "1080p"
                540 -> "540p"
                360 -> "360p"
                else -> "720p"
            },
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = if (initial == null) "Nuevo equipo remoto" else "Editar equipo",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = "Las contraseñas se cifran con Android Keystore AES-256 antes de guardarse en Room.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre visible") },
                    placeholder = { Text("Ej. PC Oficina Principal") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("editor_name_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = host,
                        onValueChange = { host = it },
                        label = { Text("Host / IP") },
                        placeholder = { Text("192.168.1.25") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("editor_host_input"),
                    )
                    OutlinedTextField(
                        value = port,
                        onValueChange = { port = it.filter(Char::isDigit).take(5) },
                        label = { Text("Puerto") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.42f).testTag("editor_port_input"),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Usuario") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = domain,
                        onValueChange = { domain = it },
                        label = { Text("Dominio") },
                        singleLine = true,
                        modifier = Modifier.weight(0.65f),
                    )
                }
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = {
                        Text(if (initial != null && initial.encryptedPassword.isNotEmpty()) "Nueva contraseña (dejar vacío para conservar)" else "Contraseña")
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("Sistema remoto", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TargetOsKind.entries.forEach { kind ->
                        FilterChip(
                            selected = osKind == kind.name,
                            onClick = { osKind = kind.name },
                            label = { Text(kind.shortBadge) },
                        )
                    }
                }

                OutlinedTextField(
                    value = remoteAppExe,
                    onValueChange = { remoteAppExe = it },
                    label = { Text("Modo RemoteApp (opcional)") },
                    placeholder = { Text("||excel o C:\\Windows\\System32\\cmd.exe") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("Túnel sin abrir puertos (CGNAT)", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TunnelType.entries.forEach { t ->
                        FilterChip(
                            selected = tunnelType == t.name,
                            onClick = { tunnelType = t.name },
                            label = { Text(t.badge) },
                        )
                    }
                }
                if (tunnelType != TunnelType.NONE.name) {
                    OutlinedTextField(
                        value = tunnelEndpoint,
                        onValueChange = { tunnelEndpoint = it },
                        label = { Text("Endpoint del túnel / proxy") },
                        placeholder = { Text("ssh.midominio.com:22 o socks5://10.0.0.1:1080") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("Perfil de red & ancho de banda", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NetworkProfilePreset.entries.forEach { preset ->
                        FilterChip(
                            selected = networkPreset == preset.name,
                            onClick = {
                                networkPreset = preset.name
                                if (preset.defaultCapKbps > 0) capKbps = preset.defaultCapKbps.toString()
                            },
                            label = { Text(preset.name.replace("_", " ")) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = capKbps,
                        onValueChange = { capKbps = it.filter(Char::isDigit).take(6) },
                        label = { Text("Tope kbps (0=auto)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = wolMac,
                        onValueChange = { wolMac = it },
                        label = { Text("MAC WoL") },
                        placeholder = { Text("AA:BB:CC:DD:EE:FF") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("1080p", "720p", "540p", "360p").forEach { res ->
                        FilterChip(
                            selected = resolution == res,
                            onClick = { resolution = res },
                            label = { Text(res) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Decodificación HW (MediaCodec)", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = useHwCodec, onCheckedChange = { useHwCodec = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Texto nítido / Escala de grises", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = grayscale, onCheckedChange = { grayscale = it })
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancelar")
                    }
                    Button(
                        onClick = {
                            val (w, h) = when (resolution) {
                                "1080p" -> 1920 to 1080
                                "540p" -> 960 to 540
                                "360p" -> 640 to 360
                                else -> 1280 to 720
                            }
                            onSave(
                                ConnectionProfileDraft(
                                    id = initial?.id ?: 0L,
                                    name = name.ifBlank { host },
                                    host = host.trim(),
                                    port = port.toIntOrNull() ?: 3389,
                                    username = username,
                                    domain = domain,
                                    plainPassword = password,
                                    keepExistingPassword = initial != null && password.isEmpty(),
                                    existingEncryptedPassword = initial?.encryptedPassword ?: "",
                                    osKind = osKind,
                                    remoteAppExe = remoteAppExe,
                                    tunnelType = tunnelType,
                                    tunnelEndpoint = tunnelEndpoint,
                                    wolMacAddress = wolMac,
                                    wolBroadcastIp = wolBroadcast,
                                    networkPreset = networkPreset,
                                    bandwidthCapKbps = capKbps.toIntOrNull() ?: 0,
                                    preferResolutionWidth = w,
                                    preferResolutionHeight = h,
                                    preferColorDepthBpp = if (resolution == "360p") 8 else 32,
                                    useHardwareCodec = useHwCodec,
                                    crispTextGrayscale = grayscale,
                                ),
                            )
                        },
                        enabled = host.isNotBlank(),
                        modifier = Modifier.testTag("editor_save_button"),
                    ) {
                        Text("Guardar equipo")
                    }
                }
            }
        }
    }
}
