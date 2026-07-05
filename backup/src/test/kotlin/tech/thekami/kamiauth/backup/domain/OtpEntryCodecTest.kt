package tech.thekami.kamiauth.backup.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import tech.thekami.kamiauth.otp.OtpAlgorithm
import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.otp.OtpType

class OtpEntryCodecTest {

    private val codec = OtpEntryCodec()

    @Test
    fun encodeThenDecode_totpEntry_roundTrips() {
        val original = OtpAuthUri(
            type = OtpType.TOTP,
            accountName = "kami@thekami.tech",
            issuer = "TheKami",
            secret = "JBSWY3DPEHPK3PXP",
            algorithm = OtpAlgorithm.SHA256,
            digits = 6,
            period = 30
        )

        val encoded = codec.encode(original)
        val decoded = codec.decode(encoded)

        assertEquals(original, decoded)
    }

    @Test
    fun encodeThenDecode_hotpEntryWithNullIssuer_roundTrips() {
        val original = OtpAuthUri(
            type = OtpType.HOTP,
            accountName = "kami@thekami.tech",
            issuer = null,
            secret = "JBSWY3DPEHPK3PXP",
            algorithm = OtpAlgorithm.SHA1,
            digits = 8,
            counter = 42
        )

        val encoded = codec.encode(original)
        val decoded = codec.decode(encoded)

        assertEquals(original, decoded)
    }

    @Test
    fun decode_malformedInput_returnsNull() {
        assertEquals(null, codec.decode("not-a-valid-encoded-entry"))
    }
}
