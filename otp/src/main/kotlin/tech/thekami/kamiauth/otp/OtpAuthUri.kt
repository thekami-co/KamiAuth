package tech.thekami.kamiauth.otp

/**
 * Parsed representation of an `otpauth://` URI (RFC-adjacent, no formal RFC
 * exists — this follows the de-facto spec Google Authenticator established).
 */
data class OtpAuthUri(
    val type: OtpType,
    val accountName: String,
    val issuer: String?,
    val secret: String,
    val algorithm: OtpAlgorithm = OtpAlgorithm.SHA1,
    val digits: Int = 6,
    val period: Long = 30,
    val counter: Long = 0
)
