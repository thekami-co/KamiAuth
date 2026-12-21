package com.auth.thekami.fileio

import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Read-only compatibility for the 2FAS v4 servicesEncrypted envelope. */
internal object TwoFasBackup {
    fun decrypt(encoded: String, password: CharArray): ByteArray {
        require(password.size in 1..256)
        val parts = encoded.split(':', limit = 4)
        require(parts.size == 3)
        val decoder = Base64.getDecoder()
        val ciphertext = decoder.decode(parts[0])
        val salt = decoder.decode(parts[1])
        val nonce = decoder.decode(parts[2])
        require(ciphertext.size >= 16 && salt.size in 8..64 && nonce.size == 12)
        val spec = PBEKeySpec(password, salt, 10_000, 256)
        val bytes = try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
        finally { spec.clearPassword() }
        return try {
            Cipher.getInstance("AES/GCM/NoPadding").run {
                init(Cipher.DECRYPT_MODE, SecretKeySpec(bytes, "AES"), GCMParameterSpec(128, nonce))
                doFinal(ciphertext)
            }
        } finally { bytes.fill(0) }
    }
}
