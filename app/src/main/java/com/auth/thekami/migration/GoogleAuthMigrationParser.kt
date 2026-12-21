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
        parsePayload(uri)
    } catch (_: IllegalArgumentException) {
        emptyList()
    }

    private fun parsePayload(uri: String): List<OtpAuthUri?> {
        if (!canParse(uri) || uri.length > 32_768 || !uri.startsWith("$MIGRATION_URI_PREFIX?")) return emptyList()

        val dataParam = Uri_getQueryParameter(uri, "data") ?: return emptyList()
        val payloadBytes = try {
            Base64.getUrlDecoder().decode(dataParam)
        } catch (e: IllegalArgumentException) {
            try {
                Base64.getDecoder().decode(dataParam)
            } catch (e2: IllegalArgumentException) {
                return emptyList()
            }
        }

        return parseMigrationPayload(payloadBytes)
    }

    private fun parseMigrationPayload(bytes: ByteArray): List<OtpAuthUri?> {
        val reader = ProtobufReader(bytes)
        val entries = mutableListOf<OtpAuthUri?>()

        while (reader.hasNext()) {
            val (fieldNumber, wireType) = reader.readTag()
            if (fieldNumber == FIELD_OTP_PARAMETERS && wireType == 2) {
                val entryBytes = reader.readLengthDelimited()
                entries.add(try { parseOtpParameters(entryBytes) } catch (_: IllegalArgumentException) { null })
            } else {
                reader.skipField(wireType)
            }
        }

        return entries
    }

    private fun parseOtpParameters(bytes: ByteArray): OtpAuthUri? {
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

        val secret = secretBytes ?: return null
        if (name.isBlank() || secret.isEmpty() || algorithmValue !in 0..3 || digitsValue !in 0..2 ||
            typeValue !in 0..2 || counter < 0) return null

        return OtpAuthUri(
            type = if (typeValue == 1L) OtpType.HOTP else OtpType.TOTP,
            accountName = name,
            issuer = issuer?.ifBlank { null },
            secret = base32Encode(secret),
            algorithm = mapAlgorithm(algorithmValue),
            digits = if (digitsValue == 2L) 8 else 6,
            period = 30,
            counter = counter
        )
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
