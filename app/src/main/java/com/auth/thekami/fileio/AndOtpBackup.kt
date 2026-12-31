package com.auth.thekami.fileio

import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** andOTP binary backups are not self-identifying. Only attempted after explicit format selection. */
internal object AndOtpBackup {
    fun hasCurrentHeader(bytes: ByteArray) = bytes.size >= 44 && ByteBuffer.wrap(bytes).int in 1..2_000_000

    // Legacy backups start with a random nonce, which may also look like a round count.
    fun decryptDetected(bytes: ByteArray, password: CharArray): ByteArray {
        if (hasCurrentHeader(bytes)) {
            try { return decrypt(bytes, password, legacy = false) }
            catch (_: javax.crypto.BadPaddingException) { /* Require a valid legacy GCM tag below. */ }
        }
        return decrypt(bytes, password, legacy = true)
    }

    fun decrypt(bytes: ByteArray, password: CharArray, legacy: Boolean): ByteArray {
        val offset = if (legacy) 0 else 16
        require(bytes.size in (offset + 28)..KamiBackup.MaxBytes)
        val key = if (legacy) {
            val buffer = Charsets.UTF_8.encode(CharBuffer.wrap(password))
            try {
                MessageDigest.getInstance("SHA-256").run { update(buffer); digest() }
            } finally { if (buffer.hasArray()) buffer.array().fill(0) }
        } else {
            val rounds = ByteBuffer.wrap(bytes).int
            if (rounds !in 1..2_000_000) throw ImportFailure("Unsupported andOTP iteration count or wrong file version")
            val spec = PBEKeySpec(password, bytes.copyOfRange(4, 16), rounds, 256)
            try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded }
            finally { spec.clearPassword() }
        }
        return try {
            Cipher.getInstance("AES/GCM/NoPadding").run {
                init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, bytes, offset, 12))
                doFinal(bytes, offset + 12, bytes.size - offset - 12)
            }
        } finally { key.fill(0) }
    }
}
