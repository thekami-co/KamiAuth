package tech.thekami.kamiauth.core.crypto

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
 * callers persist the raw ByteArray. Android Keystore generates the IV when
 * initializing encryption; do not supply a caller-generated IV for this key.
 */
@Singleton
class AesGcmCipher @Inject constructor(
    private val keystoreManager: KeystoreManager
) {

    fun encrypt(plaintext: ByteArray): CryptoResult<ByteArray> {
        val keyResult = keystoreManager.getOrCreateMasterKey()
        if (keyResult is CryptoResult.Failure) return keyResult

        val key = (keyResult as CryptoResult.Success).value

        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val params = cipher.parameters.getParameterSpec(GCMParameterSpec::class.java)
            check(params.iv.size == GCM_IV_LENGTH_BYTES && params.tLen == GCM_TAG_LENGTH_BITS)
            val ciphertext = cipher.doFinal(plaintext)
            CryptoResult.Success(params.iv + ciphertext)
        } catch (e: Exception) {
            CryptoResult.Failure(CryptoError.EncryptionFailed(e))
        }
    }

    fun decrypt(payload: ByteArray): CryptoResult<ByteArray> {
        if (payload.size < GCM_IV_LENGTH_BYTES + GCM_TAG_LENGTH_BITS / 8) {
            return CryptoResult.Failure(CryptoError.InvalidCiphertextFormat)
        }

        val keyResult = keystoreManager.getMasterKey()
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
