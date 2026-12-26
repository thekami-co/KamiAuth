package com.auth.thekami.fileio

import org.junit.Test
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse

class ExportVerificationTest {
    @Test fun requiresAnExactReadBackAcrossBufferBoundaries() {
        val expected = ByteArray(16_385) { it.toByte() }
        assertTrue(expected.inputStream().matchesExport(expected))
        assertFalse(expected.copyOf(8192).inputStream().matchesExport(expected))
        assertFalse((expected + byteArrayOf(0)).inputStream().matchesExport(expected))
        assertFalse(expected.copyOf().also { it[8192] = 5 }.inputStream().matchesExport(expected))
    }
}
