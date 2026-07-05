package tech.thekami.kamiauth.otp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.text.Charsets.US_ASCII

class TotpGeneratorTest {

    private val hotpGenerator = HotpGenerator()

    private val sha1Secret = "12345678901234567890".toByteArray(US_ASCII)
    private val sha256Secret = "12345678901234567890123456789012".toByteArray(US_ASCII)
    private val sha512Secret =
        "1234567890123456789012345678901234567890123456789012345678901234".toByteArray(US_ASCII)

    private data class Vector(
        val timeSeconds: Long,
        val sha1: String,
        val sha256: String,
        val sha512: String
    )

    // RFC 6238 Appendix B test vectors, digits = 8, period = 30, T0 = 0
    private val vectors = listOf(
        Vector(59L, "94287082", "46119246", "90693936"),
        Vector(1111111109L, "07081804", "68084774", "25091201"),
        Vector(1111111111L, "14050471", "67062674", "99943326"),
        Vector(1234567890L, "89005924", "91819424", "93441116"),
        Vector(2000000000L, "69279037", "90698825", "38618901"),
        Vector(20000000000L, "65353130", "77737706", "47863826")
    )

    private class FixedTimeProvider(private val fixedSeconds: Long) : TimeProvider {
        override fun currentTimeSeconds(): Long = fixedSeconds
    }

    @Test
    fun rfc6238TestVectors_produceExpectedCodesAcrossAlgorithms() {
        for (vector in vectors) {
            val generator = TotpGenerator(hotpGenerator, FixedTimeProvider(vector.timeSeconds))

            val sha1Result = generator.generate(sha1Secret, period = 30, digits = 8, algorithm = OtpAlgorithm.SHA1)
            assertTrue(sha1Result is OtpResult.Success)
            assertEquals(vector.sha1, (sha1Result as OtpResult.Success).value)

            val sha256Result = generator.generate(sha256Secret, period = 30, digits = 8, algorithm = OtpAlgorithm.SHA256)
            assertTrue(sha256Result is OtpResult.Success)
            assertEquals(vector.sha256, (sha256Result as OtpResult.Success).value)

            val sha512Result = generator.generate(sha512Secret, period = 30, digits = 8, algorithm = OtpAlgorithm.SHA512)
            assertTrue(sha512Result is OtpResult.Success)
            assertEquals(vector.sha512, (sha512Result as OtpResult.Success).value)
        }
    }

    @Test
    fun secondsRemaining_countsDownWithinPeriod() {
        val generator = TotpGenerator(hotpGenerator, FixedTimeProvider(59L))
        // 59 % 30 = 29 elapsed, so 1 second remains in this window
        assertEquals(1, generator.secondsRemaining(period = 30, timestampSeconds = 59L))
    }

    @Test
    fun invalidPeriod_returnsFailure() {
        val generator = TotpGenerator(hotpGenerator, FixedTimeProvider(59L))
        val result = generator.generate(sha1Secret, period = 0)
        assertTrue(result is OtpResult.Failure)
        assertEquals(OtpError.InvalidPeriod, (result as OtpResult.Failure).error)
    }
}
