package com.auth.thekami.fileio

import tech.thekami.kamiauth.otp.OtpAuthUri

import com.auth.thekami.lock.PasswordVerifier
import com.auth.thekami.migration.GoogleAuthMigrationParser
import com.auth.thekami.migration.KamiQrTransfer
import org.junit.Assert.*
import org.junit.Test
import tech.thekami.kamiauth.otp.OtpAuthUriBuilder
import tech.thekami.kamiauth.otp.OtpAuthUriParser
import tech.thekami.kamiauth.otp.OtpType
import tech.thekami.kamiauth.storage.domain.model.AccountDetails
import tech.thekami.kamiauth.storage.domain.model.OtpAccount

class TransferTest {
    @Test fun differentNotesInOneFileNeedAnExplicitChoiceAndKeepWarnings() {
        val row = codec.decode(testUri).rows.single()
        val second = row.copy(source = "Line 2", details = AccountDetails("other"), warning = "Some groups skipped")
        val review = ImportReview.prepare(DecodedAccounts("fixture", listOf(row, second)), emptyList())
        assertTrue(review.pendingAccounts.isEmpty())
        assertTrue(review.rows.all { it.status == ImportStatus.REVIEW })
        val selected = review.choose(1, true)
        assertEquals("other", selected.rows.single { it.status == ImportStatus.READY }.row.details.notes)
        assertTrue(selected.rows.last().detail.orEmpty().contains("Some groups skipped"))
        assertTrue(review.choose(0, false).rows.all { it.status == ImportStatus.SKIPPED })
        assertTrue(review.failed("Unreadable").rows.all { it.status == ImportStatus.FAILED })
    }

    @Test fun laterDuplicateCanMergeEvenWhenFirstCopyHasNothingNew() {
        val row = codec.decode(testUri).rows.single()
        val entry = checkNotNull(row.account)
        val saved = OtpAccount("id", entry, 0, false)
        val rows = listOf(row, row.copy(details = AccountDetails("A")), row.copy(details = AccountDetails("B")))
        val review = ImportReview.prepare(DecodedAccounts("fixture", rows), listOf(entry), listOf(saved))
        assertTrue(review.pendingAccounts.isEmpty())
        assertEquals(listOf(null, "id", "id"), review.rows.map { it.mergeId })
        val changed = review.choose(1, true).choose(2, true)
        assertEquals("B", changed.rows.single { it.status == ImportStatus.READY }.row.details.notes)
        assertTrue(changed.choose(2, false).pendingAccounts.isEmpty())
    }

    @Test fun reimportingEarlierParagraphAndCaseVariantDoesNotConsumeSpace() {
        val local = AccountDetails("first\n\nsecond\n\nlast", List(20) { "Tag$it" })
        assertEquals(local, local.mergedWith(AccountDetails("second", listOf("TAG0"))))
        assertEquals(local, local.mergedWith(AccountDetails("first")))
        assertEquals(local.notes + "\n\nsec", local.mergedWith(AccountDetails("sec"))?.notes)
    }

    @Test fun bitwardenServiceOnlyUriUsesLoginButNeverReplacesExplicitAccount() {
        val result = codec.decode("name,login_username,login_totp\nExample,demo,MZXW6\nExample,demo,otpauth://totp/Example?secret=MZXW6\nExample,demo,otpauth://totp/Example:work?secret=MZXW6")
        assertEquals(result.entries[0], result.entries[1])
        assertEquals("work", result.entries[2].accountName)
        assertEquals(2, ImportReview.prepare(result, emptyList()).pendingAccounts.size)
    }

