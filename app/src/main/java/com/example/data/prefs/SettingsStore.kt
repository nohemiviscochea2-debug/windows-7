package com.example.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nexoDataStore by preferencesDataStore(name = "nexordp_settings")

enum class AudioOutputMode(val label: String, val code: Int) {
    MUTE("Silenciado", 0),
    LOW_MONO("Mono 8 kbps", 1),
    HD_STEREO("Estéreo HD", 2),
}

enum class ClipboardSyncMode(val label: String) {
    OFF("Apagado"),
    ON_DEMAND("Bajo demanda"),
    AUTO("Automático"),
}

data class NexoPreferences(
    val globalBandwidthCapKbps: Int = 0,
    val dataAlertLimitMb: Int = 250,
    val bitmapCacheQuotaMb: Int = 512,
    val bitmapCacheEnabled: Boolean = true,
    val opusFloorKbps: Int = 8,
    val clipboardOnDemandOnly: Boolean = true,
    val clipboardSyncMode: ClipboardSyncMode = ClipboardSyncMode.ON_DEMAND,
    val audioOutputMode: AudioOutputMode = AudioOutputMode.LOW_MONO,
    val keystrokeQueueEnabled: Boolean = true,
    val localCursorEchoEnabled: Boolean = true,
    val showTelemetryHud: Boolean = true,
    val forceTvMode: Boolean = false,
    val useDynamicColor: Boolean = false,
    val pinHash: String = "",
    val biometricLockEnabled: Boolean = false,
    val autoSurvivalOnCellular: Boolean = true,
    val autoScalingEnabled: Boolean = true,
    val gamingModeEnabled: Boolean = false,
    val gamingSensitivityPercent: Int = 100,
    val folderRedirectionEnabled: Boolean = true,
    val rdpdrFolderUri: String = "",
    val rdpdrFolderName: String = "",
    val windowsVisualEffectsEnabled: Boolean = false,
    val captureSystemKeysEnabled: Boolean = true,
    val integratedTunnelEnabled: Boolean = true,
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val GLOBAL_CAP = intPreferencesKey("global_bandwidth_cap_kbps")
        val DATA_ALERT = intPreferencesKey("data_alert_limit_mb")
        val CACHE_QUOTA = intPreferencesKey("bitmap_cache_quota_mb")
        val CACHE_ENABLED = booleanPreferencesKey("bitmap_cache_enabled")
        val OPUS_FLOOR = intPreferencesKey("opus_floor_kbps")
        val CLIPBOARD_DEMAND = booleanPreferencesKey("clipboard_on_demand_only")
        val CLIPBOARD_MODE = stringPreferencesKey("clipboard_sync_mode")
        val AUDIO_MODE = stringPreferencesKey("audio_output_mode")
        val KEY_QUEUE = booleanPreferencesKey("keystroke_queue_enabled")
        val CURSOR_ECHO = booleanPreferencesKey("local_cursor_echo_enabled")
        val SHOW_HUD = booleanPreferencesKey("show_telemetry_hud")
        val FORCE_TV = booleanPreferencesKey("force_tv_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val BIOMETRIC = booleanPreferencesKey("biometric_lock_enabled")
        val AUTO_SURVIVAL_CELL = booleanPreferencesKey("auto_survival_on_cellular")
        val AUTO_SCALING = booleanPreferencesKey("auto_scaling_enabled")
        val GAMING_MODE = booleanPreferencesKey("gaming_mode_enabled")
        val GAMING_SENS = intPreferencesKey("gaming_sensitivity_percent")
        val FOLDER_REDIRECT = booleanPreferencesKey("folder_redirection_enabled")
        val RDPDR_URI = stringPreferencesKey("rdpdr_folder_uri")
        val RDPDR_NAME = stringPreferencesKey("rdpdr_folder_name")
        val WIN_EFFECTS = booleanPreferencesKey("windows_visual_effects_enabled")
        val CAPTURE_SYS_KEYS = booleanPreferencesKey("capture_system_keys_enabled")
        val INTEGRATED_TUNNEL = booleanPreferencesKey("integrated_tunnel_enabled")
    }

    val preferences: Flow<NexoPreferences> = context.nexoDataStore.data.map { p ->
        val clipMode = runCatching {
            ClipboardSyncMode.valueOf(p[Keys.CLIPBOARD_MODE] ?: ClipboardSyncMode.ON_DEMAND.name)
        }.getOrDefault(ClipboardSyncMode.ON_DEMAND)
        val audioMode = runCatching {
            AudioOutputMode.valueOf(p[Keys.AUDIO_MODE] ?: AudioOutputMode.LOW_MONO.name)
        }.getOrDefault(AudioOutputMode.LOW_MONO)

        NexoPreferences(
            globalBandwidthCapKbps = p[Keys.GLOBAL_CAP] ?: 0,
            dataAlertLimitMb = p[Keys.DATA_ALERT] ?: 250,
            bitmapCacheQuotaMb = p[Keys.CACHE_QUOTA] ?: 512,
            bitmapCacheEnabled = p[Keys.CACHE_ENABLED] ?: true,
            opusFloorKbps = p[Keys.OPUS_FLOOR] ?: 8,
            clipboardOnDemandOnly = clipMode == ClipboardSyncMode.ON_DEMAND,
            clipboardSyncMode = clipMode,
            audioOutputMode = audioMode,
            keystrokeQueueEnabled = p[Keys.KEY_QUEUE] ?: true,
            localCursorEchoEnabled = p[Keys.CURSOR_ECHO] ?: true,
            showTelemetryHud = p[Keys.SHOW_HUD] ?: true,
            forceTvMode = p[Keys.FORCE_TV] ?: false,
            useDynamicColor = p[Keys.DYNAMIC_COLOR] ?: false,
            pinHash = p[Keys.PIN_HASH] ?: "",
            biometricLockEnabled = p[Keys.BIOMETRIC] ?: false,
            autoSurvivalOnCellular = p[Keys.AUTO_SURVIVAL_CELL] ?: true,
            autoScalingEnabled = p[Keys.AUTO_SCALING] ?: true,
            gamingModeEnabled = p[Keys.GAMING_MODE] ?: false,
            gamingSensitivityPercent = p[Keys.GAMING_SENS] ?: 100,
            folderRedirectionEnabled = p[Keys.FOLDER_REDIRECT] ?: true,
            rdpdrFolderUri = p[Keys.RDPDR_URI] ?: "",
            rdpdrFolderName = p[Keys.RDPDR_NAME] ?: "",
            windowsVisualEffectsEnabled = p[Keys.WIN_EFFECTS] ?: false,
            captureSystemKeysEnabled = p[Keys.CAPTURE_SYS_KEYS] ?: true,
            integratedTunnelEnabled = p[Keys.INTEGRATED_TUNNEL] ?: true,
        )
    }

    suspend fun updateGlobalCap(kbps: Int) = context.nexoDataStore.edit { it[Keys.GLOBAL_CAP] = kbps.coerceAtLeast(0) }
    suspend fun updateDataAlertMb(mb: Int) = context.nexoDataStore.edit { it[Keys.DATA_ALERT] = mb.coerceAtLeast(10) }
    suspend fun updateCacheQuotaMb(mb: Int) = context.nexoDataStore.edit { it[Keys.CACHE_QUOTA] = mb.coerceIn(200, 2048) }
    suspend fun updateCacheEnabled(enabled: Boolean) = context.nexoDataStore.edit { it[Keys.CACHE_ENABLED] = enabled }
    suspend fun updateOpusFloor(kbps: Int) = context.nexoDataStore.edit { it[Keys.OPUS_FLOOR] = kbps.coerceIn(8, 64) }
    suspend fun updateClipboardOnDemand(enabled: Boolean) = context.nexoDataStore.edit {
        it[Keys.CLIPBOARD_DEMAND] = enabled
        it[Keys.CLIPBOARD_MODE] = (if (enabled) ClipboardSyncMode.ON_DEMAND else ClipboardSyncMode.AUTO).name
    }
    suspend fun updateClipboardSyncMode(mode: ClipboardSyncMode) = context.nexoDataStore.edit {
        it[Keys.CLIPBOARD_MODE] = mode.name
        it[Keys.CLIPBOARD_DEMAND] = mode == ClipboardSyncMode.ON_DEMAND
    }
    suspend fun updateAudioOutputMode(mode: AudioOutputMode) = context.nexoDataStore.edit { it[Keys.AUDIO_MODE] = mode.name }
    suspend fun updateKeystrokeQueue(enabled: Boolean) = context.nexoDataStore.edit { it[Keys.KEY_QUEUE] = enabled }
    suspend fun updateLocalCursorEcho(enabled: Boolean) = context.nexoDataStore.edit { it[Keys.CURSOR_ECHO] = enabled }
    suspend fun updateShowHud(enabled: Boolean) = context.nexoDataStore.edit { it[Keys.SHOW_HUD] = enabled }
    suspend fun updateForceTvMode(enabled: Boolean) = context.nexoDataStore.edit { it[Keys.FORCE_TV] = enabled }
    suspend fun updateDynamicColor(enabled: Boolean) = context.nexoDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    suspend fun updatePinHash(hash: String) = context.nexoDataStore.edit { it[Keys.PIN_HASH] = hash }
    suspend fun updateBiometricEnabled(enabled: Boolean) = context.nexoDataStore.edit { it[Keys.BIOMETRIC] = enabled }
    suspend fun updateAutoSurvivalCellular(enabled: Boolean) = context.nexoDataStore.edit { it[Keys.AUTO_SURVIVAL_CELL] = enabled }
    suspend fun updateAutoScaling(enabled: Boolean) = context.nexoDataStore.edit { it[Keys.AUTO_SCALING] = enabled }
    suspend fun updateGamingMode(enabled: Boolean) = context.nexoDataStore.edit { it[Keys.GAMING_MODE] = enabled }
    suspend fun updateGamingSensitivity(percent: Int) = context.nexoDataStore.edit { it[Keys.GAMING_SENS] = percent.coerceIn(30, 300) }
    suspend fun updateFolderRedirection(enabled: Boolean) = context.nexoDataStore.edit { it[Keys.FOLDER_REDIRECT] = enabled }
    suspend fun updateRdpdrFolder(uri: String, name: String) = context.nexoDataStore.edit {
        it[Keys.RDPDR_URI] = uri
        it[Keys.RDPDR_NAME] = name
    }
    suspend fun updateWindowsVisualEffects(enabled: Boolean) = context.nexoDataStore.edit { it[Keys.WIN_EFFECTS] = enabled }
    suspend fun updateCaptureSystemKeys(enabled: Boolean) = context.nexoDataStore.edit { it[Keys.CAPTURE_SYS_KEYS] = enabled }
    suspend fun updateIntegratedTunnel(enabled: Boolean) = context.nexoDataStore.edit { it[Keys.INTEGRATED_TUNNEL] = enabled }
}
