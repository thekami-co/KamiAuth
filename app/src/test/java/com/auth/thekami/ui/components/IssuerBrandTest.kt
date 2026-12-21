package com.auth.thekami.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IssuerBrandTest {
    @Test fun resolvesExplicitNamesAndDomains() {
        assertEquals(IssuerBrand.DISCORD, IssuerBrand.match(" Discord "))
        assertEquals(IssuerBrand.GITLAB, IssuerBrand.match("https://www.GitLab.com/"))
        assertEquals(IssuerBrand.PROTON, IssuerBrand.match("Proton Mail"))
        assertEquals(IssuerBrand.BITWARDEN, IssuerBrand.match("vault.bitwarden.com"))
    }

    @Test fun refusesUnknownIssuersAndSubstringMatches() {
        listOf(null, "", "not github", "github.com.example.org", "https://example.org/github.com", "me@gmail.com")
            .forEach { assertNull(IssuerBrand.match(it)) }
    }
}
