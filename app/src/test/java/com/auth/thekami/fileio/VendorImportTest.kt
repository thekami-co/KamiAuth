package com.auth.thekami.fileio

import org.junit.Assert.*
import org.junit.Test
import tech.thekami.kamiauth.otp.*

class VendorImportTest {
    private val codec = AccountFileCodec(OtpAuthUriBuilder(), OtpAuthUriParser())

    @Test fun enteUriListPreservesDisplayLabelsAndReportsUnsupportedRows() {
        val result = codec.decode("""
            otpauth://hotp/Air%20Canada:Benjamin?secret=MZXW6&issuer=Air+Canada&algorithm=SHA256&digits=7&counter=50&codeDisplay=%7B%7D
            otpauth://steam/Example:User?secret=MZXW6
            otpauth://totp/Example:User%2Btag?secret=MZXW6&issuer=Example&algorithm=SHA512&digits=8&period=45
        """.trimIndent())
        assertEquals(3, result.rows.size)
        assertEquals(1, result.skipped)
        assertEquals(result.entries, codec.decode(codec.toUriText(result.entries)).entries)
        assertEquals("Line 2", result.rows[1].source)
        assertEquals(OtpAuthUri(OtpType.HOTP, "Benjamin", "Air Canada", "MZXW6", OtpAlgorithm.SHA256, 7, counter = 50), result.entries.first())
        assertEquals(OtpAuthUri(OtpType.TOTP, "User+tag", "Example", "MZXW6", OtpAlgorithm.SHA512, 8, 45), result.entries.last())
    }

    @Test fun encryptedEnteV1UsesSodiumSecretStream() {
        // Generated independently with libsodium's Argon2id and secretstream push APIs.
        val envelope = """{"version":1,"kdfParams":{"memLimit":8388608,"opsLimit":2,"salt":"AAECAwQFBgcICQoLDA0ODw=="},
            "encryptionNonce":"9t+JrMqS7jQSIDtSTiqenKxbsi4hM/Ib",
            "encryptedData":"6M57NtVuRHX3v+zpQcqRfo9Nqc1rBFQykOWVjMx2zUXh/6oewHNhwSMe7BOGbBYpSR3SQ8zNETO6YyPnLqaCu6nMd0HCvE05naX6776xyDtv+/comILcTFAoqB01thtzVMt3j+Ix/wbXDPE6/w=="}"""
        val required = assertThrows(BackupPasswordRequired::class.java) { codec.decode(envelope) }
        assertEquals(BackupVendor.ENTE, required.vendor)
        assertThrows(ImportFailure::class.java) { codec.decode(envelope.replace("8388608", "2147483647")) }
        assertThrows(ImportFailure::class.java) {
            codec.decryptVendor(required.vendor, envelope.replace("8388608", "2147483647"), "test".toCharArray())
        }
        val sensitive = envelope.replace("8388608", "1073741824").replace("\"opsLimit\":2", "\"opsLimit\":4")
        val sensitiveInput = assertThrows(BackupPasswordRequired::class.java) { codec.decode(sensitive) }
        val insufficient = assertThrows(ImportFailure::class.java) {
            codec.decryptVendor(sensitiveInput.vendor, sensitiveInput.envelope, "test".toCharArray()) { 0 }
        }
        assertTrue(insufficient.message.orEmpty().contains("1024 MiB"))
        // CI JVMs do not include the Android native runtime. Opt in on hosts with libsodium/JNA.
        org.junit.Assume.assumeTrue(java.lang.Boolean.getBoolean("kamiauth.testSodium"))
        val result = codec.decryptVendor(required.vendor, required.envelope, "test".toCharArray())
        assertEquals(OtpAuthUri(OtpType.TOTP, "Demo", "Example", "MZXW6", OtpAlgorithm.SHA256, 8, 45), result.entries.single())
        assertThrows(javax.crypto.AEADBadTagException::class.java) {
            codec.decryptVendor(required.vendor, required.envelope, "wrong".toCharArray())
        }
    }

    @Test fun encryptedEnteFallbackProfileDecryptsWithoutSubstitutingParameters() {
        // Synthetic fixture made with libsodium using Ente's 64 MiB / 64-ops fallback.
        val envelope = """{"version":1,"kdfParams":{"memLimit":67108864,"opsLimit":64,"salt":"AAECAwQFBgcICQoLDA0ODw=="},
            "encryptionNonce":"dJFUuV6R+1YJhcDpTZv28PmZLmghoNtc",
            "encryptedData":"bgmYrD9A8KrEejlmk4sbYTfHXZgPkl3VORRm4uHlyUlrAzk7PgbFj/cYEwD6DzTSj1Y6oEbk6CqZhFJ0kajyASEWlbEq1sArOwK3U/yH3FgQF3rmB3WYn26BUET9nQ=="}"""
        val input = assertThrows(BackupPasswordRequired::class.java) { codec.decode(envelope) }
        org.junit.Assume.assumeTrue(java.lang.Boolean.getBoolean("kamiauth.testSodium"))
        val result = codec.decryptVendor(input.vendor, input.envelope, "test".toCharArray())
        assertEquals(OtpAuthUri(OtpType.TOTP, "Demo", "Example", "MZXW6", OtpAlgorithm.SHA256, 8, 45), result.entries.single())
    }

    @Test fun andOtpAndFreeOtpPlusHaveDifferentSecretRepresentations() {
        val a = codec.decode("""[{"issuer":"Example","label":"User","secret":"MZXW6","type":"TOTP","digits":8,"period":60,"algorithm":"SHA256"}]""")
        val b = codec.decode("""{"tokens":[{"issuerExt":"Example","label":"User","secret":[102,111,111],"type":"totp","digits":8,"period":60,"algo":"SHA256"},
            {"issuerExt":"Example","label":"Malformed","secret":[400],"type":"totp"}]}""")
        assertEquals(a.entries.single().provisioningIdentity(), b.entries.single().provisioningIdentity())
        assertEquals("Invalid byte in secret", b.rows.last().problem)
    }

    @Test fun bitwardenVaultIgnoresNonOtpFieldsAndReportsEmptyLogins() {
        val json = codec.decode("""{"encrypted":false,"items":[{"name":"Example","login":{"username":"User","totp":"MZXW6"}},{"name":"No login"}]}""")
        val csv = codec.decode("name,notes,login_username,login_totp\r\nExample,\"commas,\nand newlines\",User,MZXW6\r\nOther,,,\r\nShort,row")
        assertEquals(json.entries.single(), csv.entries.single())
        assertEquals(1, json.skipped)
        assertEquals(2, csv.skipped)
        assertEquals("Row 4", csv.rows[1].source)
        assertThrows(ImportFailure::class.java) { codec.decode("name,login_username,login_totp\n\"unclosed") }
    }

    @Test fun protonUsesProvisioningUriAndContentName() {
        val result = codec.decode("""{"version":1,"entries":[{"content":{"name":"Display","uri":"otpauth://totp/Example:User?secret=MZXW6&digits=8&period=45"}}]}""")
        assertEquals(OtpAuthUri(OtpType.TOTP, "Display", "Example", "MZXW6", digits = 8, period = 45), result.entries.single())
    }
}
