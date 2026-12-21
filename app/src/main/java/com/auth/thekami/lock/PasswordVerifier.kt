package com.auth.thekami.lock

import com.auth.thekami.security.PasswordKdf
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/** An app-lock verifier, not the vault key or a recovery credential. */
object PasswordVerifier {
    private const val SaltBytes = 16

    fun create(password: CharArray): String {
        require(password.size in 8..256)
        val salt = ByteArray(SaltBytes).also(SecureRandom()::nextBytes)
        val verifier = PasswordKdf.derive(password, salt)
        return try { "1:" + Base64.getEncoder().encodeToString(salt + verifier) }
        finally { verifier.fill(0) }
    }

    fun matches(password: CharArray, stored: String): Boolean {
        if (password.size !in 8..256 || !stored.startsWith("1:")) return false
        val parts = try { Base64.getDecoder().decode(stored.substring(2)) }
        catch (_: IllegalArgumentException) { return false }
        if (parts.size != SaltBytes + 32) return false
        val expected = parts.copyOfRange(SaltBytes, parts.size)
        val actual = PasswordKdf.derive(password, parts.copyOf(SaltBytes))
        return try { MessageDigest.isEqual(actual, expected) }
        finally { actual.fill(0); expected.fill(0); parts.fill(0) }
    }
}
