package com.auth.thekami.ui.lock

import org.junit.Assert.assertEquals
import org.junit.Test

class PinKeyActionTest {
    @Test fun bottomRowPreservesLeadingZerosAndCorrectsOnlyTheLastDigit() {
        val keys = PinKeyAction.entries
        val typed = listOf(10, 10, 0, 9, 2, 11, 1).fold("") { digits, index -> keys[index].applyTo(digits) }
        assertEquals("0012", typed)
        assertEquals("", keys.last().applyTo(""))
    }
}
