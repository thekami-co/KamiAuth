package com.auth.thekami.fileio

import com.auth.thekami.migration.GoogleAuthMigrationParser
import com.auth.thekami.migration.KamiQrTransfer
import com.auth.thekami.migration.ProtobufWriter
import java.util.Base64
import org.junit.Assert.*
import org.junit.Test
import tech.thekami.kamiauth.otp.*

class QrImportTest {
    private val codec = AccountFileCodec(OtpAuthUriBuilder(), OtpAuthUriParser())
    private val scan = QrImport(codec)
    private val sample = OtpAuthUri(OtpType.TOTP, "demo", "Example", "MZXW6")

    @Test fun galleryCanFinishBeforeRepeatsAndCorruptionResetsProgress() {
        val entries = List(6) { sample.copy(accountName = "demo-$it") }
        val frames = KamiQrTransfer.frames(codec.toJson(entries), entries.size)
        assertTrue(frames.size > 1)
        assertNull(scan.accept(frames.dropLast(1)))
        val last = frames.last()
        val start = last.lastIndexOf(':') + 1
        val damaged = last.replaceRange(start, start + 1, if (last[start] == 'A') "B" else "A")
        assertThrows(ImportFailure::class.java) { scan.accept(listOf(damaged)) }
        assertNull(scan.progress)
        assertNull(scan.accept(frames.dropLast(1)))
        assertEquals(entries, scan.accept(listOf(last, frames.first()))!!.entries)
    }

    @Test fun mixedImageIsAtomicEvenWhenItWouldFinishAnExistingTransfer() {
        val entries = List(8) { sample.copy(accountName = "demo-$it") }
        val frames = KamiQrTransfer.frames(codec.toJson(entries), entries.size)
        val other = KamiQrTransfer.frames(codec.toJson(listOf(sample)), 1).first()
        assertThrows(ImportFailure::class.java) { scan.accept(listOf(frames.first(), other)) }
        assertNull(scan.progress)
        assertNull(scan.accept(listOf(frames.first())))
        val progress = scan.progress
        assertThrows(ImportFailure::class.java) { scan.accept(frames.drop(1) + other) }
        assertEquals(progress, scan.progress)
        assertEquals(entries, scan.accept(frames.drop(1))!!.entries)
    }

    @Test fun googleIssuerPrefixMatchesExistingAccountWithOrWithoutSeparateIssuer() {
        val result = scan.accept(listOf(google(1, name = "Example:demo"),
            google(0, name = "example: demo", issuer = "Example")))!!
        assertEquals(listOf(sample, sample), result.entries)
        val review = ImportReview.prepare(result, listOf(sample))
        assertTrue(review.rows.all { it.status == ImportStatus.DUPLICATE })
    }

    @Test fun googleUnknownAlgorithmDoesNotReplaceOrDiscardOtherAccounts() {
        val result = scan.accept(listOf(google(0, algorithm = 4), google(1, name = "team:demo", issuer = "Example")))!!
        val review = ImportReview.prepare(result, emptyList())
        assertEquals(ImportStatus.UNSUPPORTED, review.rows.first().status)
        assertEquals(ImportStatus.REVIEW, review.rows.last().status)
        assertTrue(review.pendingAccounts.isEmpty())
        assertEquals("team:demo", review.choose(1, true).pendingAccounts.single().accountName)
    }

    @Test fun emptySuffixUsesServiceAndOldPrefixesRequireReview() {
        val result = scan.accept(listOf(google(0, name = "Example:", issuer = "Example"),
            google(1, name = "Example:Example:demo", issuer = "Example")))!!
        assertEquals("Example", result.entries.first().accountName)
        val review = ImportReview.prepare(result, listOf(sample))
        assertEquals(ImportStatus.REVIEW, review.rows.last().status)
        assertEquals(listOf(result.entries.first()), review.choose(1, false).pendingAccounts)
    }

