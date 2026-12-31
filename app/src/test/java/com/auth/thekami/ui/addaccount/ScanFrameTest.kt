package com.auth.thekami.ui.addaccount

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanFrameTest {
    @Test fun rotatedOffCenterCropUsesTheVisibleFrameRatherThanTheWholeImage() {
        val centers = listOf(300f to 200f, 520f to 300f, 980f to 520f, 200f to 980f)
        centers.forEachIndexed { i, (x, y) ->
            val frame = ScanFrame(1280, 720, i * 90, 100, 100, 500, 300)
            assertTrue(frame.contains(x, y))
            assertTrue(frame.contains(x + 59, y - 59))
            assertFalse(frame.contains(x + 61, y))
            assertFalse(frame.contains(x, y - 61))
        }
    }
}