    @Test fun notesMergeIsOptInAndPreservesLocalData() {
        val entry = codec.decode(testUri).entries.single()
        val local = tech.thekami.kamiauth.storage.domain.model.AccountDetails("local", listOf("old"), "example.com")
        val incoming = tech.thekami.kamiauth.storage.domain.model.AccountDetails("incoming", listOf("new", "old"))
        val account = tech.thekami.kamiauth.storage.domain.model.OtpAccount("local-id", entry, 0, false, details = local)
        val review = ImportReview.prepare(codec.decode(codec.toJson(listOf(entry), listOf(incoming))), listOf(entry), listOf(account))
        assertTrue(review.pendingAccounts.isEmpty())
        assertEquals(account.id, review.choose(0, true).rows.single().mergeId)
        assertEquals(listOf(entry), review.choose(0, true).pendingAccounts)
        assertEquals(local.copy(notes = "local\n\nincoming", tags = listOf("old", "new")), local.mergedWith(incoming))
        assertNull(local.mergedWith(incoming.copy(notes = "x".repeat(2048))))
    }
    @Test fun encryptedBackupRetainsPrivateNotesAndTags() {
        val codec = AccountFileCodec(OtpAuthUriBuilder(), OtpAuthUriParser())
        val entry = OtpAuthUri(OtpType.TOTP, "Fixture", "Example", "MZXW6")
        val details = tech.thekami.kamiauth.storage.domain.model.AccountDetails("private note", listOf("work", "test"))
        val password = "fixture password".toCharArray()
        val encrypted = KamiBackup.encrypt(codec.toJson(listOf(entry), listOf(details)).encodeToByteArray(), password)
        val restored = codec.decode(KamiBackup.decrypt(encrypted, password).decodeToString()).rows.single()
        assertEquals(entry, restored.account)
        assertEquals(details, restored.details)
        assertEquals(tech.thekami.kamiauth.storage.domain.model.AccountDetails(), codec.decode(codec.toJson(listOf(entry))).rows.single().details)
    }
    private val codec = AccountFileCodec(OtpAuthUriBuilder(), OtpAuthUriParser())
    private val testUri = "otpauth://totp/Example:fixture?secret=MZXW6&issuer=Example&period=60"

    @Test fun bitwardenSkipsUnrelatedVaultItemsBeforeApplyingTheOtpLimit() {
        val unrelated = List(2001) { """{"login":{"totp":null}}""" }.joinToString(",")
        val json = codec.decode("""{"items":[$unrelated,{"type":3},{"login":{"totp":" "}},
            {"name":"Example","login":{"username":"user","totp":"MZXW6"}}]}""")
        assertEquals("Entry 2004", json.rows.single().source)
        assertEquals(1, json.entries.size)
        assertThrows(ImportFailure::class.java) { codec.decode("""{"items":[{"type":3}]}""") }
    }

    @Test fun aegisOnlyUsesTheServiceAsFallbackWhenAvailable() {
        val otp = """"type":"totp","info":{"digits":6,"algo":"SHA1","period":30,"secret":"MZXW6"}"""
        val data = codec.decode("""{"header":{},"version":1,"db":{"version":3,"entries":[
            {"name":" ","issuer":"Example",$otp},{"issuer":"Only issuer",$otp},{"name":"",$otp}]}}""")
        assertEquals(listOf("Example", "Only issuer"), data.entries.map { it.accountName })
        assertEquals(1, data.skipped)
    }

    @Test fun incomingIssuerConflictIsExplainedWithoutBreakingExistingVaultUris() {
        val conflicting = testUri.replace("issuer=Example", "issuer=Other")
        val row = codec.decode(conflicting).rows.single()
        assertNull(row.account)
        assertTrue(row.problem.orEmpty().contains("disagree"))
        assertTrue(OtpAuthUriParser().parse(conflicting, legacy = true) is tech.thekami.kamiauth.otp.OtpResult.Success)
    }

    @Test fun aegisMetadataLimitsDoNotDropValidCredentials() {
        val decoded = codec.decode("""{"version":1,"header":{},"db":{"version":3,
            "groups":[{"uuid":"a","name":"work, team"},{"uuid":"b","name":"keep"}],
            "entries":[{"name":"demo","issuer":"Example","type":"totp","groups":["a","b"],"note":"${"a".repeat(2049)}",
            "info":{"algo":"SHA1","digits":6,"period":60,"secret":"MZXW6"}}]}}""")
        val review = ImportReview.prepare(decoded, emptyList())
        assertEquals(60L, review.pendingAccounts.single().period)
        assertEquals(listOf("keep"), review.rows.single().row.details.tags)
        assertTrue(review.rows.single().detail.orEmpty().contains("notes or groups"))
    }

    @Test fun bitwardenTitleAndUnsupportedSteamRemainDistinct() {
        val input = "name,login_username,login_totp\nExample: work,user,MZXW6\nSteam,test,steam://fixture"
        val review = ImportReview.prepare(codec.decode(input), emptyList())
        assertEquals("user", review.pendingAccounts.single().accountName)
        assertEquals(ImportStatus.UNSUPPORTED, review.rows.last().status)
    }

