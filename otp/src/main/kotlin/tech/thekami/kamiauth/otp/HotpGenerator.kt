package tech.thekami.kamiauth.otp

import java.nio.ByteBuffer
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import kotlin.math.pow

/**
 * RFC 4226 HOTP: HOTP(K,C) = Truncate(HMAC(K,C)) mod 10^Digits.
 */
class HotpGenerator @Inject constructor() {

    fun generate(
        secret: ByteArray,
        counter: Long,
        digits: Int = 6,
        algorithm: OtpAlgorithm = OtpAlgorithm.SHA1
    ): OtpResult<String> {
        if (secret.isEmpty()) return OtpResult.Failure(OtpError.InvalidSecret)
        if (digits !in 6..10) return OtpResult.Failure(OtpError.InvalidDigits)

        return try {
            val counterBytes = ByteBuffer.allocate(8).putLong(counter).array()

            val mac = Mac.getInstance(algorithm.macAlgorithm)
            mac.init(SecretKeySpec(secret, algorithm.macAlgorithm))
            val hash = mac.doFinal(counterBytes)

            val offset = hash[hash.size - 1].toInt() and 0x0F
            val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
                ((hash[offset + 1].toInt() and 0xFF) shl 16) or
                ((hash[offset + 2].toInt() and 0xFF) shl 8) or
                (hash[offset + 3].toInt() and 0xFF)

            val modulus = 10.0.pow(digits).toInt()
            val code = (binary % modulus).toString().padStart(digits, '0')
            OtpResult.Success(code)
        } catch (e: Exception) {
            OtpResult.Failure(OtpError.GenerationFailed(e))
        }
    }
}
