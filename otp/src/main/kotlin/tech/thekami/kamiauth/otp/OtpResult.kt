package tech.thekami.kamiauth.otp

/**
 * Typed outcome for every OTP operation in this module. No exception ever
 * escapes a generator or parser — callers pattern-match exhaustively.
 */
sealed interface OtpResult<out T> {
    data class Success<T>(val value: T) : OtpResult<T>
    data class Failure(val error: OtpError) : OtpResult<Nothing>
}

sealed class OtpError(val message: String) {
    data object InvalidSecret : OtpError("Secret is empty or not valid Base32")
    data object InvalidDigits : OtpError("Digits must be between 6 and 10")
    data object InvalidPeriod : OtpError("TOTP period must be a positive number of seconds")
    data object InvalidUri : OtpError("otpauth URI is malformed")
    data object IssuerMismatch : OtpError("The service names in this setup link disagree. Check the original service before adding it.")
    data object MissingSecret : OtpError("otpauth URI is missing the 'secret' parameter")
    data object MissingCounter : OtpError("HOTP otpauth URI is missing the 'counter' parameter")
    data class GenerationFailed(val cause: Throwable) :
        OtpError("Code generation failed: ${cause.message}")
}

inline fun <T, R> OtpResult<T>.map(transform: (T) -> R): OtpResult<R> = when (this) {
    is OtpResult.Success -> OtpResult.Success(transform(value))
    is OtpResult.Failure -> this
}

inline fun <T> OtpResult<T>.onSuccess(action: (T) -> Unit): OtpResult<T> {
    if (this is OtpResult.Success) action(value)
    return this
}

inline fun <T> OtpResult<T>.onFailure(action: (OtpError) -> Unit): OtpResult<T> {
    if (this is OtpResult.Failure) action(error)
    return this
}
