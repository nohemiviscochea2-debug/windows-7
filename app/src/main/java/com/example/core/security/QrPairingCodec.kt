package com.example.core.security

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import org.json.JSONObject
import java.security.SecureRandom

data class TvPairingPayload(
    val host: String,
    val port: Int,
    val username: String,
    val password: String,
    val networkProfile: String,
    val tunnelType: String,
    val label: String,
)

/**
 * Genera códigos QR reales escaneables (ZXing) y empaqueta/desempaqueta credenciales cifradas
 * con clave de sesión efímera para emparejar Android TV sin escribir contraseñas con el D-Pad.
 */
object QrPairingCodec {

    fun generateSessionPinCode(): String {
        val rng = SecureRandom()
        val num = 100000 + rng.nextInt(900000)
        return num.toString()
    }

    fun encodeEncryptedPairingPacket(payload: TvPairingPayload, pinCode: String): String {
        val json = JSONObject().apply {
            put("v", 1)
            put("h", payload.host)
            put("p", payload.port)
            put("u", payload.username)
            put("pw", payload.password)
            put("np", payload.networkProfile)
            put("tt", payload.tunnelType)
            put("lb", payload.label)
        }.toString()
        return RdpxBackupCodec.encryptToRdpxBase64(json, "NEXO-TV-$pinCode")
    }

    fun decodeEncryptedPairingPacket(packetBase64: String, pinCode: String): Result<TvPairingPayload> =
        RdpxBackupCodec.decryptFromRdpxBase64(packetBase64, "NEXO-TV-$pinCode").mapCatching { jsonStr ->
            val obj = JSONObject(jsonStr)
            TvPairingPayload(
                host = obj.getString("h"),
                port = obj.optInt("p", 3389),
                username = obj.optString("u", ""),
                password = obj.optString("pw", ""),
                networkProfile = obj.optString("np", "AUTO"),
                tunnelType = obj.optString("tt", "NONE"),
                label = obj.optString("lb", obj.getString("h")),
            )
        }

    fun renderQrBitmap(content: String, sizePx: Int = 512): Bitmap {
        val hints = mapOf(
            EncodeHintType.MARGIN to 1,
            EncodeHintType.CHARACTER_SET to "UTF-8",
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val pixels = IntArray(sizePx * sizePx)
        for (y in 0 until sizePx) {
            val offset = y * sizePx
            for (x in 0 until sizePx) {
                pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        }
    }
}
