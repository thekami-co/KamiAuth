package com.auth.thekami.fileio

import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import tech.thekami.kamiauth.otp.*

class PortableExportTest {
    private val codec = AccountFileCodec(OtpAuthUriBuilder(), OtpAuthUriParser())
    private val sample = OtpAuthUri(OtpType.TOTP, "বাংলা + user@example.org", "Example & Co", "JBSWY3DPEHPK3PXP")
    private val accounts = listOf(sample, sample.copy(accountName = "personal", algorithm = OtpAlgorithm.SHA256,
        period = 45, digits = 8), sample.copy(type = OtpType.HOTP, issuer = null, accountName = "backup",
        algorithm = OtpAlgorithm.SHA512, digits = 7, counter = 4_294_967_297L))

    @Test fun portableFilesPreserveCodesLabelsAndLargeCounters() {
        val hotp = HotpGenerator()
        val codes = OtpCodeGenerator(hotp, TotpGenerator(hotp, SystemTimeProvider()))
        for (format in PlainFormat.entries) {
            val restored = codec.decode(codec.portableExport(accounts, format).decodeToString())
            assertEquals(0, restored.skipped)
            assertEquals(accounts.size, restored.entries.size)
            accounts.zip(restored.entries).forEach { (before, after) ->
                assertTrue("Changed account in $format", before == after)
                for (time in listOf(29L, 30L, 45L, 1_700_000_000L)) {
                    val expected = codes.generate(before, time) as OtpResult.Success
                    val actual = codes.generate(after, time) as OtpResult.Success
                    assertTrue("Code mismatch in $format", expected.value.value == actual.value.value)
                }
            }
        }
    }

    @Test fun aegisUsesSeparateUniqueIdsAndExplicitPlaintextHeader() {
        val root = Json.parseToJsonElement(codec.portableExport(accounts, PlainFormat.AEGIS).decodeToString()).jsonObject
        assertEquals(JsonNull, root.getValue("header").jsonObject["slots"])
        val db = root.getValue("db").jsonObject
        assertEquals(3, db.getValue("version").jsonPrimitive.int)
        val entries = db.getValue("entries").jsonArray
        assertEquals(accounts.size, entries.map { java.util.UUID.fromString(it.jsonObject.getValue("uuid").jsonPrimitive.content) }.distinct().size)
        assertTrue(entries.all { it.jsonObject.getValue("note").jsonPrimitive.content.isEmpty() })
    }

    @Test fun compatibilityReportNeverSilentlyConvertsOrFiltersAccounts() {
        val report = checkImportCompatibility(accounts)
        assertEquals(3, report.total)
        assertEquals(2, report.twoFasExcluded) // 45-second TOTP and a counter outside signed Int
        assertEquals(1, report.bitwardenHotp)
        val output = codec.portableExport(accounts, PlainFormat.AEGIS)
        assertEquals(accounts, codec.decode(output.decodeToString()).entries)
    }

    @Test fun twoFasLegacyDefaultsAndCounterValidation() {
        val json = """{"schemaVersion":1,"services":[{"name":"Example","secret":"JBSWY3DPEHPK3PXP","otp":{"issuer":"Example","account":"demo","digits":null,"period":null}}]}"""
        assertEquals(30L, codec.decode(json).entries.single().period)
        assertEquals(1, codec.decode(json.replace("\"digits\":null", "\"tokenType\":\"HOTP\"")).skipped)
    }
}
