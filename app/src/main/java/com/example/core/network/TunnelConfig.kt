package com.example.core.network

enum class TunnelType(val displayName: String, val badge: String, val defaultPort: Int) {
    NONE("Directo (Sin túnel)", "DIRECTO", 3389),
    SSH("Túnel SSH (CGNAT)", "SSH", 22),
    WIREGUARD("WireGuard VPN", "WG", 51820),
    TAILSCALE("Tailscale Mesh", "TS", 41641),
    SOCKS5("Proxy SOCKS5", "SOCKS5", 1080),
    HTTP_PROXY("Proxy HTTP CONNECT", "HTTP", 8080),
}

enum class NetworkProfilePreset(val displayName: String, val defaultCapKbps: Int) {
    AUTO("Automático (Adaptativo)", 0),
    LAN("LAN / Fibra (Sin límite)", 0),
    CELLULAR_4G("4G Estable (1500 kbps)", 1500),
    WEAK_3G("3G / Inestable (500 kbps)", 500),
    SURVIVAL_2G("2G Supervivencia (200 kbps)", 200),
}

enum class TargetOsKind(val displayName: String, val shortBadge: String) {
    WINDOWS("Windows 10/11 / Server", "WIN"),
    WINDOWS_365("Windows 365 Cloud PC", "W365"),
    LINUX_XRDP("Linux (xRDP)", "LINUX"),
}
