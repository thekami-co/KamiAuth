package tech.thekami.kamiauth.auth.domain

/**
 * Typed outcome for every auth operation. No FirebaseAuthException or any
 * other framework exception ever escapes past the repository boundary.
 */
sealed interface AuthResult<out T> {
    data class Success<T>(val value: T) : AuthResult<T>
    data class Failure(val error: AuthError) : AuthResult<Nothing>
}

sealed class AuthError(val message: String) {
    data object InvalidEmail : AuthError("Email address is not valid")
    data object WeakPassword : AuthError("Password must be at least 8 characters")
    data object EmailAlreadyInUse : AuthError("An account already exists with this email")
    data object UserNotFound : AuthError("No account found with this email")
    data object WrongPassword : AuthError("Incorrect password")
    data object NetworkError : AuthError("Network error, please check your connection")
    data object GoogleSignInCancelled : AuthError("Google sign-in was cancelled")
    data object GoogleSignInFailed : AuthError("Google sign-in failed")
    data object NoCredentialAvailable : AuthError("No Google account available on this device")
    data object GithubSignInCancelled : AuthError("GitHub sign-in was cancelled")
    data object GithubSignInFailed : AuthError("GitHub sign-in failed")
    data object AccountExistsWithDifferentCredential :
        AuthError("An account already exists with the same email using a different sign-in method")
    data class Unknown(val cause: Throwable) : AuthError("Unexpected error: ${cause.message}")
}

inline fun <T, R> AuthResult<T>.map(transform: (T) -> R): AuthResult<R> = when (this) {
    is AuthResult.Success -> AuthResult.Success(transform(value))
    is AuthResult.Failure -> this
}

inline fun <T> AuthResult<T>.onSuccess(action: (T) -> Unit): AuthResult<T> {
    if (this is AuthResult.Success) action(value)
    return this
}

inline fun <T> AuthResult<T>.onFailure(action: (AuthError) -> Unit): AuthResult<T> {
    if (this is AuthResult.Failure) action(error)
    return this
}
