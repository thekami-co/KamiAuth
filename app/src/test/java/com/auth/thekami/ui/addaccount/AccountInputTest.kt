package com.auth.thekami.ui.addaccount

import com.auth.thekami.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import tech.thekami.kamiauth.otp.Base32

class AccountInputTest {
    @Test fun rejectsOversizeKeysInsteadOfSavingTheirValidPrefix() {
        val prefix = Base32.encode(ByteArray(320) { it.toByte() })
        assertNull(AccountInput.keyError(prefix))
        assertEquals(R.string.key_limit, AccountInput.keyError(prefix + "AAAA"))
        assertEquals(R.string.key_required, AccountInput.keyError("   "))
        assertEquals(R.string.key_invalid, AccountInput.keyError("not a key!"))
    }

    @Test fun doesNotStripPastedSignsOrDecimalPoints() {
        for (bad in listOf("-1", "3.0", "30s", "", "9223372036854775808")) {
            assertNull(AccountInput.parameter(bad, true))
            assertNull(AccountInput.parameter(bad, false))
        }
        assertEquals(0L, AccountInput.parameter("0", false))
        assertNull(AccountInput.parameter("0", true))
        assertEquals(86_400L, AccountInput.parameter("86400", true))
        assertEquals(90_000L, AccountInput.parameter("90000", true))
        assertNull(AccountInput.parameter("9223372036854775808", true))
    }

    @Test fun checksTagLimitsAfterTrimmingAndRemovingDuplicates() {
        assertEquals(listOf("one", "two"), AccountInput.parseTags(" one, two,, one "))
        assertNull(AccountInput.parseTags("a".repeat(41)))
        assertNull(AccountInput.parseTags((1..21).joinToString(",")))
        assertEquals(20, AccountInput.parseTags((1..20).joinToString(",") + ", 20")?.size)
    }
}
