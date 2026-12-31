package com.auth.thekami.fileio

import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.otp.OtpType

internal enum class TransferTarget(val title: String, val format: PlainFormat? = null) {
    GOOGLE("Google Authenticator"), AEGIS("Aegis"), TWO_FAS("2FAS", PlainFormat.AEGIS),
    ENTE("Ente Auth", PlainFormat.LINKS), BITWARDEN("Bitwarden Authenticator", PlainFormat.AEGIS),
    PROTON("Proton Authenticator"), FREEOTP("FreeOTP+", PlainFormat.AEGIS),
    ANDOTP("andOTP", PlainFormat.ANDOTP), OTHER("Other authenticator");

    val qr get() = this == GOOGLE || this == OTHER
    val protectedFile get() = !qr && format == null

    fun limitation(entry: OtpAuthUri): String? = when {
        this == TWO_FAS && checkImportCompatibility(listOf(entry)).twoFasExcluded > 0 ->
            "2FAS may reject these digits, period or counter."
        this == BITWARDEN && entry.type == OtpType.HOTP -> "Bitwarden cannot import HOTP from this file."
        this == GOOGLE && (entry.type != OtpType.TOTP || entry.digits != 6 || entry.period != 30L || entry.algorithm.name != "SHA1") ->
            "Google may ignore custom settings. Use an app that supports this account."
        else -> null
    }
}
