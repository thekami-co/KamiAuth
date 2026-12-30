package com.auth.thekami.fileio

import java.util.UUID
import kotlinx.serialization.json.*
import tech.thekami.kamiauth.otp.Base32
import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.otp.OtpType

internal enum class PlainFormat(val filename: String) {
    KAMI("KamiAuth.json"), LINKS("OTP-accounts.txt"), AEGIS("KamiAuth-Aegis.json"), ANDOTP("KamiAuth-andOTP.json")
}

/** Known constraints of the receiving Android importers, not limits on Aegis itself. */
internal data class ImportCompatibility(val total: Int, val twoFasExcluded: Int, val bitwardenHotp: Int)

internal fun checkImportCompatibility(entries: List<OtpAuthUri>) = ImportCompatibility(
    total = entries.size,
    twoFasExcluded = entries.count { entry ->
        entry.digits !in 6..8 || when (entry.type) {
            OtpType.HOTP -> entry.counter !in 0L..Int.MAX_VALUE.toLong()
            OtpType.TOTP -> entry.period !in listOf(10L, 30L, 60L, 90L)
        }
    },
    bitwardenHotp = entries.count { it.type == OtpType.HOTP }
)

/** Export credentials only. Private notes, tags, logo overrides and local IDs stay in the vault. */
internal fun AccountFileCodec.portableExport(entries: List<OtpAuthUri>, format: PlainFormat): ByteArray {
    if (entries.isEmpty() || entries.size > MaxImportEntries) throw ImportFailure("Use Create backup for a large vault.")
    val text = when (format) {
        PlainFormat.KAMI -> toJson(entries)
        PlainFormat.LINKS -> toUriText(entries)
        PlainFormat.AEGIS -> buildJsonObject {
            put("version", 1)
            putJsonObject("header") { put("slots", JsonNull); put("params", JsonNull) }
            putJsonObject("db") {
                put("version", 3)
                put("icons_optimized", true)
                putJsonArray("groups") { }
                putJsonArray("entries") {
                    entries.forEach { otp ->
                        addJsonObject {
                            put("type", otp.type.name.lowercase())
                            put("uuid", UUID.randomUUID().toString())
                            put("issuer", otp.issuer.orEmpty())
                            put("name", otp.accountName)
                            put("note", "")
                            put("favorite", false)
                            put("icon", JsonNull)
                            putJsonArray("groups") { }
                            putJsonObject("info") { credential(otp, "algo") }
                        }
                    }
                }
            }
        }.toString()
        PlainFormat.ANDOTP -> buildJsonArray {
            entries.forEach { otp ->
                addJsonObject {
                    put("type", otp.type.name)
                    put("issuer", otp.issuer.orEmpty())
                    put("label", otp.accountName)
                    putJsonArray("tags") { }
                    credential(otp, "algorithm")
                }
            }
        }.toString()
    }
    val bytes = text.encodeToByteArray()
    if (bytes.size > KamiBackup.MaxBytes) {
        bytes.fill(0)
        throw ImportFailure("Use Create backup to save this vault in encrypted parts.")
    }
    return bytes
}

private fun JsonObjectBuilder.credential(otp: OtpAuthUri, algorithmKey: String) {
    if (!Base32.isValidSecret(otp.secret)) throw ImportFailure("An account has an invalid setup key. Export stopped.")
    put("secret", otp.secret.uppercase().replace(" ", "").replace("-", "").trimEnd('='))
    put(algorithmKey, otp.algorithm.name)
    put("digits", otp.digits)
    if (otp.type == OtpType.HOTP) put("counter", otp.counter) else put("period", otp.period)
}
