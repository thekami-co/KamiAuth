package tech.thekami.kamiauth.otp

import java.net.URLEncoder
import javax.inject.Inject

/**
 * Serializes an [OtpAuthUri] back into an `otpauth://` string, for
 * QR-code export or plaintext account transfer.
 */
class OtpAuthUriBuilder @Inject constructor() {

    fun build(entry: OtpAuthUri): String {
        val typeSegment = if (entry.type == OtpType.TOTP) "totp" else "hotp"
        val label = if (entry.issuer != null) "${entry.issuer}:${entry.accountName}" else entry.accountName
        val encodedLabel = encode(label)

        val params = buildString {
            append("secret=${encode(entry.secret)}")
            entry.issuer?.let { append("&issuer=${encode(it)}") }
            append("&algorithm=${entry.algorithm.name}")
            append("&digits=${entry.digits}")
            if (entry.type == OtpType.TOTP) {
                append("&period=${entry.period}")
            } else {
                append("&counter=${entry.counter}")
            }
        }

        return "otpauth://$typeSegment/$encodedLabel?$params"
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
