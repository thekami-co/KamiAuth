package tech.thekami.kamiauth.auth.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmailValidatorTest {

    @Test
    fun validEmails_returnTrue() {
        assertTrue(EmailValidator.isValid("kami@thekami.tech"))
        assertTrue(EmailValidator.isValid("shoudo.dev@gmail.com"))
        assertTrue(EmailValidator.isValid("  kami@thekami.tech  "))
    }

    @Test
    fun invalidEmails_returnFalse() {
        assertFalse(EmailValidator.isValid("not-an-email"))
        assertFalse(EmailValidator.isValid("missing@domain"))
        assertFalse(EmailValidator.isValid("@thekami.tech"))
        assertFalse(EmailValidator.isValid(""))
    }
}
