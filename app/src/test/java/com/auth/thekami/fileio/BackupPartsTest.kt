package com.auth.thekami.fileio

import org.junit.Assert.*
import org.junit.Test
import tech.thekami.kamiauth.otp.*
import tech.thekami.kamiauth.storage.domain.model.AccountDetails

class BackupPartsTest {
    private val codec = AccountFileCodec(OtpAuthUriBuilder(), OtpAuthUriParser())
    private val password = "fixture password".toCharArray()

    @Test fun countOverflowRestoresEveryAccountInOrder() = roundTrip(2001, "test note")

    @Test fun multibyteNotesSplitBelowAccountLimit() = roundTrip(800, "ক".repeat(2048))

    @Test fun exactlyTwoThousandSmallEntriesKeepOriginalPayload() {
        val entries = List(2000) { OtpAuthUri(OtpType.TOTP, "fixture-$it", "Example", "MZXW6") }
        val details = List(2000) { AccountDetails("note") }
        val part = codec.backupParts(entries, details, password).single()
        val json = KamiBackup.decrypt(part, password).decodeToString()
        assertEquals(codec.toJson(entries, details), json)
        assertFalse(json.contains("backupPart"))
    }

    @Test fun encryptedAegisPartsRestoreAccountsAndGroups() = roundTrip(2001, "পরীক্ষা", aegis = true)

    @Test fun encryptedAegisAccountsForBase64Expansion() = roundTrip(550, "ক".repeat(2048), aegis = true)

    private fun roundTrip(count: Int, note: String, aegis: Boolean = false) {
        val entries = List(count) { OtpAuthUri(OtpType.HOTP, "fixture-$it", "Example", "MZXW6", counter = it.toLong()) }
        val details = List(count) { AccountDetails(note, listOf("tag-$it")) }
        val parts = codec.backupParts(entries, details, password, aegis = aegis)
        assertTrue(parts.size > 1)
        val rows = parts.flatMapIndexed { index, part ->
            assertTrue(part.size <= KamiBackup.MaxBytes)
            val decoded = if (aegis) codec.decryptVendor(BackupVendor.AEGIS, part.decodeToString(), password)
                else codec.decode(KamiBackup.decrypt(part, password).decodeToString())
            assertTrue(decoded.format.contains("Part ${index + 1} of ${parts.size}"))
            assertTrue(decoded.rows.size in 1..MaxImportEntries)
            assertEquals(0, decoded.skipped)
            decoded.rows
        }
        assertEquals(entries, rows.map { it.account })
        assertEquals(details, rows.map { it.details })
    }
}
