package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "connection_profiles")
data class ConnectionProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val host: String,
    val port: Int = 3389,
    val username: String = "",
    val domain: String = "",
    val encryptedPassword: String = "",
    val osKind: String = "WINDOWS",           // WINDOWS | WINDOWS_365 | LINUX_XRDP
    val remoteAppExe: String = "",
    val tunnelType: String = "NONE",         // NONE | SSH | WIREGUARD | TAILSCALE | SOCKS5 | HTTP_PROXY
    val tunnelEndpoint: String = "",
    val wolMacAddress: String = "",
    val wolBroadcastIp: String = "255.255.255.255",
    val networkPreset: String = "AUTO",      // AUTO | LAN | CELLULAR_4G | WEAK_3G | SURVIVAL_2G
    val bandwidthCapKbps: Int = 0,
    val preferResolutionWidth: Int = 1280,
    val preferResolutionHeight: Int = 720,
    val preferColorDepthBpp: Int = 32,
    val useHardwareCodec: Boolean = true,
    val crispTextGrayscale: Boolean = false,
    val lastConnectedAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "macros")
data class MacroEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val keySequence: String,   // Ej. "CTRL+ALT+DEL", "CTRL+SHIFT+ESC", "WIN+L"
    val description: String = "",
    val category: String = "SISTEMA",
    val isBuiltIn: Boolean = false,
)

@Entity(tableName = "session_history")
data class SessionHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val profileName: String,
    val host: String,
    val startedAt: Long,
    val endedAt: Long,
    val totalBytes: Long,
    val averageRttMs: Int,
    val finalTier: String,
    val transport: String,
)