    @Test fun photoAndArchiveAreNotAndOtpPrompts() {
        assertTrue(AndOtpBackup.knownOtherFile(byteArrayOf(-1,-40,-1) + ByteArray(100)))
        assertTrue(AndOtpBackup.knownOtherFile("PK\u0003\u0004".encodeToByteArray() + ByteArray(100)))
        assertFalse(AndOtpBackup.knownOtherFile(byteArrayOf(0,1,2,3) + ByteArray(80)))
    }

    @Test fun uriTextAndNativeJsonRoundTrip() {
        val uriText = codec.decode("\uFEFF$testUri\nnot an account")
        assertEquals(1, uriText.skipped)
        assertEquals(60L, uriText.entries.single().period)
        assertEquals(uriText.entries, codec.decode(codec.toJson(uriText.entries)).entries)
    }

    @Test fun mixedJsonReportsEveryRowAndKeepsValidAccounts() {
        val export = """{"accounts":[
            {"accountName":"Good","issuer":"Example","secret":"MZXW6","type":"TOTP","algorithm":"SHA1","digits":6,"period":30,"counter":0},
            {"accountName":"Bad period","secret":"MZXW6","type":"TOTP","algorithm":"SHA1","digits":6,"period":"30","counter":0},
            {"accountName":"Missing seed"},false,
            {"accountName":"Bad issuer","issuer":123,"secret":"MZXW6","type":"TOTP","algorithm":"SHA1","digits":6,"period":30,"counter":0}
        ]}"""
        val decoded = codec.decode(export)
        assertEquals(5, decoded.rows.size)
        assertEquals("Good", decoded.entries.single().accountName)
        assertEquals("Bad period", decoded.rows[1].label)
        assertEquals("Field 'period' must be an integer", decoded.rows[1].problem)
        assertEquals("Entry 4", decoded.rows[3].source)
        assertEquals("Field 'issuer' must be text", decoded.rows[4].problem)
    }

    @Test fun reviewIdentifiesLineNumbersAndReportsSaveOutcomeForEachRow() {
        val decoded = codec.decode("\n$testUri\n$testUri\ninvalid\n${testUri.replace("fixture", "other")}")
        val review = ImportReview.prepare(decoded, emptyList())
        assertEquals(listOf("Line 2", "Line 3", "Line 4", "Line 5"), review.rows.map { it.row.source })
        assertEquals(listOf(ImportStatus.READY, ImportStatus.DUPLICATE, ImportStatus.INVALID, ImportStatus.READY), review.rows.map { it.status })
        assertEquals(listOf(ImportStatus.IMPORTED, ImportStatus.DUPLICATE, ImportStatus.INVALID, ImportStatus.DUPLICATE),
            review.finish(listOf(true, false)).rows.map { it.status })
        assertEquals(listOf(ImportStatus.FAILED, ImportStatus.DUPLICATE, ImportStatus.INVALID, ImportStatus.FAILED),
            review.failed("Transaction failed").rows.map { it.status })
        val reimport = ImportReview.prepare(decoded, listOf(decoded.entries.first()))
        assertEquals("Already in your vault", reimport.rows.first().detail)
        assertEquals(1, reimport.pendingAccounts.size)
    }

    @Test fun aegisPlaintextPreservesOtpMetadataAndRejectsUnsupportedType() {
        val data = codec.decode("""{"version":1,"header":{"slots":null,"params":null},"db":{"version":3,"entries":[
            {"type":"hotp","issuer":"Example","name":"fixture","info":{"secret":"MZXW6","algo":"SHA256","digits":8,"counter":23}},
            {"type":"steam","name":"Not OTP","info":{"secret":"MZXW6","algo":"SHA1","digits":5}}
        ]}}""")
        assertEquals(1, data.skipped)
        assertEquals(OtpType.HOTP, data.entries.single().type)
        assertEquals(23L, data.entries.single().counter)
        assertEquals("SHA256", data.entries.single().algorithm.name)
        assertThrows(ImportFailure::class.java) {
            codec.decode("""{"version":1,"header":{"slots":[]},"db":"encoded"}""")
        }
    }

