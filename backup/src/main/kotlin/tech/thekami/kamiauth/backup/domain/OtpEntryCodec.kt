package tech.thekami.kamiauth.backup.domain

import tech.thekami.kamiauth.otp.OtpAlgorithm
import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.otp.OtpType
import javax.inject.Inject

private const val FIELD_SEPARATOR = '\u0001'

/**
 * Serializes an [OtpAuthUri] to a compact delimited plaintext string before
 * encryption, and back after decryption. A control character (U+0001) is
 * used as the field separator since it cannot occur in any of these fields
 * (account names/issuers are URL-decoded text, secrets are Base32).
 */
class OtpEntryCodec @Inject constructor() {

    fun encode(entry: OtpAuthUri): String = buildString {
        append(entry.type.name); append(FIELD_SEPARATOR)
        append(entry.accountName); append(FIELD_SEPARATOR)
        append(entry.issuer ?: ""); append(FIELD_SEPARATOR)
        append(entry.secret); append(FIELD_SEPARATOR)
        append(entry.algorithm.name); append(FIELD_SEPARATOR)
        append(entry.digits); append(FIELD_SEPARATOR)
        append(entry.period); append(FIELD_SEPARATOR)
        append(entry.counter)
    }

    fun decode(raw: String): OtpAuthUri? {
        val parts = raw.split(FIELD_SEPARATOR)
        if (parts.size != 8) return null

        val type = OtpType.fromString(parts[0]) ?: return null
        val digits = parts[5].toIntOrNull() ?: return null
        val period = parts[6].toLongOrNull() ?: return null
        val counter = parts[7].toLongOrNull() ?: return null

        return OtpAuthUri(
            type = type,
            accountName = parts[1],
            issuer = parts[2].ifEmpty { null },
            secret = parts[3],
            algorithm = OtpAlgorithm.fromString(parts[4]),
            digits = digits,
            period = period,
            counter = counter
        )
    }
}
