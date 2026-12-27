package com.example.core.security

import android.util.Base64
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Codificador/decodificador para respaldos cifrados .rdpx protegidos por contraseña.
 * Formato binario: MAGIC("RDPX1") + salt(16B) + iv(12B) + AES-256-GCM(ciphertext + tag).
 */
object RdpxBackupCodec {
    private val MAGIC = "RDPX1".toByteArray(Charsets.US_ASCII)
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val PBKDF2_ITERATIONS = 100_000

    fun encryptToRdpxBase64(jsonPayload: String, passphrase: String): String {
        require(passphrase.length >= 4) { "La contraseña debe tener al menos 4 caracteres" }
        val rng = SecureRandom()
        val salt = ByteArray(SALT_LEN).also(rng::nextBytes)
        val iv = ByteArray(IV_LEN).also(rng::nextBytes)
        val key = deriveKey(passphrase, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val cipherBytes = cipher.doFinal(jsonPayload.toByteArray(Charsets.UTF_8))

        val out = ByteArray(MAGIC.size + SALT_LEN + IV_LEN + cipherBytes.size)
        var pos = 0
        System.arraycopy(MAGIC, 0, out, pos, MAGIC.size); pos += MAGIC.size
        System.arraycopy(salt, 0, out, pos, SALT_LEN); pos += SALT_LEN
        System.arraycopy(iv, 0, out, pos, IV_LEN); pos += IV_LEN
        System.arraycopy(cipherBytes, 0, out, pos, cipherBytes.size)
        return Base64.encodeToString(out, Base64.NO_WRAP)
    }

    fun decryptFromRdpxBase64(encoded: String, passphrase: String): Result<String> = runCatching {
        val raw = Base64.decode(encoded.trim(), Base64.NO_WRAP)
        require(raw.size > MAGIC.size + SALT_LEN + IV_LEN + 16) { "Archivo .rdpx inválido o truncado" }
        val header = raw.copyOfRange(0, MAGIC.size)
        require(header.contentEquals(MAGIC)) { "Cabecera .rdpx no reconocida" }

        val saltStart = MAGIC.size
        val ivStart = saltStart + SALT_LEN
        val dataStart = ivStart + IV_LEN
        val salt = raw.copyOfRange(saltStart, ivStart)
        val iv = raw.copyOfRange(ivStart, dataStart)
        val cipherBytes = raw.copyOfRange(dataStart, raw.size)

        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        val bytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }
}
