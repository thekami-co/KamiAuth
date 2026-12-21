package com.auth.thekami.fileio

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import tech.thekami.kamiauth.otp.Base32
import tech.thekami.kamiauth.otp.OtpAlgorithm
import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.otp.OtpAuthUriBuilder
import tech.thekami.kamiauth.otp.OtpAuthUriParser
import tech.thekami.kamiauth.otp.OtpResult
import tech.thekami.kamiauth.otp.OtpType
import javax.inject.Inject

internal const val MaxImportEntries = 2_000

data class ImportRow(val source: String, val label: String?, val account: OtpAuthUri?, val problem: String? = null)
data class DecodedAccounts(val format: String, val rows: List<ImportRow>) {
    val entries: List<OtpAuthUri> get() = rows.mapNotNull { it.account }
    val skipped: Int get() = rows.count { it.account == null }
}
class ImportFailure(message: String) : IllegalArgumentException(message)
class BackupPasswordRequired internal constructor(internal val envelope: String) : IllegalArgumentException("2FAS backup password required")

class AccountFileCodec @Inject constructor(
    private val builder: OtpAuthUriBuilder,
    private val parser: OtpAuthUriParser
) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    fun toJson(entries: List<OtpAuthUri>): String = json.encodeToString(ExportedAccountsFile.serializer(),
        ExportedAccountsFile(accounts = entries.map {
            ExportedAccount(it.issuer, it.accountName, it.secret, it.type.name, it.algorithm.name,
                it.digits, it.period, it.counter)
        }))

    fun decode(content: String): DecodedAccounts {
        val text = content.removePrefix("\uFEFF")
        if (!text.trimStart().startsWith("{")) return decodeText(text)
        return try {
            val root = json.parseToJsonElement(text) as? JsonObject ?: throw ImportFailure(Unsupported)
            when {
                "header" in root && "db" in root -> aegis(root)
                "schemaVersion" in root && ("services" in root || "servicesEncrypted" in root) -> twoFas(root)
                "accounts" in root -> nativeJson(root)
                else -> throw ImportFailure(Unsupported)
            }
        } catch (e: ImportFailure) { throw e }
        catch (e: BackupPasswordRequired) { throw e }
        catch (_: IllegalArgumentException) { throw ImportFailure("Invalid backup structure or fields") }
    }

    private fun decodeText(text: String): DecodedAccounts {
        val lines = text.lineSequence().withIndex().filter { it.value.isNotBlank() }.take(MaxImportEntries + 1).toList()
        if (lines.none { it.value.trim().startsWith("otpauth://", ignoreCase = true) }) throw ImportFailure(Unsupported)
        bounded(lines.size)
        return DecodedAccounts("OTP URI text", lines.map { (index, line) ->
            val source = "Line ${index + 1}"
            when (val result = parser.parse(line.trim())) {
                is OtpResult.Success -> prepared(source, result.value)
                is OtpResult.Failure -> ImportRow(source, null, null, result.error.message)
            }
        })
    }

    private fun nativeJson(root: JsonObject): DecodedAccounts {
        if (root.number("version", 1) != 1L) throw ImportFailure("Unsupported KamiAuth JSON version")
        return records("KamiAuth JSON", root.array("accounts"), { it.label("issuer", "accountName") }) { item ->
            entry(item.required("type"), item.required("accountName"), item.text("issuer"), item.required("secret"),
                item.required("algorithm"), item.number("digits"), item.number("period"), item.number("counter"))
        }
    }

    private fun aegis(root: JsonObject): DecodedAccounts {
        if (root.number("version") != 1L) throw ImportFailure("Unsupported Aegis vault version")
        val db = when (val value = root["db"]) {
            is JsonObject -> value
            is JsonPrimitive -> if (value.isString) {
                throw ImportFailure("Encrypted Aegis vaults are unsupported. Choose a plaintext Aegis export.")
            } else throw ImportFailure("Invalid Aegis database")
            else -> throw ImportFailure("Invalid Aegis database")
        }
        if (db.number("version") !in 1L..3L) throw ImportFailure("Unsupported Aegis database version")
        return records("Aegis plaintext", db.array("entries"), { it.label("issuer", "name") }) { item ->
            val otp = item.obj("info")
            val type = item.required("type")
            entry(type, item.required("name"), item.text("issuer"), otp.required("secret"), otp.required("algo"),
                otp.number("digits"), if (type.equals("totp", true)) otp.number("period") else 30,
                if (type.equals("hotp", true)) otp.number("counter") else 0)
        }
    }

    private fun twoFas(root: JsonObject): DecodedAccounts {
        if (root.number("schemaVersion") != 4L) throw ImportFailure("Only 2FAS schema version 4 is supported")
        root.text("servicesEncrypted")?.takeIf { it.isNotBlank() }?.let { throw BackupPasswordRequired(it) }
        return decodeTwoFasRecords(root.array("services"), "2FAS plaintext")
    }

    internal fun decodeEncryptedTwoFas(envelope: String, password: CharArray): DecodedAccounts {
        val plaintext = TwoFasBackup.decrypt(envelope, password)
        return try {
            val records = json.parseToJsonElement(plaintext.decodeToString(throwOnInvalidSequence = true)) as? JsonArray
                ?: throw ImportFailure("Invalid 2FAS account list")
            decodeTwoFasRecords(records, "Encrypted 2FAS backup")
        } finally { plaintext.fill(0) }
    }

    private fun decodeTwoFasRecords(rows: JsonArray, format: String): DecodedAccounts = records(format, rows, { item ->
        displayLabel((item["otp"] as? JsonObject)?.safeText("issuer") ?: item.safeText("name"),
            (item["otp"] as? JsonObject)?.safeText("account"))
    }) { item ->
        val otp = item.obj("otp")
        val issuer = otp.text("issuer")?.takeIf(String::isNotBlank) ?: item.text("name")
        val name = otp.text("account")?.takeIf(String::isNotBlank) ?: item.text("name") ?: ""
        val type = otp.text("tokenType") ?: "TOTP"
        entry(type, name, issuer, item.required("secret"), otp.text("algorithm") ?: "SHA1",
            otp.number("digits", 6), if (type.equals("totp", true)) otp.number("period", 30) else 30,
            if (type.equals("hotp", true)) otp.number("counter", 0) else 0)
    }

    internal fun prepared(source: String, account: OtpAuthUri): ImportRow = try {
        val safe = entry(account.type.name, account.accountName, account.issuer, account.secret,
            account.algorithm.name, account.digits.toLong(), account.period, account.counter)
        ImportRow(source, displayLabel(safe.issuer, safe.accountName), safe)
    } catch (e: ImportFailure) {
        ImportRow(source, displayLabel(account.issuer, account.accountName), null, e.message)
    }

    private fun records(format: String, rows: JsonArray, label: (JsonObject) -> String?,
                        parse: (JsonObject) -> OtpAuthUri): DecodedAccounts {
        bounded(rows.size)
        if (rows.isEmpty()) throw ImportFailure("This export contains no accounts")
        return DecodedAccounts(format, rows.mapIndexed { index, raw ->
            val source = "Entry ${index + 1}"
            val item = raw as? JsonObject ?: return@mapIndexed ImportRow(source, null, null, "Expected an account object")
            try {
                val account = parse(item)
                ImportRow(source, displayLabel(account.issuer, account.accountName), account)
            } catch (e: ImportFailure) {
                ImportRow(source, label(item), null, e.message)
            }
        })
    }

    private fun entry(type: String, name: String, issuer: String?, secret: String, algo: String,
                      digits: Long, period: Long, counter: Long): OtpAuthUri {
        val otpType = OtpType.fromString(type) ?: throw ImportFailure("Unsupported OTP type")
        val algorithm = OtpAlgorithm.entries.find { it.name.equals(algo.trim(), ignoreCase = true) }
            ?: throw ImportFailure("Unsupported OTP algorithm")
        if (name.isBlank() || name.length > 512 || name.any(Char::isISOControl)) throw ImportFailure("Invalid account name")
        if (issuer != null && (issuer.length > 512 || issuer.any(Char::isISOControl) || ':' in issuer)) throw ImportFailure("Invalid issuer")
        if (secret.length > 512 || !Base32.isValidSecret(secret)) throw ImportFailure("Invalid Base32 secret")
        if (digits !in 6L..10L) throw ImportFailure("Digits must be between 6 and 10")
        if (period !in 1L..86_400L) throw ImportFailure("Period must be between 1 and 86400 seconds")
        if (counter < 0) throw ImportFailure("Counter must be nonnegative")
        val cleanIssuer = issuer?.trim()?.ifBlank { null }
        if (cleanIssuer == null && ':' in name) throw ImportFailure("Account names containing a colon require an issuer")
        val candidate = OtpAuthUri(otpType, name.trim(), cleanIssuer, secret, algorithm, digits.toInt(), period, counter)
        return when (val parsed = parser.parse(builder.build(candidate))) {
            is OtpResult.Success -> parsed.value
            is OtpResult.Failure -> throw ImportFailure(parsed.error.message)
        }
    }

    private fun JsonObject.safeText(key: String): String? = (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content
    private fun JsonObject.label(issuer: String, account: String): String? = displayLabel(safeText(issuer), safeText(account))
    private fun JsonObject.text(key: String): String? = when (get(key)) {
        null, JsonNull -> null
        else -> safeText(key) ?: throw ImportFailure("Field '$key' must be text")
    }
    private fun JsonObject.required(key: String): String = text(key) ?: throw ImportFailure("Missing '$key'")
    private fun JsonObject.number(key: String, default: Long? = null): Long {
        val raw = get(key) ?: return default ?: throw ImportFailure("Missing '$key'")
        return (raw as? JsonPrimitive)?.takeUnless { it.isString }?.content?.toLongOrNull()
            ?: throw ImportFailure("Field '$key' must be an integer")
    }
    private fun JsonObject.obj(key: String): JsonObject = get(key) as? JsonObject ?: throw ImportFailure("Missing or invalid '$key' object")
    private fun JsonObject.array(key: String): JsonArray = get(key) as? JsonArray ?: throw ImportFailure("Missing or invalid '$key' account list")
    private fun bounded(size: Int) { if (size > MaxImportEntries) throw ImportFailure("Too many accounts in one import") }

    private companion object {
        const val Unsupported = "Unsupported format. Choose .kami, KamiAuth JSON, Aegis plaintext, 2FAS v4, or text with one OTP URI per line."
        fun displayLabel(issuer: String?, account: String?): String? = listOfNotNull(issuer, account)
            .map { it.filterNot(Char::isISOControl).trim().take(120) }.filter(String::isNotEmpty)
            .joinToString(" · ").ifEmpty { null }
    }
}
