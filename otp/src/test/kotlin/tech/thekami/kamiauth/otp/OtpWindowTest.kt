package tech.thekami.kamiauth.otp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OtpWindowTest {
    @Test fun nextWindowBecomesCurrentAtBoundary() {
        val before = OtpWindow.at(89, 45)
        val after = OtpWindow.at(90, 45)
        assertEquals(OtpWindow(1, 90, 1), before)
        assertEquals(OtpWindow(2, 135, 45), after)
    }

    @Test fun invalidAndOverflowingWindowsAreRejected() {
        assertNull(OtpWindow.at(10, 0))
        assertNull(OtpWindow.at(-1, 30))
        assertNull(OtpWindow.at(Long.MAX_VALUE, 30))
    }
}
