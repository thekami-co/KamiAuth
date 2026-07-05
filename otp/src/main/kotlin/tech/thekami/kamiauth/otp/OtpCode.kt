package tech.thekami.kamiauth.otp

/**
 * A generated code ready for display. [secondsRemaining] and [period] are
 * null for HOTP, since counter-based codes don't expire on a timer.
 */
data class OtpCode(
    val value: String,
    val secondsRemaining: Int?,
    val period: Long?
)
