package com.auth.thekami.fileio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class EnteKdfLimitsTest {
    private val mib = 1024L * 1024L

    @Test fun acceptsSensitiveAndFallbackProfilesWrittenByEnte() {
        for ((memoryMiB, operations) in listOf(1024L to 4L, 512L to 8L, 256L to 16L,
            128L to 32L, 64L to 64L, 32L to 128L, 16L to 256L, 8L to 512L)) {
            EnteKdfLimits.validate(memoryMiB * mib, operations)
        }
    }

    @Test fun rejectsMalformedOrExcessiveInputsWithoutOverflow() {
        val invalid = listOf(0L to 4L, 8193L to 4L, mib to -1L, 1024L * mib to 5L,
            1025L * mib to 1L, 8L * mib to 513L, Long.MAX_VALUE to Long.MAX_VALUE,
            (Long.MAX_VALUE - 1023L) to Long.MAX_VALUE, mib to Long.MAX_VALUE)
        for ((memory, operations) in invalid) {
            assertThrows(ImportFailure::class.java) { EnteKdfLimits.validate(memory, operations) }
        }
    }

    @Test fun nativeBudgetLeavesSystemHeadroom() {
        fun budget(total: Long = 6144, available: Long = 2048, threshold: Long = 384,
                   low: Boolean = false, lowRam: Boolean = false, is64Bit: Boolean = true) =
            EnteKdfLimits.androidBudget(total * mib, available * mib, threshold * mib, low, lowRam, is64Bit)

        assertEquals(1024 * mib, budget())
        assertEquals(768 * mib, budget(total = 3072))
        assertEquals(640 * mib, budget(available = 1024))
        assertEquals(256 * mib, budget(is64Bit = false))
        assertEquals(256 * mib, budget(lowRam = true))
        assertEquals(0L, budget(low = true))
        assertEquals(0L, budget(available = 384))
        EnteKdfLimits.requireBudget(1024 * mib, budget())
        val error = assertThrows(ImportFailure::class.java) {
            EnteKdfLimits.requireBudget(1024 * mib, budget(available = 1024))
        }
        assertTrue(error.message.orEmpty().contains("1024 MiB"))
    }
}
