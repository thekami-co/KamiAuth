package tech.thekami.kamiauth.backup.domain

import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.crypto.SecretKey

/** OWASP-recommended minimum for PBKDF2-HMAC-SHA256 as of 2024/2025 guidance. */
const val BACKUP_KDF_ITERATIONS = 210_000
private const val SALT_BYTES = 16
private const val DERIVED_KEY_BITS = 256
private const val ALGORITHM = "PBKDF2WithHmacSHA256"

/**
 * Derives the AES-256 backup encryption key from the signed-in user's
 * Firebase uid and a per-account salt. Using the uid (rather than a
 * separate secret the user must remember) means backup and restore work
 * automatically on any device the user is signed into — the trade-off is
 * that this key could in principle be reconstructed by anyone with access
 * to both the uid and the salt (both stored in Firestore), which is why
 * Firestore Security Rules restricting reads to the owning uid are the
 * actual access boundary here, not secrecy of the key material itself.
 */
class BackupKeyDerivation @Inject constructor() {

    fun generateSalt(): ByteArray = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }

    fun deriveKey(uid: String, salt: ByteArray, iterations: Int = BACKUP_KDF_ITERATIONS): SecretKey {
        val factory = SecretKeyFactory.getInstance(ALGORITHM)
        val spec = PBEKeySpec(uid.toCharArray(), salt, iterations, DERIVED_KEY_BITS)
        val keyBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }
}
