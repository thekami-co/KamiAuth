package com.auth.thekami.settings

import org.junit.Assert.assertEquals
import org.junit.Test
import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.otp.OtpType
import tech.thekami.kamiauth.storage.domain.model.OtpAccount

class AccountSortTest {
    private fun account(id: String, issuer: String?, name: String, added: Long, last: Long, count: Long) =
        OtpAccount(id, OtpAuthUri(OtpType.TOTP, name, issuer, "MZXW6"), added, false, last, count)

    private val custom = listOf(
        account("a", "Zulu", "Amy", 20, 0, 0),
        account("b", "  alpha ", "zoe", 30, 15, 8),
        account("c", null, "Beta", 10, 32, 2),
        account("d", "Alpha", "Dave", 40, 30, 8)
    )

    private fun ids(mode: AccountSort) = custom.orderedBy(mode).joinToString("") { it.id }

    @Test fun alphabeticModesUseTheRightLabelAndKeepCustomOrderIntact() {
        assertEquals("dbca", ids(AccountSort.ISSUER))
        assertEquals("acdb", ids(AccountSort.ISSUER_DESC))
        assertEquals("acdb", ids(AccountSort.ACCOUNT))
        assertEquals("abcd", ids(AccountSort.MANUAL))
    }

    @Test fun usageAndCreationTimesAreIndependentAndUnusedAccountsStayStable() {
        assertEquals("cdba", ids(AccountSort.RECENT))
        assertEquals("dbca", ids(AccountSort.FREQUENT))
        assertEquals("dbac", ids(AccountSort.NEWEST))
        assertEquals("cabd", ids(AccountSort.OLDEST))
        val unused = custom.map { it.copy(usageCount = 0, lastUsedAt = 0) }
        assertEquals(unused, unused.orderedBy(AccountSort.FREQUENT))
        assertEquals(unused, unused.orderedBy(AccountSort.RECENT))
    }
}
