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
import tech.thekami.kamiauth.storage.domain.model.AccountDetails

internal const val MaxImportEntries = 2_000

data class ImportRow(val source: String, val label: String?, val account: OtpAuthUri?, val problem: String? = null,
                     val unsupported: Boolean = false, val details: AccountDetails = AccountDetails(),
                     val warning: String? = null, val requiresReview: Boolean = false)
data class BackupPart(val setId: String, val number: Int, val total: Int)
data class DecodedAccounts(val format: String, val rows: List<ImportRow>, val part: BackupPart? = null) {
    val entries: List<OtpAuthUri> get() = rows.mapNotNull { it.account }
    val skipped: Int get() = rows.count { it.account == null }
}
open class ImportFailure(message: String) : IllegalArgumentException(message)
private class UnsupportedOtp(message: String) : ImportFailure(message)
class BackupPasswordRequired internal constructor(internal val envelope: String, val vendor: BackupVendor = BackupVendor.TWO_FAS) :
    IllegalArgumentException("Backup password required")

class AccountFileCodec @Inject constructor(
    private val builder: OtpAuthUriBuilder,
    private val parser: OtpAuthUriParser
) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    fun toUriText(entries: List<OtpAuthUri>): String = entries.joinToString("\n", transform = builder::build)

    internal fun qrRow(source: String, uri: String): ImportRow {
        if (uri.startsWith("otpauth://steam/", true)) {
            return ImportRow(source, null, null, "Steam codes are not supported", unsupported = true)
        }
        return when (val result = parser.parseIncoming(uri)) {
            is OtpResult.Success -> prepared(source, result.value)
            is OtpResult.Failure -> ImportRow(source, null, null, result.error.message)
        }
    }

    fun toJson(entries: List<OtpAuthUri>, details: List<AccountDetails>? = null,
               backupPart: Int? = null, backupParts: Int? = null): String = json.encodeToString(ExportedAccountsFile.serializer(),
        ExportedAccountsFile(backupPart = backupPart, backupParts = backupParts, accounts = entries.mapIndexed { index, it ->
            val detail = details?.get(index) ?: AccountDetails()
            ExportedAccount(it.issuer, it.accountName, it.secret, it.type.name, it.algorithm.name,
                it.digits, it.period, it.counter, detail.notes, detail.tags)
        }))

    fun decode(content: String): DecodedAccounts {
        val text = content.removePrefix("\uFEFF")
        val first = text.trimStart().firstOrNull()
        if (first != '{' && first != '[') {
            return BitwardenCsv.decode(text)?.let { vaultUris("Bitwarden CSV", it) } ?: decodeText(text)
        }
        return try {
            val value = json.parseToJsonElement(text)
            if (value is JsonArray) return andOtp(value)
            val root = value as? JsonObject ?: throw ImportFailure(Unsupported)
            when {
                "kdfParams" in root && "encryptedData" in root -> password(root, BackupVendor.ENTE)
                "header" in root && "db" in root -> aegis(root)
                "schemaVersion" in root && ("services" in root || "servicesEncrypted" in root) -> twoFas(root)
                "accounts" in root -> nativeJson(root)
                "tokens" in root -> freeOtpPlus(root)
                "version" in root && "salt" in root && "content" in root -> password(root, BackupVendor.PROTON)
                "version" in root && "entries" in root -> proton(root)
                "items" in root -> bitwarden(root)
                else -> throw ImportFailure(Unsupported)
            }
        } catch (e: ImportFailure) { throw e }
        catch (e: BackupPasswordRequired) { throw e }
        catch (_: IllegalArgumentException) { throw ImportFailure("Invalid backup structure or fields") }
    }

    internal fun decryptVendor(vendor: BackupVendor, envelope: String, password: CharArray,
                               enteWorker: EnteKdf? = null): DecodedAccounts {
        if (vendor == BackupVendor.TWO_FAS) return decodeEncryptedTwoFas(envelope, password)
        val root = json.parseToJsonElement(envelope) as? JsonObject ?: throw ImportFailure("Invalid backup envelope")
        val bytes = when (vendor) {
            BackupVendor.ENTE -> VendorBackup.ente(root, password, enteWorker)
            BackupVendor.AEGIS -> VendorBackup.aegis(root, password)
            BackupVendor.PROTON -> VendorBackup.proton(root, password)
            BackupVendor.TWO_FAS -> error("Handled above")
        }
        return try {
            val text = bytes.decodeToString(throwOnInvalidSequence = true)
            when (vendor) {
                BackupVendor.ENTE -> decodeText(text).copy(format = "Ente Auth (encrypted JSON)")
                BackupVendor.AEGIS -> aegisEntries(json.parseToJsonElement(text) as? JsonObject
                    ?: throw ImportFailure("Invalid Aegis database"), "Aegis (encrypted JSON)")
                BackupVendor.PROTON -> decode(text).copy(format = "Proton Authenticator (encrypted JSON)")
                BackupVendor.TWO_FAS -> error("Handled above")
            }
        } finally { bytes.fill(0) }
    }

    private fun password(root: JsonObject, vendor: BackupVendor): Nothing {
        if (root.number("version") != 1L) throw ImportFailure("Unsupported ${vendor.label} backup version")
        if (vendor == BackupVendor.ENTE) VendorBackup.validateEnteParameters(root)
        throw BackupPasswordRequired(root.toString(), vendor)
    }

    private fun decodeText(text: String): DecodedAccounts {
        val lines = text.lineSequence().withIndex().filter { it.value.isNotBlank() }.take(MaxImportEntries + 1).toList()
        if (lines.none { it.value.trim().startsWith("otpauth://", ignoreCase = true) }) throw ImportFailure(Unsupported)
        bounded(lines.size)
        val format = if (lines.any { "codeDisplay=" in it.value }) "OTP URI text (Ente-compatible)" else "OTP URI text"
        return DecodedAccounts(format, lines.map { (index, line) ->
            val source = "Line ${index + 1}"
            qrRow(source, line.trim())
        })
    }

    private fun nativeJson(root: JsonObject): DecodedAccounts {
        if (root.number("version", 1) != 1L) throw ImportFailure("Unsupported KamiAuth JSON version")
        val format = if ("backupPart" in root || "backupParts" in root) {
            val part = root.number("backupPart")
            val total = root.number("backupParts")
            if (total !in 2L..Int.MAX_VALUE.toLong() || part !in 1L..total) throw ImportFailure("Invalid backup part number")
            "KamiAuth · Part $part of $total. Restore every part separately."
        } else "KamiAuth JSON"
        return records(format, root.array("accounts"), { it.label("issuer", "accountName") }, { item ->
            val tags = if ("tags" in item) item.array("tags").map {
                (it as? JsonPrimitive)?.takeIf { tag -> tag.isString }?.content ?: throw ImportFailure("Invalid account tag")
            } else emptyList()
            AccountDetails(item.text("notes").orEmpty(), tags).also {
                if (!it.isValid()) throw ImportFailure("Invalid note or tag length")
            }
        }) { item ->
            entry(item.required("type"), item.required("accountName"), item.text("issuer"), item.required("secret"),
                item.required("algorithm"), item.number("digits"), item.number("period"), item.number("counter"))
        }
    }

    private fun aegis(root: JsonObject): DecodedAccounts {
        if (root.number("version") != 1L) throw ImportFailure("Unsupported Aegis vault version")
        val db = when (val value = root["db"]) {
            is JsonObject -> value
            is JsonPrimitive -> if (value.isString) {
                val slots = (root.obj("header")["slots"] as? JsonArray).orEmpty()
                if (slots.none { ((it as? JsonObject)?.get("type") as? JsonPrimitive)?.content == "1" }) {
                    throw ImportFailure("This Aegis vault does not have a password slot. Export it from Aegis first.")
                }
                password(root, BackupVendor.AEGIS)
            } else throw ImportFailure("Invalid Aegis database")
            else -> throw ImportFailure("Invalid Aegis database")
        }
        return aegisEntries(db, "Aegis plaintext")
    }

    internal fun aegisEntries(db: JsonObject, format: String): DecodedAccounts {
        if (db.number("version") !in 1L..3L) throw ImportFailure("Unsupported Aegis database version")
        var setPart: BackupPart? = null
        val title = if ("backupParts" in db) {
            val part = db.number("backupPart")
            val count = db.number("backupParts")
            if (count !in 2L..Int.MAX_VALUE.toLong() || part !in 1L..count) throw ImportFailure("Invalid backup part number")
            val set = db.text("backupSet")
            if (set != null) {
                if (!set.matches(Regex("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}"))) throw ImportFailure("Invalid backup set identifier")
                setPart = BackupPart(set.lowercase(), part.toInt(), count.toInt())
            }
            "Aegis · Part $part of $count" + if (set == null) ". Restore every part separately." else " · Set ${set.take(8)}"
        } else format
        val groups = (db["groups"] as? JsonArray).orEmpty().mapNotNull { raw ->
            val group = raw as? JsonObject ?: return@mapNotNull null
            val name = group.safeText("name") ?: return@mapNotNull null
            group.safeText("uuid")?.let { it to name }
        }.toMap()
        val entries = db.array("entries")
        val parsed = records(title, entries, { it.label("issuer", "name") }) { item ->
            val otp = item.obj("info")
            val type = item.required("type")
            val issuer = item.text("issuer")
            val name = item.text("name")?.takeIf { it.isNotBlank() } ?: issuer.orEmpty()
            entry(type, name, issuer, otp.required("secret"), otp.required("algo"),
                otp.number("digits"), if (type.equals("totp", true)) otp.number("period") else 30,
                if (type.equals("hotp", true)) otp.number("counter") else 0)
        }
        return parsed.copy(part = setPart, rows = parsed.rows.mapIndexed { index, row ->
            if (row.account == null) return@mapIndexed row
            val item = entries[index] as JsonObject
            val ids = (item["groups"] as? JsonArray).orEmpty()
            val tags = ids.asSequence().mapNotNull { groups[(it as? JsonPrimitive)?.content] }
                .filter { it.isNotBlank() && it.length <= 40 && ',' !in it }.take(20).toList()
            val note = item.safeText("note").orEmpty()
            val details = AccountDetails(note.takeIf { it.length <= 2048 }.orEmpty(), tags)
            val warning = if (tags.size != ids.size || details.notes != note)
                "Some notes or groups cannot be imported. Keep the original backup." else null
            row.copy(details = details, warning = warning)
        })
    }

    private fun andOtp(rows: JsonArray): DecodedAccounts {
        if (rows.none { it is JsonObject && "label" in it && "secret" in it && "type" in it }) throw ImportFailure(Unsupported)
        return records("andOTP plaintext", rows, { it.label("issuer", "label") }) { item ->
            val type = item.required("type")
            val label = item.required("label")
            val parts = if ("issuer" !in item) label.split(" - ", limit = 2) else listOf(label)
            entry(type, parts.last(), item.text("issuer") ?: parts.firstOrNull()?.takeIf { parts.size == 2 },
                item.required("secret"), item.required("algorithm"), item.number("digits"),
                if (type.equals("totp", true)) item.number("period") else 30,
                if (type.equals("hotp", true)) item.number("counter") else 0)
        }
    }

    private fun freeOtpPlus(root: JsonObject) = records("FreeOTP+ JSON", root.array("tokens"), { it.label("issuerExt", "label") }) { item ->
        val type = item.required("type")
        val raw = item.array("secret")
        if (raw.size !in 1..320) throw ImportFailure("Invalid secret length")
        val bytes = ByteArray(raw.size) { index ->
            val value = (raw[index] as? JsonPrimitive)?.takeUnless { it.isString }?.content?.toIntOrNull()
                ?.takeIf { it in -128..255 } ?: throw ImportFailure("Invalid byte in secret")
            value.toByte()
        }
        val encoded = try { Base32.encode(bytes) } finally { bytes.fill(0) }
        entry(type, item.required("label"), item.text("issuerExt"), encoded, item.text("algo") ?: "SHA1",
            item.number("digits", 6), if (type.equals("totp", true)) item.number("period", 30) else 30,
            if (type.equals("hotp", true)) item.number("counter") else 0)
    }

    private fun proton(root: JsonObject): DecodedAccounts {
        if (root.number("version") != 1L) throw ImportFailure("Unsupported Proton Authenticator version")
        return records("Proton Authenticator JSON", root.array("entries"), { (it["content"] as? JsonObject)?.safeText("name") }) { item ->
            val content = item.obj("content")
            val uri = content.required("uri")
            if (uri.startsWith("steam://", true) || uri.startsWith("otpauth://steam/", true)) {
                throw UnsupportedOtp("Steam codes are not supported")
            }
            val account = fromUri(uri)
            content.text("name")?.takeIf { it.isNotBlank() }?.let { account.copy(accountName = it) } ?: account
        }
    }

    private fun bitwarden(root: JsonObject): DecodedAccounts {
        if ((root["encrypted"] as? JsonPrimitive)?.content == "true") throw ImportFailure("Encrypted Bitwarden vaults are unsupported")
        val positions = mutableListOf<Int>()
        val candidates = root.array("items").filterIndexed { index, raw ->
            val login = (raw as? JsonObject)?.get("login") as? JsonObject ?: return@filterIndexed false
            val otp = login["totp"] ?: return@filterIndexed false
            if (otp == JsonNull || otp is JsonPrimitive && otp.content.isBlank()) return@filterIndexed false
            bounded(positions.size + 1)
            positions.add(index + 1)
            true
        }
        if (candidates.isEmpty()) throw ImportFailure(NoBitwardenOtp)
        val parsed = records("Bitwarden password vault JSON", JsonArray(candidates), { it.safeText("name") }) { item ->
            val login = item.obj("login")
            bitwardenEntry(login.required("totp"), item.text("name"), login.text("username"))
        }
        return parsed.copy(rows = parsed.rows.mapIndexed { i, row -> row.copy(source = "Entry ${positions[i]}") })
    }

    private fun vaultUris(format: String, inputs: List<BitwardenCsv.Entry>): DecodedAccounts {
        bounded(inputs.size)
        if (inputs.isEmpty()) throw ImportFailure(NoBitwardenOtp)
        return DecodedAccounts(format, inputs.map { item ->
            val source = "Row ${item.row}"
            val label = displayLabel(item.name, item.username)
            try {
                item.problem?.let { throw ImportFailure(it) }
                val account = bitwardenEntry(item.otp, item.name, item.username)
                prepared(source, account)
            } catch (e: ImportFailure) { ImportRow(source, label, null, e.message, e is UnsupportedOtp) }
        })
    }

    private fun bitwardenEntry(raw: String, name: String?, username: String?): OtpAuthUri {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) throw ImportFailure("No OTP configured")
        if (trimmed.startsWith("steam://", true)) throw UnsupportedOtp("Steam codes are not supported")
        if (trimmed.startsWith("otpauth://", true)) {
            val parsed = fromUri(trimmed)
            val service = name?.trim()?.replace(':', '：')?.ifBlank { null }
            val user = username?.trim()?.ifBlank { null }
            // A service-only URI often accompanies a separate login username. Preserve explicit labels.
            val issuer = parsed.issuer?.ifBlank { null } ?: service
            val label = if (user != null && parsed.accountName.equals(issuer, true)) user else parsed.accountName
            return parsed.copy(issuer = issuer, accountName = label)
        }
        // A vault item title is free text, not necessarily a valid OTP issuer.
        val service = name?.replace(':', '：')
        return entry("TOTP", username?.takeIf { it.isNotBlank() } ?: name.orEmpty(), service, trimmed, "SHA1", 6, 30, 0)
    }

    private fun fromUri(uri: String): OtpAuthUri = when (val result = parser.parseIncoming(uri)) {
        is OtpResult.Success -> result.value
        is OtpResult.Failure -> throw ImportFailure(result.error.message)
    }

    private fun twoFas(root: JsonObject): DecodedAccounts {
        val schema = root.number("schemaVersion")
        if (schema !in 1L..4L) throw ImportFailure("Unsupported 2FAS schema version")
        root.text("servicesEncrypted")?.takeIf { it.isNotBlank() }?.let {
            if (schema != 4L) throw ImportFailure("Export an encrypted v4 or plaintext file from 2FAS")
            throw BackupPasswordRequired(it)
        }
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
        fun optional(key: String, default: Long) = if (otp[key] == JsonNull) default else otp.number(key, default)
        entry(type, name, issuer, item.required("secret"), otp.text("algorithm") ?: "SHA1",
            optional("digits", 6), if (type.equals("totp", true)) optional("period", 30) else 30,
            if (type.equals("hotp", true)) otp.number("counter") else 0)
    }

    internal fun prepared(source: String, account: OtpAuthUri): ImportRow = try {
        val safe = entry(account.type.name, account.accountName, account.issuer, account.secret,
            account.algorithm.name, account.digits.toLong(), account.period, account.counter)
        ImportRow(source, displayLabel(safe.issuer, safe.accountName), safe)
    } catch (e: ImportFailure) {
        ImportRow(source, displayLabel(account.issuer, account.accountName), null, e.message, e is UnsupportedOtp)
    }

    private fun records(format: String, rows: JsonArray, label: (JsonObject) -> String?,
                        details: (JsonObject) -> AccountDetails = { AccountDetails() },
                        parse: (JsonObject) -> OtpAuthUri): DecodedAccounts {
        bounded(rows.size)
        if (rows.isEmpty()) throw ImportFailure("This export contains no accounts")
        return DecodedAccounts(format, rows.mapIndexed { index, raw ->
            val source = "Entry ${index + 1}"
            val item = raw as? JsonObject ?: return@mapIndexed ImportRow(source, null, null, "Expected an account object")
            try {
                prepared(source, parse(item)).copy(details = details(item))
            } catch (e: ImportFailure) {
                ImportRow(source, label(item), null, e.message, e is UnsupportedOtp)
            }
        })
    }

    private fun entry(type: String, name: String, issuer: String?, secret: String, algo: String,
                      digits: Long, period: Long, counter: Long): OtpAuthUri {
        val otpType = OtpType.fromString(type) ?: throw UnsupportedOtp("Unsupported OTP type")
        val algorithm = OtpAlgorithm.entries.find { it.name.equals(algo.trim(), ignoreCase = true) }
            ?: throw UnsupportedOtp("Unsupported OTP algorithm")
        if (name.isBlank() || name.length > 512 || name.any(Char::isISOControl)) throw ImportFailure("Invalid account name")
        if (issuer != null && (issuer.length > 512 || issuer.any(Char::isISOControl) || ':' in issuer)) throw ImportFailure("Invalid issuer")
        if (secret.length > 512 || !Base32.isValidSecret(secret)) throw ImportFailure("Invalid Base32 secret")
        if (digits !in 6L..10L) throw ImportFailure("Digits must be between 6 and 10")
        if (period <= 0L) throw ImportFailure("Period must be a positive number of seconds")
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
        const val NoBitwardenOtp = "No authenticator codes found. Choose an export that includes two-step login codes."
        const val Unsupported = "Unrecognized export. Choose a supported authenticator backup or text with one OTP URI per line."
        fun displayLabel(issuer: String?, account: String?): String? = listOfNotNull(issuer, account)
            .map { it.filterNot(Char::isISOControl).trim().take(120) }.filter(String::isNotEmpty)
            .joinToString(" · ").ifEmpty { null }
    }
}
