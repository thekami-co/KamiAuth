package tech.thekami.kamiauth.otp

/**
 * HMAC algorithm used for OTP generation, per RFC 4226 / RFC 6238.
 * [macAlgorithm] is the exact JCE transformation name for [javax.crypto.Mac].
 */
enum class OtpAlgorithm(val macAlgorithm: String) {
    SHA1("HmacSHA1"),
    SHA256("HmacSHA256"),
    SHA512("HmacSHA512");

    companion object {
        /** Falls back to SHA1 per the de-facto otpauth spec default. */
        fun fromString(value: String?): OtpAlgorithm = when (value?.trim()?.uppercase()) {
            "SHA256" -> SHA256
            "SHA512" -> SHA512
            else -> SHA1
        }
    }
}
