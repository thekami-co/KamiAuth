package com.auth.thekami.ui.otplist

import org.junit.Assert.assertEquals
import org.junit.Test

class AccountLabelTest {
    @Test fun hiddenNamesNeverBecomeAnIssuerFallback() {
        for (issuer in listOf(null, "", "  ")) {
            assertEquals("Account 123456", accountLabel(issuer, "private@example.com", false, "Account 123456"))
            assertEquals("private@example.com", accountLabel(issuer, "private@example.com", true, "Account 123456"))
        }
    }

    @Test fun sameServiceKeepsItsLabelForBothAccounts() {
        for (name in listOf("work@example.com", "personal@example.com")) {
            assertEquals("Example", accountLabel("Example", name, false, "Account"))
        }
    }
}
