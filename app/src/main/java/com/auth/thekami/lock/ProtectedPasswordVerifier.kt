package com.auth.thekami.lock

import java.util.Base64
import javax.inject.Inject
import tech.thekami.kamiauth.core.crypto.AesGcmCipher
import tech.thekami.kamiauth.core.crypto.CryptoResult

/** New verifiers are sealed to this installation. Existing v1 values remain readable. */
class ProtectedPasswordVerifier @Inject constructor(private val cipher: AesGcmCipher) {
    // Separate PIN inputs from passwords without relaxing password or backup length rules.
    private fun pinInput(pin: String): CharArray {
        require(pin.length in listOf(4, 6) && pin.all { it in '0'..'9' })
        return "KamiAuth:PIN:v1:".toCharArray() + pin.toCharArray()
    }

    fun createPin(pin: String): String {
        val input = pinInput(pin)
        return try { "pin:" + create(input) } finally { input.fill('\u0000') }
    }

    fun matchesPin(pin: String, stored: String): Boolean {
        if (!stored.startsWith("pin:2:")) return false
        val input = pinInput(pin)
        return try { matches(input, stored.removePrefix("pin:")) } finally { input.fill('\u0000') }
    }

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
