package tech.thekami.kamiauth.storage.domain

sealed interface StorageResult<out T> {
    data class Success<T>(val value: T) : StorageResult<T>
    data class Failure(val error: StorageError) : StorageResult<Nothing>
}

sealed class StorageError(val message: String) {
    data object EncryptionFailed : StorageError("Failed to encrypt account secret")
    data object DecryptionFailed : StorageError("Failed to decrypt a stored account")
    data object InvalidOtpAuthUri : StorageError("QR code or link is not a valid otpauth:// entry")
    data object InvalidSecret : StorageError("Secret key is not valid Base32")
    data object InvalidAccountName : StorageError("Account name cannot be empty")
    data object InvalidDetails : StorageError("Notes can contain up to 2,048 characters and each of up to 20 tags can contain 40 characters")
    data object AccountNotFound : StorageError("Account not found")
    data object DuplicateAccount : StorageError("This account is already in your vault")
    data object VaultUnavailable : StorageError("Some entries cannot be read. Your data has not been deleted.")
    data object WriteFailed : StorageError("Couldn't update the local vault")
}
