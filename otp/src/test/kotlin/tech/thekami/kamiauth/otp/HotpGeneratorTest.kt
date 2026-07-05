package tech.thekami.kamiauth.otp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.text.Charsets.US_ASCII

class HotpGeneratorTest {

    private val generator = HotpGenerator()

    // RFC 4226 Appendix D test vectors, secret = "12345678901234567890" (ASCII)
    private val expectedCodes = listOf(
        "755224", "287082", "359152", "969429", "338314",
        "254676", "287922", "162583", "399871", "520489"
    )

    @Test
    fun rfc4226TestVectors_produceExpectedCodes() {
        val secret = "12345678901234567890".toByteArray(US_ASCII)

        expectedCodes.forEachIndexed { counter, expected ->
            val result = generator.generate(secret, counter.toLong(), digits = 6, algorithm = OtpAlgorithm.SHA1)
            assertTrue(result is OtpResult.Success)
            assertEquals(expected, (result as OtpResult.Success).value)
        }
    }

    @Test
    fun emptySecret_returnsFailure() {
        val result = generator.generate(ByteArray(0), 0L)
        assertTrue(result is OtpResult.Failure)
        assertEquals(OtpError.InvalidSecret, (result as OtpResult.Failure).error)
    }

    @Test
    fun digitsOutOfRange_returnsFailure() {
        val secret = "12345678901234567890".toByteArray(US_ASCII)
        val result = generator.generate(secret, 0L, digits = 4)
        assertTrue(result is OtpResult.Failure)
        assertEquals(OtpError.InvalidDigits, (result as OtpResult.Failure).error)
    }
}
