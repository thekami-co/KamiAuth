package tech.thekami.kamiauth.backup.domain

sealed interface BackupResult<out T> {
    data class Success<T>(val value: T) : BackupResult<T>
    data class Failure(val error: BackupError) : BackupResult<Nothing>
}

sealed class BackupError(val message: String) {
    data object BackupNotEnabled : BackupError("Cloud backup has not been set up for this account")
    data object BackupAlreadyEnabled : BackupError("Cloud backup is already enabled for this account")
    data object InvalidRecoveryKey : BackupError("Recovery key is invalid or does not match this backup")
    data object DecryptionFailed : BackupError("Failed to decrypt backup — recovery key may be incorrect")
    data object NetworkError : BackupError("Network error, please check your connection")
    data object NotAuthenticated : BackupError("User must be signed in to use cloud backup")
    data class Unknown(val cause: Throwable) : BackupError("Unexpected error: ${cause.message}")
}

inline fun <T, R> BackupResult<T>.map(transform: (T) -> R): BackupResult<R> = when (this) {
    is BackupResult.Success -> BackupResult.Success(transform(value))
    is BackupResult.Failure -> this
}
