package com.auth.thekami.migration

import java.util.Base64
import tech.thekami.kamiauth.otp.OtpAlgorithm
import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.otp.OtpType

/**
 * Parses Google Authenticator's `otpauth-migration://offline?data=...`
 * export QR codes. The payload is a base64-encoded protobuf message
 * containing one or more OTP entries in a single QR — this is the format
 * Google Authenticator, and by extension any app importing from it
 * (including Ente Auth and Proton Authenticator, which also honor it),
 * uses for bulk account transfer.
 */
object GoogleAuthMigrationParser {

    private const val MIGRATION_URI_PREFIX = "otpauth-migration://offline"

    // Field numbers within MigrationPayload.OtpParameters, per the
    // reverse-engineered schema Google Authenticator uses.
    private const val FIELD_SECRET = 1
    private const val FIELD_NAME = 2
    private const val FIELD_ISSUER = 3
    private const val FIELD_ALGORITHM = 4
    private const val FIELD_DIGITS = 5
    private const val FIELD_TYPE = 6
    private const val FIELD_COUNTER = 7

    // Field number within MigrationPayload itself.
    private const val FIELD_OTP_PARAMETERS = 1

    fun canParse(uri: String): Boolean = uri.startsWith(MIGRATION_URI_PREFIX)

    fun parse(uri: String): List<OtpAuthUri> = parseRows(uri).filterNotNull()

    fun parseRows(uri: String): List<OtpAuthUri?> = try {
        parseBatch(uri).takeIf { it.total == 1 }?.rows.orEmpty().map { it.account }
    } catch (_: IllegalArgumentException) {
        emptyList()
    }

    internal data class Row(val account: OtpAuthUri?, val unsupported: String? = null, val ambiguousLabel: Boolean = false)
    internal class Batch(val id: Long, val total: Int, val index: Int, val rows: List<Row>)

    internal fun parseBatch(uri: String): Batch {
        require(uri.length <= 32_768 && uri.startsWith("$MIGRATION_URI_PREFIX?"))

        val dataParam = requireNotNull(Uri_getQueryParameter(uri, "data"))
        val payloadBytes = try {
            Base64.getUrlDecoder().decode(dataParam)
        } catch (e: IllegalArgumentException) {
            Base64.getDecoder().decode(dataParam)
        }

        return try { parseMigrationPayload(payloadBytes) } finally { payloadBytes.fill(0) }
    }

    private fun parseMigrationPayload(bytes: ByteArray): Batch {
        val reader = ProtobufReader(bytes)
        val entries = mutableListOf<Row>()
        val metadata = mutableMapOf<Int, Long>()

        while (reader.hasNext()) {
            val (fieldNumber, wireType) = reader.readTag()
            if (fieldNumber == FIELD_OTP_PARAMETERS && wireType == 2) {
                require(entries.size < 2_000)
                val entryBytes = reader.readLengthDelimited()
                entries.add(try { parseOtpParameters(entryBytes) } catch (_: IllegalArgumentException) { Row(null) }
                    finally { entryBytes.fill(0) })
            } else if (fieldNumber in 2..5) {
                require(wireType == 0 && fieldNumber !in metadata)
                metadata[fieldNumber] = reader.readVarint()
            } else {
                reader.skipField(wireType)
            }
        }

        val total = metadata[3] ?: 1L
        val index = metadata[4] ?: 0L
        require(entries.isNotEmpty() && total in 1L..2_000L && index in 0L until total)
        require(total == 1L || metadata.containsKey(5))
        return Batch(metadata[5] ?: 0L, total.toInt(), index.toInt(), entries)
    }

    private fun parseOtpParameters(bytes: ByteArray): Row {
        val reader = ProtobufReader(bytes)

        var secretBytes: ByteArray? = null
        var name = ""
        var issuer: String? = null
        var algorithmValue = 1L // default: SHA1
        var digitsValue = 1L // default enum: 6 digits
        var typeValue = 2L // default enum: TOTP
        var counter = 0L

        while (reader.hasNext()) {
            val (fieldNumber, wireType) = reader.readTag()
            if (fieldNumber in 1..3) require(wireType == 2)
            if (fieldNumber in 4..7) require(wireType == 0)
            when (fieldNumber) {
                FIELD_SECRET -> secretBytes = reader.readLengthDelimited()
                FIELD_NAME -> name = reader.readLengthDelimited().toString(Charsets.UTF_8)
                FIELD_ISSUER -> issuer = reader.readLengthDelimited().toString(Charsets.UTF_8)
                FIELD_ALGORITHM -> algorithmValue = reader.readVarint()
                FIELD_DIGITS -> digitsValue = reader.readVarint()
                FIELD_TYPE -> typeValue = reader.readVarint()
                FIELD_COUNTER -> counter = reader.readVarint()
                else -> reader.skipField(wireType)
            }
        }

        val secret = secretBytes ?: return Row(null)
        if (secret.isEmpty() || counter < 0 || minOf(algorithmValue, digitsValue, typeValue) < 0) return Row(null)
        if (algorithmValue > 3) return Row(null, "This Google OTP algorithm is not supported.")
        if (digitsValue > 2) return Row(null, "This Google OTP digit count is not supported.")
        if (typeValue > 2) return Row(null, "This Google OTP type is not supported.")

        // Google exports may include the service both in the label and in field 3.
        // Keep colons inside the username when its prefix is not the declared issuer.
        val declared = issuer?.trim()?.ifBlank { null }
        val prefix = name.substringBefore(':', "").trim()
        val split = prefix.isNotEmpty() && (declared == null || declared.equals(prefix, ignoreCase = true))
        val service = declared ?: prefix.takeIf { split }
        val label = (if (split) name.substringAfter(':').trim() else name.trim()).ifBlank { service.orEmpty() }
        if (label.isEmpty()) return Row(null)
        return Row(OtpAuthUri(
            type = if (typeValue == 1L) OtpType.HOTP else OtpType.TOTP,
            accountName = label,
            issuer = service,
            secret = try { base32Encode(secret) } finally { secret.fill(0) },
            algorithm = mapAlgorithm(algorithmValue),
            digits = if (digitsValue == 2L) 8 else 6,
            period = 30,
            counter = counter
        ), ambiguousLabel = prefix.isNotEmpty() && !split)
    }

    private fun mapAlgorithm(value: Long): OtpAlgorithm = when (value) {
        2L -> OtpAlgorithm.SHA256
        3L -> OtpAlgorithm.SHA512
        else -> OtpAlgorithm.SHA1
    }

    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    private fun base32Encode(data: ByteArray): String {
        val result = StringBuilder()
        var bits = 0
        var value = 0
        for (byte in data) {
            value = (value shl 8) or (byte.toInt() and 0xFF)
            bits += 8
            while (bits >= 5) {
                result.append(BASE32_ALPHABET[(value shr (bits - 5)) and 0x1F])
                bits -= 5
            }
        }
        if (bits > 0) {
            result.append(BASE32_ALPHABET[(value shl (5 - bits)) and 0x1F])
        }
        return result.toString()
    }

    private fun Uri_getQueryParameter(uriString: String, key: String): String? {
        val queryStart = uriString.indexOf('?')
        if (queryStart == -1) return null
        val query = uriString.substring(queryStart + 1)
        return query.split("&")
            .map { it.split("=", limit = 2) }
            .firstOrNull { it.size == 2 && it[0] == key }
            ?.get(1)
            ?.let { java.net.URLDecoder.decode(it.replace("+", "%2B"), "UTF-8") }
    }
}