    private fun google(index: Long, id: Long = 123, name: String = "account-$index", issuer: String? = null, algorithm: Long = 1): String {
        val entry = ProtobufWriter().apply {
            writeLengthDelimited(1, byteArrayOf(102, 111, 111))
            writeLengthDelimited(2, name.encodeToByteArray())
            if (issuer != null) writeLengthDelimited(3, issuer.encodeToByteArray())
            writeVarintField(4, algorithm)
            writeVarintField(6, 2)
        }
        val payload = ProtobufWriter().apply {
            writeLengthDelimited(1, entry.toByteArray())
            writeVarintField(2, 1)
            writeVarintField(3, 2)
            if (index != 0L) writeVarintField(4, index)
            writeVarintField(5, id)
        }
        return "otpauth-migration://offline?data=" + Base64.getUrlEncoder().encodeToString(payload.toByteArray())
    }

    @Test fun googlePartsAreOrderedAndCannotMixOrOverwrite() {
        assertTrue(GoogleAuthMigrationParser.parse(google(0)).isEmpty())
        assertNull(scan.accept(listOf(google(1))))
        val progress = scan.progress
        assertNull(scan.accept(listOf(google(1))))
        assertEquals(progress, scan.progress)
        assertThrows(ImportFailure::class.java) { scan.accept(listOf(google(0, id = 456))) }
        assertThrows(ImportFailure::class.java) { scan.accept(listOf(google(1, name = "wrong"))) }
        assertThrows(ImportFailure::class.java) { scan.accept(listOf(google(2))) }
        assertThrows(ImportFailure::class.java) { scan.accept(listOf(OtpAuthUriBuilder().build(sample))) }
        assertEquals(listOf("account-0", "account-1"), scan.accept(listOf(google(0)))!!.entries.map { it.accountName })
        assertNull(scan.progress)
    }

    @Test fun galleryReadsMultipleCodesAndKeepsInvalidRowsVisible() {
        val a = OtpAuthUriBuilder().build(sample)
        val b = OtpAuthUriBuilder().build(sample.copy(accountName = "second"))
        val result = scan.accept(listOf("not a credential", a, b, a))!!
        assertEquals(2, result.entries.size)
        assertEquals(1, result.skipped)
        assertEquals(2, scan.accept(listOf(google(1), google(0)))!!.entries.size)
    }

    @Test fun resetDiscardsIncompleteGoogleAndKamiTransfers() {
        assertNull(scan.accept(listOf(google(1))))
        scan.clear()
        val rows = List(12) { sample.copy(accountName = "sample-$it") }
        val frames = KamiQrTransfer.frames(codec.toJson(rows), rows.size)
        assertNull(scan.accept(listOf(frames.first())))
        assertThrows(ImportFailure::class.java) { scan.accept(listOf(google(1))) }
        scan.clear()
        assertEquals(rows, scan.accept(frames.reversed())!!.entries)
        assertNull(scan.accept(listOf(google(0))))
    }

    @Test fun counterDifferencesAreVisibleAndNeverOverwriteStoredProgress() {
        val low = sample.copy(type = OtpType.HOTP, counter = 1)
        val high = low.copy(counter = 99)
        for ((saved, incoming) in listOf(low to high, high to low)) {
            val review = ImportReview.prepare(codec.decode(codec.toJson(listOf(incoming))), listOf(saved))
            assertTrue(review.pendingAccounts.isEmpty())
            assertEquals(ImportStatus.DUPLICATE, review.rows.single().status)
            assertTrue(review.rows.single().detail.orEmpty().contains("counter mismatch"))
        }
        val repeated = ImportReview.prepare(codec.decode(codec.toJson(listOf(low, high))), emptyList())
        assertTrue(repeated.pendingAccounts.isEmpty())
        assertEquals(listOf(high), repeated.choose(1, true).pendingAccounts)
        assertEquals(listOf(low), repeated.choose(1, true).choose(0, true).pendingAccounts)
        assertTrue(repeated.choose(1, false).pendingAccounts.isEmpty())
        assertTrue(repeated.rows.last().detail.orEmpty().contains("counter mismatch"))
    }
}
