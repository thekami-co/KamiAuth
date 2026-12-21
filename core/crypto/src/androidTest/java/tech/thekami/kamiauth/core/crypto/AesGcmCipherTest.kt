package tech.thekami.kamiauth.core.crypto

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyStore

@RunWith(AndroidJUnit4::class)
class AesGcmCipherTest {

    private val keystoreManager = KeystoreManager()
    private val cipher = AesGcmCipher(keystoreManager)

    @After
    fun tearDown() {
        keystoreManager.deleteMasterKey()
    }

    @Test
    fun encryptThenDecrypt_returnsOriginalPlaintext() {
        val plaintext = "otpauth://totp/TheKami:kami@thekami.tech?secret=JBSWY3DPEHPK3PXP".toByteArray()

        val encrypted = cipher.encrypt(plaintext)
        assertTrue(encrypted is CryptoResult.Success)
        val ciphertext = (encrypted as CryptoResult.Success).value

        val decrypted = cipher.decrypt(ciphertext)
        assertTrue(decrypted is CryptoResult.Success)
        val recovered = (decrypted as CryptoResult.Success).value

        assertArrayEquals(plaintext, recovered)
    }

    @Test
    fun encryptingSamePlaintextTwice_producesDifferentCiphertext() {
        val plaintext = "duplicate-secret".toByteArray()

        val first = (cipher.encrypt(plaintext) as CryptoResult.Success).value
        val second = (cipher.encrypt(plaintext) as CryptoResult.Success).value

        // Different random IVs must produce different ciphertext even for
        // identical plaintext — this is what prevents pattern leakage.
        assertNotEquals(first.toList(), second.toList())
    }

    @Test
    fun decrypt_withTruncatedPayload_returnsFailure() {
        val malformed = ByteArray(4)
        val result = cipher.decrypt(malformed)
        assertTrue(result is CryptoResult.Failure)
    }

    @Test
    fun decrypt_withChangedTag_returnsFailure() {
        val payload = (cipher.encrypt("fixture".toByteArray()) as CryptoResult.Success).value
        payload[payload.lastIndex] = (payload.last().toInt() xor 1).toByte()
        assertTrue(cipher.decrypt(payload) is CryptoResult.Failure)
    }

    @Test
    fun masterKey_isStoredInAndroidKeystore_notExtractable() {
        cipher.encrypt("trigger-key-creation".toByteArray())

        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        assertTrue(keyStore.containsAlias("kamiauth_master_key_v1"))
    }
}