    @Test fun twoFasV4PlaintextAndEncryptedFixtures() {
        val decoded = codec.decode("""{"schemaVersion":4,"services":[{"name":"Example","secret":"MZXW6",
            "otp":{"account":"fixture","algorithm":"SHA512","digits":8,"period":45,"tokenType":"TOTP"}}]}""")
        assertEquals("fixture", decoded.entries.single().accountName)
        assertEquals(45L, decoded.entries.single().period)
        // Independent fixture from Node's standard PBKDF2 and AES-GCM APIs.
        val payload = "eMcTtKQG0ZaNgHHEC/QdnEBCs/uq6ZQ926n7uuWRzFsaTs3IpoG1KCnR4RsSPBA+OUMW2y6Un28hToq1FvDANMpCOIfAW+KEx27mcfT2ky4mt9ccj03rsGKZTUKoF++q/eTaD9HuQYDfwN69agl5wQ==:EREREREREREREREREREREQ==:ExMTExMTExMTExMT"
        val prompt = assertThrows(BackupPasswordRequired::class.java) {
            codec.decode("""{"schemaVersion":4,"servicesEncrypted":"$payload"}""")
        }
        val restored = codec.decodeEncryptedTwoFas(prompt.envelope, "fixture password".toCharArray())
        assertEquals("fixture", restored.entries.single().accountName)
        assertEquals(45L, restored.entries.single().period)
        assertThrows(java.security.GeneralSecurityException::class.java) {
            codec.decodeEncryptedTwoFas(prompt.envelope, "wrong password".toCharArray())
        }
        assertThrows(ImportFailure::class.java) { codec.decode("""{"unexpected":[]}""") }
        assertThrows(ImportFailure::class.java) { codec.decode("""{"schemaVersion":5,"services":[]}""") }
    }

    @Test fun googleMigrationFixtureAndMalformedPayload() {
        // One transfer record, using deliberately synthetic data.
        val bytes = byteArrayOf(10, 15, 10, 3, 102, 111, 111, 18, 4, 84, 101, 115, 116, 32, 1, 48, 2)
        val uri = "otpauth-migration://offline?data=" + java.util.Base64.getUrlEncoder().encodeToString(bytes)
        val entry = GoogleAuthMigrationParser.parse(uri).single()
        assertEquals("Test", entry.accountName)
        assertEquals("MZXW6", entry.secret)
        assertTrue(GoogleAuthMigrationParser.parse("otpauth-migration://offline?data=ChE").isEmpty())
    }

    @Test fun encryptedBackupRestoresAndRejectsWrongPasswordAndTampering() {
        val password = "fixture password".toCharArray()
        val data = codec.toJson(codec.decode(testUri).entries).toByteArray()
        val encrypted = KamiBackup.encrypt(data, password)
        assertTrue(KamiBackup.recognizes(encrypted))
        assertArrayEquals(data, KamiBackup.decrypt(encrypted, password))
        assertFalse(encrypted.contentEquals(KamiBackup.encrypt(data, password)))
        assertThrows(java.security.GeneralSecurityException::class.java) { KamiBackup.decrypt(encrypted, "wrong password".toCharArray()) }
        encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 1).toByte()
        assertThrows(java.security.GeneralSecurityException::class.java) { KamiBackup.decrypt(encrypted, password) }
    }

    @Test fun multiFrameTransferChecksWholePayloadAndSupportsOutOfOrderScan() {
        val payload = codec.toJson(List(12) { codec.decode(testUri).entries.single().copy(accountName = "fixture $it") })
        val frames = KamiQrTransfer.frames(payload, 12)
        assertTrue(frames.size > 1)
        val receiver = KamiQrTransfer.Collector()
        receiver.accept(frames.last())
        frames.drop(1).reversed().forEach { receiver.accept(it) }
        assertEquals(KamiQrTransfer.Message(payload, 12), receiver.accept(frames.first()).message)
        val corrupt = frames.first().let { it.substringBeforeLast(':') + ":" + "A".repeat(800) }
        assertThrows(IllegalArgumentException::class.java) {
            receiver.accept(corrupt)
            frames.drop(1).forEach { receiver.accept(it) }
        }
    }

    @Test fun appPasswordUsesIndependentSaltedVerifier() {
        val password = "a test password".toCharArray()
        val stored = PasswordVerifier.create(password)
        assertNotEquals(stored, PasswordVerifier.create(password))
        assertTrue(PasswordVerifier.matches(password, stored))
        assertFalse(PasswordVerifier.matches("not correct".toCharArray(), stored))
    }
}
