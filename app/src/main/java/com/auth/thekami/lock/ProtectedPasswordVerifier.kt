package com.auth.thekami.lock

import java.util.Base64
import javax.inject.Inject
import tech.thekami.kamiauth.core.crypto.AesGcmCipher
import tech.thekami.kamiauth.core.crypto.CryptoResult

/** New verifiers are sealed to this installation. Existing v1 values remain readable. */
class ProtectedPasswordVerifier @Inject constructor(private val cipher: AesGcmCipher) {
    fun create(password: CharArray): String {
        val plaintext = PasswordVerifier.create(password).toByteArray(Charsets.UTF_8)
        try {
            val encrypted = (cipher.encrypt(plaintext) as? CryptoResult.Success)?.value
                ?: throw java.security.GeneralSecurityException("Couldn't protect app password")
            return "2:" + Base64.getEncoder().encodeToString(encrypted)
        } finally { plaintext.fill(0) }
    }

    fun matches(password: CharArray, stored: String): Boolean {
        if (stored.startsWith("1:")) return PasswordVerifier.matches(password, stored)
        if (!stored.startsWith("2:") || stored.length > 512) return false
        val encrypted = try { Base64.getDecoder().decode(stored.substring(2)) }
        catch (_: IllegalArgumentException) { return false }
        val plaintext = (cipher.decrypt(encrypted) as? CryptoResult.Success)?.value ?: return false
        return try { PasswordVerifier.matches(password, plaintext.toString(Charsets.UTF_8)) }
        finally { plaintext.fill(0) }
    }
}
