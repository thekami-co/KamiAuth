package com.auth.thekami.fileio

import kotlinx.serialization.json.Json
import tech.thekami.kamiauth.otp.OtpAlgorithm
import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.otp.OtpAuthUriBuilder
import tech.thekami.kamiauth.otp.OtpType
import javax.inject.Inject

/** Converts between domain [OtpAuthUri] entries and portable text/JSON file formats. */
class AccountFileCodec @Inject constructor(
    private val otpAuthUriBuilder: OtpAuthUriBuilder
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    // ----- Plain text (.txt): one otpauth:// URI per line -----

    fun toPlainText(entries: List<OtpAuthUri>): String =
        entries.joinToString(separator = "\n") { otpAuthUriBuilder.build(it) }

    fun fromPlainText(content: String): List<String> =
        content.lines()
            .map { it.trim() }
            .filter { it.startsWith("otpauth://") }

    // ----- JSON (.json): structured export -----

    fun toJson(entries: List<OtpAuthUri>): String {
        val exported = entries.map { entry ->
            ExportedAccount(
                issuer = entry.issuer,
                accountName = entry.accountName,
                secret = entry.secret,
                type = entry.type.name,
                algorithm = entry.algorithm.name,
                digits = entry.digits,
                period = entry.period,
                counter = entry.counter
            )
        }
        return json.encodeToString(ExportedAccountsFile.serializer(), ExportedAccountsFile(accounts = exported))
    }

    fun fromJson(content: String): List<OtpAuthUri> {
        val parsed = try {
            json.decodeFromString(ExportedAccountsFile.serializer(), content)
        } catch (e: Exception) {
            return emptyList()
        }

        return parsed.accounts.mapNotNull { account ->
            val type = when (account.type.uppercase()) {
                "HOTP" -> OtpType.HOTP
                else -> OtpType.TOTP
            }
            if (account.accountName.isBlank() || account.secret.isBlank()) return@mapNotNull null

            OtpAuthUri(
                type = type,
                accountName = account.accountName,
                issuer = account.issuer,
                secret = account.secret,
                algorithm = OtpAlgorithm.fromString(account.algorithm),
                digits = account.digits,
                period = account.period,
                counter = account.counter
            )
        }
    }
}
