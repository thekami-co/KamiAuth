package com.auth.thekami.lock

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import tech.thekami.kamiauth.core.crypto.AesGcmCipher
import tech.thekami.kamiauth.core.crypto.KeystoreManager

@RunWith(AndroidJUnit4::class)
class ProtectedPasswordVerifierTest {
    @Test fun pinKeepsLeadingZerosAndIsSeparateFromPasswordCredentials() {
        val verifier = ProtectedPasswordVerifier(AesGcmCipher(KeystoreManager()))
        for (pin in listOf("0123", "000123")) {
            val stored = verifier.createPin(pin)
            assertTrue(verifier.matchesPin(pin, stored))
            assertFalse(verifier.matchesPin(if (pin.length == 4) "000123" else "0123", stored))
            assertFalse(verifier.matches("fixture password".toCharArray(), stored))
        }
        for (bad in listOf("", "12345", "abcd", "1234567")) {
            assertTrue(runCatching { verifier.createPin(bad) }.exceptionOrNull() is IllegalArgumentException)
        }
    }

    @Test fun protectedVerifierAndLegacyVerifierBothRequireTheCorrectPassword() {
        val verifier = ProtectedPasswordVerifier(AesGcmCipher(KeystoreManager()))
        val secret = "fixture password".toCharArray()
        try {
            val protected = verifier.create(secret)
            assertTrue(protected.startsWith("2:"))
            assertTrue(verifier.matches(secret, protected))
            assertFalse(verifier.matches("incorrect".toCharArray(), protected))
            assertFalse(verifier.matches(secret, "2:invalid"))
            assertTrue(verifier.matches(secret, PasswordVerifier.create(secret)))
        } finally { secret.fill('\u0000') }
    }
}
