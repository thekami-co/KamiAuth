package tech.thekami.kamiauth.backup.domain

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject

private const val TRANSFORMATION = "AES/GCM/NoPadding"
private const val GCM_TAG_LENGTH_BITS = 128
private const val GCM_IV_LENGTH_BYTES = 12

/**
 * AES-256-GCM encryption for backup payloads using a recovery-key-derived
 * [SecretKey]. Deliberately separate from core:crypto's Keystore-bound
 * cipher: a Keystore key can never leave the device it was generated on,
 * which would make restoring a backup on a new device impossible. This
 * cipher's key exists transiently in memory only, derived on demand from
 * the recovery key, and is discarded immediately after use.
 */
class BackupCipher @Inject constructor() {

    private val secureRandom = SecureRandom()

    fun encrypt(plaintext: ByteArray, key: SecretKey): BackupResult<ByteArray> {
        return try {
            val iv = ByteArray(GCM_IV_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            val ciphertext = cipher.doFinal(plaintext)
            BackupResult.Success(iv + ciphertext)
        } catch (e: Exception) {
            BackupResult.Failure(BackupError.Unknown(e))
        }
    }

    fun decrypt(payload: ByteArray, key: SecretKey): BackupResult<ByteArray> {
        if (payload.size <= GCM_IV_LENGTH_BYTES) {
            return BackupResult.Failure(BackupError.DecryptionFailed)
        }
        return try {
            val iv = payload.copyOfRange(0, GCM_IV_LENGTH_BYTES)
            val ciphertext = payload.copyOfRange(GCM_IV_LENGTH_BYTES, payload.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            BackupResult.Success(cipher.doFinal(ciphertext))
        } catch (e: Exception) {
            // A wrong recovery key produces a wrong AES key, which GCM's
            // authentication tag check rejects as this generic failure —
            // this is expected, not a bug, and is exactly why AEAD is used.
            BackupResult.Failure(BackupError.DecryptionFailed)
        }
    }
}
