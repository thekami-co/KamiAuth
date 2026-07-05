package tech.thekami.kamiauth.otp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OtpAuthUriParserTest {

    private val parser = OtpAuthUriParser()
    private val builder = OtpAuthUriBuilder()

    @Test
    fun parse_validTotpUri_returnsExpectedFields() {
        val uri = "otpauth://totp/TheKami:kami@thekami.tech?secret=JBSWY3DPEHPK3PXP" +
            "&issuer=TheKami&algorithm=SHA1&digits=6&period=30"

        val result = parser.parse(uri)
        assertTrue(result is OtpResult.Success)
        val parsed = (result as OtpResult.Success).value

        assertEquals(OtpType.TOTP, parsed.type)
        assertEquals("kami@thekami.tech", parsed.accountName)
        assertEquals("TheKami", parsed.issuer)
        assertEquals("JBSWY3DPEHPK3PXP", parsed.secret)
        assertEquals(OtpAlgorithm.SHA1, parsed.algorithm)
        assertEquals(6, parsed.digits)
        assertEquals(30L, parsed.period)
    }

    @Test
    fun parse_hotpUriMissingCounter_returnsFailure() {
        val uri = "otpauth://hotp/TheKami:kami@thekami.tech?secret=JBSWY3DPEHPK3PXP"
        val result = parser.parse(uri)
        assertTrue(result is OtpResult.Failure)
        assertEquals(OtpError.MissingCounter, (result as OtpResult.Failure).error)
    }

    @Test
    fun parse_missingSecret_returnsFailure() {
        val uri = "otpauth://totp/TheKami:kami@thekami.tech?issuer=TheKami"
        val result = parser.parse(uri)
        assertTrue(result is OtpResult.Failure)
        assertEquals(OtpError.MissingSecret, (result as OtpResult.Failure).error)
    }

    @Test
    fun parse_invalidScheme_returnsFailure() {
        val result = parser.parse("http://totp/account?secret=JBSWY3DPEHPK3PXP")
        assertTrue(result is OtpResult.Failure)
        assertEquals(OtpError.InvalidUri, (result as OtpResult.Failure).error)
    }

    @Test
    fun buildThenParse_roundTripsToSameEntry() {
        val original = OtpAuthUri(
            type = OtpType.TOTP,
            accountName = "kami@thekami.tech",
            issuer = "TheKami",
            secret = "JBSWY3DPEHPK3PXP",
            algorithm = OtpAlgorithm.SHA256,
            digits = 6,
            period = 30
        )

        val uri = builder.build(original)
        val result = parser.parse(uri)
        assertTrue(result is OtpResult.Success)
        assertEquals(original, (result as OtpResult.Success).value)
    }
}
