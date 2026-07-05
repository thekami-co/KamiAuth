package tech.thekami.kamiauth.otp

import java.net.URI
import java.net.URLDecoder
import javax.inject.Inject

/**
 * Parses `otpauth://totp/...` and `otpauth://hotp/...` URIs, typically
 * decoded from a scanned QR code, into a structured [OtpAuthUri].
 */
class OtpAuthUriParser @Inject constructor() {

    fun parse(uri: String): OtpResult<OtpAuthUri> {
        val parsed = try {
            URI(uri)
        } catch (e: Exception) {
            return OtpResult.Failure(OtpError.InvalidUri)
        }

        if (!parsed.scheme.equals("otpauth", ignoreCase = true)) {
            return OtpResult.Failure(OtpError.InvalidUri)
        }

        val type = OtpType.fromString(parsed.host) ?: return OtpResult.Failure(OtpError.InvalidUri)

        val rawLabel = parsed.path?.removePrefix("/")?.let {
            URLDecoder.decode(it, "UTF-8")
        } ?: return OtpResult.Failure(OtpError.InvalidUri)

        val separatorIndex = rawLabel.indexOf(':')
        val labelIssuer = if (separatorIndex >= 0) rawLabel.substring(0, separatorIndex).trim() else null
        val accountName = if (separatorIndex >= 0) {
            rawLabel.substring(separatorIndex + 1).trim()
        } else {
            rawLabel.trim()
        }
        if (accountName.isEmpty()) return OtpResult.Failure(OtpError.InvalidUri)

        val params = parseQuery(parsed.query)

        val secret = params["secret"] ?: return OtpResult.Failure(OtpError.MissingSecret)
        val normalizedSecret = secret.trim().uppercase().replace(" ", "")
        if (!Base32.isValid(normalizedSecret)) return OtpResult.Failure(OtpError.InvalidSecret)

        val digits = params["digits"]?.toIntOrNull() ?: 6
        if (digits !in 6..10) return OtpResult.Failure(OtpError.InvalidDigits)

        val period = params["period"]?.toLongOrNull() ?: 30L
        if (period <= 0) return OtpResult.Failure(OtpError.InvalidPeriod)

        val counter = if (type == OtpType.HOTP) {
            params["counter"]?.toLongOrNull() ?: return OtpResult.Failure(OtpError.MissingCounter)
        } else {
            0L
        }

        return OtpResult.Success(
            OtpAuthUri(
                type = type,
                accountName = accountName,
                issuer = params["issuer"] ?: labelIssuer,
                secret = normalizedSecret,
                algorithm = OtpAlgorithm.fromString(params["algorithm"]),
                digits = digits,
                period = period,
                counter = counter
            )
        )
    }

    private fun parseQuery(query: String?): Map<String, String> {
        if (query.isNullOrBlank()) return emptyMap()
        return query.split("&")
            .filter { it.isNotBlank() }
            .mapNotNull { pair ->
                val idx = pair.indexOf('=')
                if (idx < 0) return@mapNotNull null
                val key = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                val value = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                key to value
            }
            .toMap()
    }
}
