package com.auth.thekami.fileio

import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.otp.provisioningIdentity
import tech.thekami.kamiauth.storage.domain.model.AccountDetails
import kotlinx.serialization.json.*

/** Each part is independently restorable. Keep only ciphertext across picker launches. */
internal fun AccountFileCodec.backupParts(
    entries: List<OtpAuthUri>, details: List<AccountDetails>, password: CharArray,
    aegis: Boolean = false, setId: java.util.UUID = java.util.UUID.randomUUID(), checkActive: () -> Unit = {}
): List<ByteArray> {
    require(entries.isNotEmpty() && entries.size == details.size)
    val ranges = mutableListOf<IntRange>()
    fun encode(range: IntRange, part: Int?, total: Int?, verify: Boolean = false): ByteArray {
        val end = range.last + 1
        if (aegis) return buildJsonObject {
            aegisDatabase(entries.subList(range.first, end), details.subList(range.first, end))
            if (total != null) {
                put("backupSet", setId.toString())
                put("backupPart", part)
                put("backupParts", total)
            }
        }.also { db ->
            // Read the exact outgoing fields with the restore parser before offering a destination.
            if (verify) {
                val restored = aegisEntries(db, "Backup check").rows
                range.forEachIndexed { local, index ->
                    val row = restored.getOrNull(local)
                    val expected = entries[index]
                    val actual = row?.account
                    if (actual == null || actual.provisioningIdentity() != expected.provisioningIdentity() ||
                        actual.counter != expected.counter || actual.accountName != expected.accountName ||
                        actual.issuer != expected.issuer?.trim()?.ifBlank { null } || row.details.notes != details[index].notes ||
                        row.details.tags != details[index].tags) {
                        throw ImportFailure("Backup stopped. Account ${index + 1} could not be restored exactly. Keep your previous backup.")
                    }
                }
            }
        }.toString().encodeToByteArray()
        return toJson(entries.subList(range.first, end), details.subList(range.first, end), part, total).encodeToByteArray()
    }
    // Measure small groups so long Unicode notes never require building a vault-sized JSON string.
    // Keeping the wrapper in each estimate slightly overcounts, covering separators and part numbers.
    val limit = if (aegis) (KamiBackup.MaxBytes - 2048) / 4 * 3 else KamiBackup.MaxBytes - KamiBackup.MinBytes
    var start = 0
    var used = 0
    val groupSize = 25
    for (first in entries.indices step groupSize) {
        checkActive()
        val end = minOf(first + groupSize, entries.size)
        val probe = encode(first until end, Int.MAX_VALUE, Int.MAX_VALUE)
        val bytes = probe.size
        probe.fill(0)
        if (bytes > limit) throw ImportFailure("Account data exceeds the backup file limit")
        if (used + bytes > limit || end - start > MaxImportEntries) {
            ranges.add(start until first)
            start = first
            used = 0
        }
        used += bytes
    }
    ranges.add(start..entries.lastIndex)
    val parts = mutableListOf<ByteArray>()
    try {
        val total = ranges.size.takeIf { it > 1 }
        ranges.forEachIndexed { index, range ->
            checkActive()
            val bytes = encode(range, total?.let { index + 1 }, total, verify = true)
            try { parts.add(if (aegis) AegisBackup.encrypt(bytes, password) else KamiBackup.encrypt(bytes, password)) }
            finally { bytes.fill(0) }
        }
        return parts
    } finally {
        if (parts.size != ranges.size) parts.forEach { it.fill(0) }
    }
}
