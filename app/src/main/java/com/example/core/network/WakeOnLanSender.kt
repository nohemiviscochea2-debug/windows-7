package com.example.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * Envío real de Magic Packet Wake-on-LAN (UDP broadcast puertos 9 y 7).
 */
object WakeOnLanSender {

    sealed interface WolResult {
        data class Sent(val macNormalized: String, val broadcastAddress: String, val port: Int) : WolResult
        data class Failed(val reason: String) : WolResult
    }

    suspend fun sendMagicPacket(
        macAddress: String,
        broadcastIp: String = "255.255.255.255",
        port: Int = 9,
    ): WolResult = withContext(Dispatchers.IO) {
        val macBytes = parseMac(macAddress)
            ?: return@withContext WolResult.Failed("Dirección MAC inválida (usa formato AA:BB:CC:DD:EE:FF)")

        val packetBytes = ByteArray(6 + 16 * macBytes.size)
        for (i in 0 until 6) {
            packetBytes[i] = 0xFF.toByte()
        }
        var offset = 6
        repeat(16) {
            System.arraycopy(macBytes, 0, packetBytes, offset, macBytes.size)
            offset += macBytes.size
        }

        val targetIp = broadcastIp.trim().ifEmpty { "255.255.255.255" }
        val normalized = macBytes.joinToString(":") { "%02X".format(it) }

        return@withContext runCatching {
            val address = InetAddress.getByName(targetIp)
            DatagramSocket().use { socket ->
                socket.broadcast = true
                val packet = DatagramPacket(packetBytes, packetBytes.size, address, port)
                socket.send(packet)
            }
            WolResult.Sent(normalized, targetIp, port)
        }.getOrElse { ex ->
            WolResult.Failed(ex.localizedMessage ?: "Error enviando paquete WoL")
        }
    }

    private fun parseMac(input: String): ByteArray? {
        val clean = input.trim().replace(":", "").replace("-", "").replace(".", "")
        if (clean.length != 12) return null
        return runCatching {
            ByteArray(6) { idx ->
                clean.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
            }
        }.getOrNull()
    }
}
