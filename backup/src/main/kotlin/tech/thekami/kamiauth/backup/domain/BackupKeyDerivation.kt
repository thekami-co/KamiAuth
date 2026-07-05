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
 * Derives the AES-256 backup encryption key from a user's [RecoveryKey] and
 * a per-account salt. The salt is not secret and is safe to store in
 * Firestore — PBKDF2's cost factor is what makes brute-forcing infeasible,
 * not the salt's secrecy.
 */
class BackupKeyDerivation @Inject constructor() {

    fun generateSalt(): ByteArray = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }

    fun deriveKey(recoveryKeyNormalized: String, salt: ByteArray, iterations: Int = BACKUP_KDF_ITERATIONS): SecretKey {
        val factory = SecretKeyFactory.getInstance(ALGORITHM)
        val spec = PBEKeySpec(recoveryKeyNormalized.toCharArray(), salt, iterations, DERIVED_KEY_BITS)
        val keyBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }
}
