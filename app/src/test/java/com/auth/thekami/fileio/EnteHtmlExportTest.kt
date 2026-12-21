package com.auth.thekami.fileio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import tech.thekami.kamiauth.otp.OtpAuthUriBuilder
import tech.thekami.kamiauth.otp.OtpAuthUriParser

class EnteHtmlExportTest {
    @Test fun keepsOneResultPerSectionAndNeverRequestsRemoteImages() {
        val html = """
            <section class="otp-entry-card"><img src="data:image/png;base64,AAAA" alt="QR Code"></section>
            <section class="otp-entry-card"><img src="https://example.invalid/logo.png"></section>
            <section class="otp-entry-card"><img src="data:image/png;base64,BBBB" alt="QR Code"></section>
        """.trimIndent()
        val seen = mutableListOf<String>()
        val codec = AccountFileCodec(OtpAuthUriBuilder(), OtpAuthUriParser())
        val decoded = EnteHtmlExport.decode(html, { image ->
            seen.add(image)
            if (image == "AAAA") "otpauth://totp/Example:User?secret=MZXW6&digits=8&period=45"
            else "otpauth://steam/Example:User?secret=MZXW6"
        }, codec::qrRow)
        assertEquals(listOf("AAAA", "BBBB"), seen)
        assertEquals(45L, decoded.entries.single().period)
        assertEquals(listOf(ImportStatus.READY, ImportStatus.INVALID, ImportStatus.UNSUPPORTED),
            ImportReview.prepare(decoded, emptyList()).rows.map { it.status })
        assertFalse(EnteHtmlExport.recognizes("<html><img src='https://example.invalid'></html>"))
    }
}
