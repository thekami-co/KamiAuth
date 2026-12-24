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

    @Test fun resolvesNewBundledBrandsAndKeepsAmazonAndAwsDistinct() {
        mapOf(
            "Gmail" to IssuerBrand.GOOGLE,
            "https://mail.google.com/" to IssuerBrand.GOOGLE,
            "m.facebook.com" to IssuerBrand.FACEBOOK,
            "LinkedIn" to IssuerBrand.LINKEDIN,
            "Amazon.de" to IssuerBrand.AMAZON,
            "Amazon Web Services" to IssuerBrand.AWS,
            "https://signin.aws.amazon.com/" to IssuerBrand.AWS,
            "notion.so" to IssuerBrand.NOTION,
            "dash.cloudflare.com" to IssuerBrand.CLOUDFLARE,
            "Mozilla Firefox" to IssuerBrand.FIREFOX,
            "old.reddit.com" to IssuerBrand.REDDIT,
        ).forEach { (label, brand) -> assertEquals(label, brand, IssuerBrand.match(label)) }
    }

    @Test fun matchesAccountNameOnlyWhenIssuerIsAbsentOrBlank() {
        assertEquals(IssuerBrand.GOOGLE, IssuerBrand.match(null, " Gmail "))
        assertEquals(IssuerBrand.CLOUDFLARE, IssuerBrand.match("   ", "Cloudflare"))
        assertEquals(IssuerBrand.LINKEDIN, IssuerBrand.match("", "LinkedIn"))
        assertEquals(IssuerBrand.AWS, IssuerBrand.match("AWS", "Amazon"))
        assertNull(IssuerBrand.match("Acme", "Gmail"))
        assertNull(IssuerBrand.match(null, "someone@gmail.com"))
        assertNull(IssuerBrand.match(null, "linkedin.com.example.org"))
        assertNull(IssuerBrand.match(null, "PyPI"))
    }
}
