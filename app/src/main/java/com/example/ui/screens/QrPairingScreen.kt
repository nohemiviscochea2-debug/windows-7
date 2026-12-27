package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.db.ConnectionProfileEntity
import com.example.ui.state.QrPairingUiState
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.SlateBorder

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QrPairingScreen(
    isTvMode: Boolean,
    profiles: List<ConnectionProfileEntity>,
    qrState: QrPairingUiState,
    onSelectProfileForQr: (ConnectionProfileEntity?) -> Unit,
    onImportPayload: (rawPayload: String, pin: String) -> Unit,
    onCopiedNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    var incomingData by remember { mutableStateOf("") }
    var incomingPin by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = if (isTvMode) 48.dp else 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                Text(
                    text = "Emparejamiento QR para TV",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Envía IP, usuario, contraseña y perfil de red hacia Android TV / Google TV con cifrado AES-256 sin escribir con el control remoto.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            com.example.ui.components.AeroGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                cornerRadius = 24.dp,
                enableShimmer = true,
                strongFill = true,
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text("Generar QR cifrado", style = MaterialTheme.typography.titleLarge)

                    if (profiles.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            profiles.take(6).forEach { profile ->
                                FilterChip(
                                    selected = qrState.selectedProfileId == profile.id,
                                    onClick = { onSelectProfileForQr(profile) },
                                    label = { Text(profile.name) },
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(if (isTvMode) 260.dp else 210.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White)
                            .padding(12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val bmp = qrState.qrBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Código QR cifrado para emparejar TV",
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.QrCode2,
                                contentDescription = "Generando QR",
                                tint = Color.Black,
                                modifier = Modifier.size(64.dp),
                            )
                        }
                    }

                    if (qrState.pinCode.isNotEmpty()) {
                        Surface(
                            color = CyanPrimary.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(
                                text = "PIN EFÍMERO: ${qrState.pinCode}",
                                style = MaterialTheme.typography.titleMedium,
                                color = CyanPrimary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { onSelectProfileForQr(profiles.firstOrNull { it.id == qrState.selectedProfileId }) },
                            modifier = Modifier.testTag("qr_regenerate_button"),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Regenerar")
                        }
                        if (qrState.encryptedPacketPreview.isNotEmpty()) {
                            Button(
                                onClick = {
                                    clipboard.setText(
                                        AnnotatedString("nexordp://pair?pin=${qrState.pinCode}&data=${qrState.encryptedPacketPreview}"),
                                    )
                                    onCopiedNotice("Paquete cifrado copiado al portapapeles")
                                },
                                modifier = Modifier.testTag("qr_copy_payload_button"),
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Copiar enlace")
                            }
                        }
                    }

                    qrState.lastStatusMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldLive,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        item {
            com.example.ui.components.AeroGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                cornerRadius = 24.dp,
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Importar paquete QR en este dispositivo", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Pega el enlace nexordp://pair?pin=... recibido desde tu móvil para descifrar e importar el equipo directamente en Room.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = incomingData,
                        onValueChange = { incomingData = it },
                        label = { Text("Enlace o payload cifrado") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("qr_import_input"),
                    )
                    OutlinedTextField(
                        value = incomingPin,
                        onValueChange = { incomingPin = it.filter(Char::isDigit).take(6) },
                        label = { Text("PIN (opcional si ya viene en el enlace)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = { onImportPayload(incomingData, incomingPin) },
                        enabled = incomingData.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("qr_import_submit"),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Descifrar y guardar equipo")
                    }
                }
            }
        }
    }
}
