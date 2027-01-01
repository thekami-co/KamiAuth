package com.auth.thekami.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchTermsTest {
    private val entries = listOf(
        SearchTerms("Unlock method", "security PIN fingerprint biometric"),
        SearchTerms("Change PIN", "security"),
        SearchTerms("Import accounts", "data backup Aegis"),
        SearchTerms("Create secure backup", "data Aegis encrypted")
    )
    private fun results(input: String) = entries.rankedMatches(input) { it }.map { it.label }

    @Test fun matchesEveryPrefixAndPrioritisesVisibleLabels() {
        for (text in listOf("p", "pi", "pin")) assertEquals("change pin", results(text).first())
        assertEquals(listOf("unlock method"), results("  FING-er  sec "))
        assertEquals(listOf("import accounts"), results("aeg   im"))
        assertEquals("create secure backup", results("back").first())
        assertEquals(emptyList<String>(), results("   "))
    }
}
