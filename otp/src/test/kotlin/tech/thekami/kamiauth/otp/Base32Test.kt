package tech.thekami.kamiauth.otp

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.text.Charsets.US_ASCII

class Base32Test {

    // RFC 4648 Section 10 test vectors
    private val vectors = listOf(
        "" to "",
        "f" to "MY======",
        "fo" to "MZXQ====",
        "foo" to "MZXW6===",
        "foob" to "MZXW6YQ=",
        "fooba" to "MZXW6YTB",
        "foobar" to "MZXW6YTBOI======"
    )

    @Test
    fun encode_matchesRfc4648Vectors() {
        for ((plain, expected) in vectors) {
            assertEquals(expected, Base32.encode(plain.toByteArray(US_ASCII)))
        }
    }

    @Test
    fun decode_matchesRfc4648Vectors() {
        for ((plain, encoded) in vectors) {
            assertArrayEquals(plain.toByteArray(US_ASCII), Base32.decode(encoded))
        }
    }

    @Test
    fun isValid_rejectsNonAlphabetCharacters() {
        assert(!Base32.isValid("this is not base32!!!"))
    }

    @Test
    fun isValid_acceptsRealSecret() {
        assert(Base32.isValid("JBSWY3DPEHPK3PXP"))
    }
}
