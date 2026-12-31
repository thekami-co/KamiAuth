package com.auth.thekami.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class PinRetryTest {
    @Test fun sameBootIgnoresWallClockAndExpiresPrecisely() {
        for (wall in listOf(1L, 9_000_000_000L)) {
            val until = PinRetry.deadline(5, 2, 2, 31_000L, 1_001L, null, wall)
            assertEquals(30L, PinRetry.secondsLeft(until, 1_001L))
            assertEquals(1L, PinRetry.secondsLeft(until, 30_999L))
            assertEquals(0L, PinRetry.secondsLeft(until, 31_000L))
        }
    }

    @Test fun rebootPreservesBoundedWaitWithoutUsingAnOldUptime() {
        val until = PinRetry.deadline(7, 4, 5, 8_000_000L, 12_000L, null, 0L)
        assertEquals(48L, PinRetry.secondsLeft(until, 12_000L))
        assertEquals(0L, PinRetry.secondsLeft(until, 63_000L))
        assertEquals(0L, PinRetry.deadline(7, 4, 5, 0L, 12_000L, null, 0L))
    }

    @Test fun migrationCapsOldWaitAndDoesNotRestartExpiredLimits() {
        assertEquals(7_000L, PinRetry.deadline(3, null, 1, null, 2_000L, 500_000L, 1L))
        assertEquals(2_000L, PinRetry.deadline(3, null, 1, null, 2_000L, 8L, 12L))
        assertEquals(300_000L, PinRetry.delayMillis(100))
    }
}
