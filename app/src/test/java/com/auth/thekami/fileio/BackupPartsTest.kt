package com.auth.thekami.fileio

import org.junit.Assert.*
import org.junit.Test
import tech.thekami.kamiauth.otp.*
import tech.thekami.kamiauth.storage.domain.model.AccountDetails

class BackupPartsTest {
    private val codec = AccountFileCodec(OtpAuthUriBuilder(), OtpAuthUriParser())
    private val password = "fixture password".toCharArray()

    @Test fun legacyIssuerWhitespaceDoesNotBlockTheWholeVault() {
        val entries = listOf("", "  ", " Example ").mapIndexed { i, issuer ->
            OtpAuthUri(OtpType.TOTP, "user-$i", issuer, "MZXW6")
        }
        val part = codec.backupParts(entries, entries.map { AccountDetails() }, password, aegis = true).single()
        val restored = codec.decryptVendor(BackupVendor.AEGIS, part.decodeToString(), password)
        assertEquals(listOf(null, null, "Example"), restored.entries.map { it.issuer })
        assertEquals(entries.map { it.provisioningIdentity() }, restored.entries.map { it.provisioningIdentity() })
    }

    @Test fun legacyLongPeriodSurvivesEncryptedBackupWithCodesUnchanged() {
        val saved = (OtpAuthUriParser().parse("otpauth://totp/demo?secret=MZXW6&period=90000", legacy = true) as OtpResult.Success).value
        val part = codec.backupParts(listOf(saved), listOf(AccountDetails()), password, aegis = true).single()
        val restored = codec.decryptVendor(BackupVendor.AEGIS, part.decodeToString(), password).entries.single()
        assertEquals(saved, restored)
        val hotp = HotpGenerator()
        val generator = OtpCodeGenerator(hotp, TotpGenerator(hotp, SystemTimeProvider()))
        for (time in listOf(89999L, 90000L, 180000L)) {
            val expected = generator.generate(saved, time) as OtpResult.Success
            val actual = generator.generate(restored, time) as OtpResult.Success
            assertTrue(expected.value.value == actual.value.value)
        }
    }

    @Test fun backupRefusesToClaimSuccessWhenMetadataWouldBeLost() {
        val entry = OtpAuthUri(OtpType.TOTP, "demo", "Example", "MZXW6")
        assertThrows(ImportFailure::class.java) {
            codec.backupParts(listOf(entry), listOf(AccountDetails(tags = listOf("a,b"))), password, aegis = true)
        }
    }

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
        val setId = java.util.UUID.randomUUID()
        val parts = codec.backupParts(entries, details, password, aegis = aegis, setId = setId)
        assertTrue(parts.size > 1)
        val rows = parts.flatMapIndexed { index, part ->
            assertTrue(part.size <= KamiBackup.MaxBytes)
            val decoded = if (aegis) codec.decryptVendor(BackupVendor.AEGIS, part.decodeToString(), password)
                else codec.decode(KamiBackup.decrypt(part, password).decodeToString())
            assertTrue(decoded.format.contains("Part ${index + 1} of ${parts.size}"))
            if (aegis) assertEquals(BackupPart(setId.toString(), index + 1, parts.size), decoded.part)
            assertTrue(decoded.rows.size in 1..MaxImportEntries)
            assertEquals(0, decoded.skipped)
            decoded.rows
        }
        assertEquals(entries, rows.map { it.account })
        assertEquals(details, rows.map { it.details })
    }
}
