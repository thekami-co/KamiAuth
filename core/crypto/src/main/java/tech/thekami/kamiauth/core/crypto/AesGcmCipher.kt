package tech.thekami.kamiauth.core.crypto

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

private const val TRANSFORMATION = "AES/GCM/NoPadding"
private const val GCM_TAG_LENGTH_BITS = 128
private const val GCM_IV_LENGTH_BYTES = 12

/**
 * AES-256-GCM authenticated encryption backed by the Keystore master key.
 *
 * Output format: [12-byte IV] + [ciphertext || 16-byte GCM tag], base64-free —
 * callers persist the raw ByteArray. The IV is generated fresh per call via
 * [SecureRandom] and is safe to store alongside the ciphertext because GCM's
 * security depends on IV+key uniqueness, not IV secrecy.
 */
@Singleton
class AesGcmCipher @Inject constructor(
    private val keystoreManager: KeystoreManager
) {

    private val secureRandom = SecureRandom()

    fun encrypt(plaintext: ByteArray): CryptoResult<ByteArray> {
        val keyResult = keystoreManager.getOrCreateMasterKey()
        if (keyResult is CryptoResult.Failure) return keyResult

        val key = (keyResult as CryptoResult.Success).value

        return try {
            val iv = ByteArray(GCM_IV_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))

            val ciphertext = cipher.doFinal(plaintext)
            CryptoResult.Success(iv + ciphertext)
        } catch (e: Exception) {
            CryptoResult.Failure(CryptoError.EncryptionFailed(e))
        }
    }

    fun decrypt(payload: ByteArray): CryptoResult<ByteArray> {
        if (payload.size <= GCM_IV_LENGTH_BYTES) {
            return CryptoResult.Failure(CryptoError.InvalidCiphertextFormat)
        }

        val keyResult = keystoreManager.getOrCreateMasterKey()
        if (keyResult is CryptoResult.Failure) return keyResult

        val key = (keyResult as CryptoResult.Success).value

        return try {
            val iv = payload.copyOfRange(0, GCM_IV_LENGTH_BYTES)
            val ciphertext = payload.copyOfRange(GCM_IV_LENGTH_BYTES, payload.size)

            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))

            CryptoResult.Success(cipher.doFinal(ciphertext))
        } catch (e: Exception) {
            CryptoResult.Failure(CryptoError.DecryptionFailed(e))
        }
    }
}
