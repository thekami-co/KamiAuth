package com.auth.thekami.migration

import android.util.Base64
import tech.thekami.kamiauth.otp.OtpAlgorithm
import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.otp.OtpType

/**
 * Builds a Google Authenticator-compatible `otpauth-migration://` bulk
 * export QR payload from a list of accounts, so users can migrate away
 * from KamiAuth (or to another KamiAuth device) the same way they would
 * from Google Authenticator itself.
 */
object GoogleAuthMigrationBuilder {

    private const val FIELD_SECRET = 1
    private const val FIELD_NAME = 2
    private const val FIELD_ISSUER = 3
    private const val FIELD_ALGORITHM = 4
    private const val FIELD_DIGITS = 5
    private const val FIELD_TYPE = 6
    private const val FIELD_COUNTER = 7
    private const val FIELD_OTP_PARAMETERS = 1
    private const val FIELD_VERSION = 2
    private const val FIELD_BATCH_SIZE = 3
    private const val FIELD_BATCH_INDEX = 4
    private const val FIELD_BATCH_ID = 5

    /** otpauth-migration payloads support a limited number of entries per QR before it becomes unscannable. */
    private const val MAX_ENTRIES_PER_QR = 10

    fun buildBatches(entries: List<OtpAuthUri>): List<String> {
        if (entries.isEmpty()) return emptyList()

        val batches = entries.chunked(MAX_ENTRIES_PER_QR)
        val batchId = (System.currentTimeMillis() and 0x7FFFFFFF).toInt()

        return batches.mapIndexed { index, batch ->
            val payload = buildPayload(batch, batchIndex = index, batchSize = batches.size, batchId = batchId)
            val encoded = Base64.encodeToString(payload, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            "otpauth-migration://offline?data=$encoded"
        }
    }

    private fun buildPayload(entries: List<OtpAuthUri>, batchIndex: Int, batchSize: Int, batchId: Int): ByteArray {
        val writer = ProtobufWriter()

        for (entry in entries) {
            val entryBytes = buildOtpParameters(entry)
            writer.writeLengthDelimited(FIELD_OTP_PARAMETERS, entryBytes)
        }

        writer.writeVarintField(FIELD_VERSION, 1)
        writer.writeVarintField(FIELD_BATCH_SIZE, batchSize.toLong())
        writer.writeVarintField(FIELD_BATCH_INDEX, batchIndex.toLong())
        writer.writeVarintField(FIELD_BATCH_ID, batchId.toLong())

        return writer.toByteArray()
    }

    private fun buildOtpParameters(entry: OtpAuthUri): ByteArray {
        val writer = ProtobufWriter()

        writer.writeLengthDelimited(FIELD_SECRET, base32Decode(entry.secret))
        writer.writeLengthDelimited(FIELD_NAME, entry.accountName.toByteArray(Charsets.UTF_8))
        entry.issuer?.let {
            writer.writeLengthDelimited(FIELD_ISSUER, it.toByteArray(Charsets.UTF_8))
        }
        writer.writeVarintField(FIELD_ALGORITHM, algorithmToValue(entry.algorithm))
        writer.writeVarintField(FIELD_DIGITS, if (entry.digits == 8) 2L else 1L)
        writer.writeVarintField(FIELD_TYPE, if (entry.type == OtpType.HOTP) 1L else 2L)
        if (entry.type == OtpType.HOTP) {
            writer.writeVarintField(FIELD_COUNTER, entry.counter)
        }

        return writer.toByteArray()
    }

    private fun algorithmToValue(algorithm: OtpAlgorithm): Long = when (algorithm) {
        OtpAlgorithm.SHA256 -> 2L
        OtpAlgorithm.SHA512 -> 3L
        OtpAlgorithm.SHA1 -> 1L
    }

    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    private fun base32Decode(input: String): ByteArray {
        val clean = input.trim().uppercase().replace("=", "")
        val output = java.io.ByteArrayOutputStream()
        var bits = 0
        var value = 0
        for (char in clean) {
            val index = BASE32_ALPHABET.indexOf(char)
            if (index == -1) continue
            value = (value shl 5) or index
            bits += 5
            if (bits >= 8) {
                output.write((value shr (bits - 8)) and 0xFF)
                bits -= 8
            }
        }
        return output.toByteArray()
    }
}
