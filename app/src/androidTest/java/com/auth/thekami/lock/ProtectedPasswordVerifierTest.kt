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
