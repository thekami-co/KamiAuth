package tech.thekami.kamiauth.otp

enum class OtpType {
    TOTP,
    HOTP;

    companion object {
        fun fromString(value: String?): OtpType? = when (value?.trim()?.lowercase()) {
            "totp" -> TOTP
            "hotp" -> HOTP
            else -> null
        }
    }
}
