package com.auth.thekami.icons

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LogoDomainsTest {
    private val directory = LogoDomains(sequenceOf("stripe.com\tStripe", "paypal.com\tPayPal\tpaypal-search.com"))

    @Test fun resolvesLocalAliasesAndSubdomainsWithoutSendingTheOriginalLabel() {
        assertEquals("paypal.com", directory.match("Pay Pal"))
        assertEquals("paypal.com", directory.match("paypal-search.com"))
        assertEquals("stripe.com", directory.match("https://dashboard.stripe.com/"))
        assertEquals("x.com", directory.match("Twitter"))
        assertNull(directory.match("alex@stripe.com"))
        assertNull(directory.match("stripe.com.unknown.org"))
        assertNull(directory.match("Private Team"))
    }

    @Test fun onlyExplicitPublicHostnamesAreAccepted() {
        assertEquals("canva.com", LogoDomains.normalize(" WWW.Canva.COM "))
        for (value in listOf("127.0.0.1", "host.local", "name@work.org", "a.com:80", "a.com/file", "a.com?user=me", "a.com#fragment")) {
            assertNull(LogoDomains.normalize(value))
        }
    }
}
