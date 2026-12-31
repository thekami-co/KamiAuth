package tech.thekami.kamiauth.otp

import java.net.URI
import java.net.URLDecoder
import javax.inject.Inject

/**
 * Parses `otpauth://totp/...` and `otpauth://hotp/...` URIs, typically
 * decoded from a scanned QR code, into a structured [OtpAuthUri].
 */
class OtpAuthUriParser @Inject constructor() {

    fun parse(uri: String, legacy: Boolean = false): OtpResult<OtpAuthUri> = try {
        parseUri(uri, legacy, checkIssuer = false)
    } catch (_: IllegalArgumentException) {
        OtpResult.Failure(OtpError.InvalidUri)
    }

    fun parseIncoming(uri: String): OtpResult<OtpAuthUri> = try {
        parseUri(uri, legacy = false, checkIssuer = true)
    } catch (_: IllegalArgumentException) { OtpResult.Failure(OtpError.InvalidUri) }

    private fun parseUri(uri: String, legacy: Boolean, checkIssuer: Boolean): OtpResult<OtpAuthUri> {
        if (uri.length > 16_384) return OtpResult.Failure(OtpError.InvalidUri)
        val parsed = try {
            URI(uri)
        } catch (e: Exception) {
            return OtpResult.Failure(OtpError.InvalidUri)
        }

        if (!parsed.scheme.equals("otpauth", ignoreCase = true)) {
            return OtpResult.Failure(OtpError.InvalidUri)
        }
        if (!legacy && (parsed.fragment != null || parsed.userInfo != null || parsed.port != -1)) {
            return OtpResult.Failure(OtpError.InvalidUri)
        }

        val type = OtpType.fromString(parsed.host) ?: return OtpResult.Failure(OtpError.InvalidUri)

        val rawLabel = parsed.rawPath?.removePrefix("/")?.let {
            decode(it)
        } ?: return OtpResult.Failure(OtpError.InvalidUri)

        val separatorIndex = rawLabel.indexOf(':')
        val labelIssuer = if (separatorIndex >= 0) rawLabel.substring(0, separatorIndex).trim() else null
        val accountName = if (separatorIndex >= 0) {
            rawLabel.substring(separatorIndex + 1).trim()
        } else {
            rawLabel.trim()
        }
        if (accountName.isEmpty()) return OtpResult.Failure(OtpError.InvalidUri)

        val params = parseQuery(parsed.rawQuery, legacy)
        val issuer = params["issuer"]
        if (checkIssuer && !labelIssuer.isNullOrEmpty() && issuer != null && !labelIssuer.equals(issuer.trim(), true)) {
            return OtpResult.Failure(OtpError.IssuerMismatch)
        }
        if (!legacy && "encoder" in params) return OtpResult.Failure(OtpError.InvalidUri)

        val secret = params["secret"] ?: return OtpResult.Failure(OtpError.MissingSecret)
        val normalizedSecret = secret.trim().uppercase().replace(" ", "")
        if (!(if (legacy) Base32.isValid(normalizedSecret) else Base32.isValidSecret(normalizedSecret))) {
            return OtpResult.Failure(OtpError.InvalidSecret)
        }

        if (!legacy && (params["digits"]?.toIntOrNull() == null && "digits" in params)) {
            return OtpResult.Failure(OtpError.InvalidDigits)
        }
        val digits = params["digits"]?.toIntOrNull() ?: 6
        if (digits !in 6..10) return OtpResult.Failure(OtpError.InvalidDigits)

        if (!legacy && (params["period"]?.toLongOrNull() == null && "period" in params)) {
            return OtpResult.Failure(OtpError.InvalidPeriod)
        }
        val period = params["period"]?.toLongOrNull() ?: 30L
        if (period <= 0) return OtpResult.Failure(OtpError.InvalidPeriod)

        val counter = if (type == OtpType.HOTP) {
            params["counter"]?.toLongOrNull() ?: return OtpResult.Failure(OtpError.MissingCounter)
        } else {
            0L
        }
        if (!legacy && counter < 0L) return OtpResult.Failure(OtpError.InvalidUri)
        val algorithm = params["algorithm"]?.trim()?.uppercase()
        if (!legacy && algorithm != null && OtpAlgorithm.entries.none { it.name == algorithm }) {
            return OtpResult.Failure(OtpError.InvalidUri)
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

    private fun parseQuery(query: String?, legacy: Boolean): Map<String, String> {
        if (query.isNullOrBlank()) return emptyMap()
        val fields = query.split("&")
            .filter { it.isNotBlank() }
            .mapNotNull { pair ->
                val idx = pair.indexOf('=')
                if (idx < 0) return@mapNotNull null
                val key = decode(pair.substring(0, idx))
                // Ente uses form-encoded spaces in query values, but a '+' in a path is literal.
                val value = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                key to value
            }
        if (!legacy) require(fields.map { it.first }.distinct().size == fields.size)
        return fields.toMap()
    }

    private fun decode(value: String): String = URLDecoder.decode(value.replace("+", "%2B"), "UTF-8")
}
