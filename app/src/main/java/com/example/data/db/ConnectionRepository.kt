package com.example.data.db

import com.example.core.security.KeystoreCryptoManager
import com.example.core.security.RdpxBackupCodec
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

data class ConnectionProfileDraft(
    val id: Long = 0,
    val name: String,
    val host: String,
    val port: Int = 3389,
    val username: String = "",
    val domain: String = "",
    val plainPassword: String = "",
    val keepExistingPassword: Boolean = false,
    val existingEncryptedPassword: String = "",
    val osKind: String = "WINDOWS",
    val remoteAppExe: String = "",
    val tunnelType: String = "NONE",
    val tunnelEndpoint: String = "",
    val wolMacAddress: String = "",
    val wolBroadcastIp: String = "255.255.255.255",
    val networkPreset: String = "AUTO",
    val bandwidthCapKbps: Int = 0,
    val preferResolutionWidth: Int = 1280,
    val preferResolutionHeight: Int = 720,
    val preferColorDepthBpp: Int = 32,
    val useHardwareCodec: Boolean = true,
    val crispTextGrayscale: Boolean = false,
)

class ConnectionRepository(
    private val profileDao: ConnectionProfileDao,
    private val macroDao: MacroDao,
    private val historyDao: SessionHistoryDao,
) {
    val profiles: Flow<List<ConnectionProfileEntity>> = profileDao.observeAll()
    val macros: Flow<List<MacroEntity>> = macroDao.observeAll()
    val history: Flow<List<SessionHistoryEntity>> = historyDao.observeRecent()

    suspend fun ensureDefaultMacros() {
        if (macroDao.count() > 0) return
        macroDao.insertAll(
            listOf(
                MacroEntity(title = "Ctrl + Alt + Supr", keySequence = "CTRL+ALT+DEL", description = "Pantalla de seguridad de Windows", category = "SISTEMA", isBuiltIn = true),
                MacroEntity(title = "Administrador tareas", keySequence = "CTRL+SHIFT+ESC", description = "Abre Task Manager directo", category = "SISTEMA", isBuiltIn = true),
                MacroEntity(title = "Bloquear equipo", keySequence = "WIN+L", description = "Bloquea la sesión remota", category = "ENERGÍA", isBuiltIn = true),
                MacroEntity(title = "Mostrar escritorio", keySequence = "WIN+D", description = "Minimiza todas las ventanas", category = "VENTANAS", isBuiltIn = true),
                MacroEntity(title = "Cambiar ventana", keySequence = "ALT+TAB", description = "Alterna aplicaciones abiertas", category = "VENTANAS", isBuiltIn = true),
                MacroEntity(title = "Reiniciar (cmd)", keySequence = "SHUTDOWN /R /T 0", description = "Reinicio inmediato del host", category = "ENERGÍA", isBuiltIn = true),
                MacroEntity(title = "Apagar (cmd)", keySequence = "SHUTDOWN /S /T 0", description = "Apagado remoto del host", category = "ENERGÍA", isBuiltIn = true),
            ),
        )
    }

    suspend fun saveProfile(draft: ConnectionProfileDraft): Long {
        val encrypted = when {
            draft.keepExistingPassword && draft.plainPassword.isEmpty() -> draft.existingEncryptedPassword
            draft.plainPassword.isNotEmpty() -> KeystoreCryptoManager.encrypt(draft.plainPassword)
            else -> ""
        }
        val entity = ConnectionProfileEntity(
            id = draft.id,
            name = draft.name.trim().ifEmpty { draft.host.trim() },
            host = draft.host.trim(),
            port = draft.port.coerceIn(1, 65535),
            username = draft.username.trim(),
            domain = draft.domain.trim(),
            encryptedPassword = encrypted,
            osKind = draft.osKind,
            remoteAppExe = draft.remoteAppExe.trim(),
            tunnelType = draft.tunnelType,
            tunnelEndpoint = draft.tunnelEndpoint.trim(),
            wolMacAddress = draft.wolMacAddress.trim(),
            wolBroadcastIp = draft.wolBroadcastIp.trim().ifEmpty { "255.255.255.255" },
            networkPreset = draft.networkPreset,
            bandwidthCapKbps = draft.bandwidthCapKbps.coerceAtLeast(0),
            preferResolutionWidth = draft.preferResolutionWidth,
            preferResolutionHeight = draft.preferResolutionHeight,
            preferColorDepthBpp = draft.preferColorDepthBpp,
            useHardwareCodec = draft.useHardwareCodec,
            crispTextGrayscale = draft.crispTextGrayscale,
        )
        return profileDao.upsert(entity)
    }

    suspend fun deleteProfile(entity: ConnectionProfileEntity) = profileDao.delete(entity)

    suspend fun markConnected(id: Long) {
        if (id > 0L) profileDao.markConnected(id, System.currentTimeMillis())
    }

    fun decryptPassword(entity: ConnectionProfileEntity): String =
        KeystoreCryptoManager.decrypt(entity.encryptedPassword)

    suspend fun saveMacro(macro: MacroEntity): Long = macroDao.upsert(macro)

    suspend fun deleteMacro(macro: MacroEntity) = macroDao.delete(macro)

    suspend fun recordSessionHistory(entry: SessionHistoryEntity) = historyDao.insert(entry)

    suspend fun clearHistory() = historyDao.clearAll()

    fun exportProfilesToRdpx(profiles: List<ConnectionProfileEntity>, passphrase: String): String {
        val arr = JSONArray()
        profiles.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("name", p.name)
                    put("host", p.host)
                    put("port", p.port)
                    put("username", p.username)
                    put("domain", p.domain)
                    put("password", decryptPassword(p))
                    put("osKind", p.osKind)
                    put("remoteAppExe", p.remoteAppExe)
                    put("tunnelType", p.tunnelType)
                    put("tunnelEndpoint", p.tunnelEndpoint)
                    put("wolMacAddress", p.wolMacAddress)
                    put("wolBroadcastIp", p.wolBroadcastIp)
                    put("networkPreset", p.networkPreset)
                    put("bandwidthCapKbps", p.bandwidthCapKbps)
                    put("w", p.preferResolutionWidth)
                    put("h", p.preferResolutionHeight)
                    put("bpp", p.preferColorDepthBpp)
                    put("hw", p.useHardwareCodec)
                    put("gray", p.crispTextGrayscale)
                },
            )
        }
        return RdpxBackupCodec.encryptToRdpxBase64(arr.toString(), passphrase)
    }

    suspend fun importProfilesFromRdpx(rdpxBase64: String, passphrase: String): Result<Int> {
        return RdpxBackupCodec.decryptFromRdpxBase64(rdpxBase64, passphrase).mapCatching { json ->
            val arr = JSONArray(json)
            var count = 0
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                saveProfile(
                    ConnectionProfileDraft(
                        name = obj.optString("name", obj.getString("host")),
                        host = obj.getString("host"),
                        port = obj.optInt("port", 3389),
                        username = obj.optString("username", ""),
                        domain = obj.optString("domain", ""),
                        plainPassword = obj.optString("password", ""),
                        osKind = obj.optString("osKind", "WINDOWS"),
                        remoteAppExe = obj.optString("remoteAppExe", ""),
                        tunnelType = obj.optString("tunnelType", "NONE"),
                        tunnelEndpoint = obj.optString("tunnelEndpoint", ""),
                        wolMacAddress = obj.optString("wolMacAddress", ""),
                        wolBroadcastIp = obj.optString("wolBroadcastIp", "255.255.255.255"),
                        networkPreset = obj.optString("networkPreset", "AUTO"),
                        bandwidthCapKbps = obj.optInt("bandwidthCapKbps", 0),
                        preferResolutionWidth = obj.optInt("w", 1280),
                        preferResolutionHeight = obj.optInt("h", 720),
                        preferColorDepthBpp = obj.optInt("bpp", 32),
                        useHardwareCodec = obj.optBoolean("hw", true),
                        crispTextGrayscale = obj.optBoolean("gray", false),
                    ),
                )
                count++
            }
            count
        }
    }
}
