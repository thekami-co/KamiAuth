package tech.thekami.kamiauth.otp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OtpProvisioningValidationTest {
    private val parser = OtpAuthUriParser()

    @Test fun percentEscapesAreDecodedOnce() {
        val result = parser.parse("otpauth://totp/Example%3AUser%2Btag%2540?secret=MZXW6&issuer=A%26B")
        val entry = (result as OtpResult.Success).value
        assertEquals("User+tag%40", entry.accountName)
        assertEquals("A&B", entry.issuer)
        assertEquals(entry, (parser.parse(OtpAuthUriBuilder().build(entry)) as OtpResult.Success).value)
    }

    @Test fun rejectsInvalidParametersAndEmptyDecodedSecrets() {
        listOf("secret=A", "secret=MZXW6&digits=no", "secret=MZXW6&period=0", "secret=MZXW6&algorithm=MD5")
            .forEach { assertTrue(parser.parse("otpauth://totp/Example?$it") is OtpResult.Failure) }
        assertTrue(parser.parse("otpauth://hotp/Example?secret=MZXW6&counter=-1") is OtpResult.Failure)
    }

    @Test fun duplicateIdentityIgnoresProgressAndCosmeticFormatting() {
        val entry = OtpAuthUri(OtpType.HOTP, "EXAMPLE", "Issuer", "mzxw-6===", counter = 300)
        assertEquals(entry.provisioningIdentity(), entry.copy(accountName = " example ", issuer = "issuer",
            secret = "MZXW6", counter = 0).provisioningIdentity())
    }
}
