package com.auth.thekami.fileio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HtmlLayoutTest {
    @Test fun handlesExtraClassesAndWrappedBase64AndSkipsUnrelatedImages() {
        val html = """<section id="one" class = 'print otp-entry-card extra'>
            <img data-src="data:image/png;base64,CCCC">
            <img src="data:image/png;base64,AAAA"><img src='data:image/png;base64,BB
                BB'></section><section class="otp-entry-card"></section>"""
        val seen = mutableListOf<String>()
        assertTrue(EnteHtmlExport.recognizes(html))
        assertFalse(EnteHtmlExport.recognizes("{\"html\":\"" + html))
        val decoded = EnteHtmlExport.decode(html, { seen.add(it); if (it == "BBBB") "otpauth://totp/Test" else null },
            { source, _ -> ImportRow(source, "Test", null) })
        assertEquals(listOf("AAAA", "BBBB"), seen)
        assertEquals(2, decoded.rows.size)
        assertEquals("Test", decoded.rows.first().label)
        assertTrue(decoded.rows.last().problem != null)
    }
}
