package tech.thekami.kamiauth.backup.domain

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCipherTest {

    private val keyDerivation = BackupKeyDerivation()
    private val cipher = BackupCipher()

    @Test
    fun encryptThenDecrypt_withCorrectKey_returnsOriginalPlaintext() {
        val salt = keyDerivation.generateSalt()
        val key = keyDerivation.deriveKey("correct recovery key", salt, iterations = 10_000)
        val plaintext = "otpauth://totp/TheKami:kami@thekami.tech?secret=JBSWY3DPEHPK3PXP".toByteArray()

        val encrypted = cipher.encrypt(plaintext, key)
        assertTrue(encrypted is BackupResult.Success)
        val ciphertext = (encrypted as BackupResult.Success).value

        val decrypted = cipher.decrypt(ciphertext, key)
        assertTrue(decrypted is BackupResult.Success)
        assertArrayEquals(plaintext, (decrypted as BackupResult.Success).value)
    }

    @Test
    fun decrypt_withWrongRecoveryKey_fails() {
        val salt = keyDerivation.generateSalt()
        val correctKey = keyDerivation.deriveKey("correct recovery key", salt, iterations = 10_000)
        val wrongKey = keyDerivation.deriveKey("wrong recovery key", salt, iterations = 10_000)

        val plaintext = "sensitive-secret".toByteArray()
        val encrypted = (cipher.encrypt(plaintext, correctKey) as BackupResult.Success).value

        val decrypted = cipher.decrypt(encrypted, wrongKey)
        assertTrue(decrypted is BackupResult.Failure)
    }
}
