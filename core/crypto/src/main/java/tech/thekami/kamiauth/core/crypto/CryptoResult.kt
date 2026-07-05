package tech.thekami.kamiauth.core.crypto

/**
 * Typed outcome of a cryptographic operation. Callers must handle both
 * branches explicitly — no exceptions leak across the crypto boundary.
 */
sealed interface CryptoResult<out T> {
    data class Success<T>(val value: T) : CryptoResult<T>
    data class Failure(val error: CryptoError) : CryptoResult<Nothing>
}

sealed class CryptoError(val message: String) {
    data object KeyNotFound : CryptoError("Keystore key not found")
    data object KeyGenerationFailed : CryptoError("Failed to generate Keystore key")
    data class EncryptionFailed(val cause: Throwable) :
        CryptoError("Encryption failed: ${cause.message}")
    data class DecryptionFailed(val cause: Throwable) :
        CryptoError("Decryption failed: ${cause.message}")
    data object InvalidCiphertextFormat : CryptoError("Ciphertext blob is malformed")
}

inline fun <T, R> CryptoResult<T>.map(transform: (T) -> R): CryptoResult<R> = when (this) {
    is CryptoResult.Success -> CryptoResult.Success(transform(value))
    is CryptoResult.Failure -> this
}

inline fun <T> CryptoResult<T>.onSuccess(action: (T) -> Unit): CryptoResult<T> {
    if (this is CryptoResult.Success) action(value)
    return this
}

inline fun <T> CryptoResult<T>.onFailure(action: (CryptoError) -> Unit): CryptoResult<T> {
    if (this is CryptoResult.Failure) action(error)
    return this
}
