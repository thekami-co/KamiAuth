package tech.thekami.kamiauth.otp

import javax.inject.Inject

/**
 * RFC 6238 TOTP: HOTP with a moving counter derived from wall-clock time.
 * T0 (epoch start) is fixed at 0 per the spec's default.
 */
class TotpGenerator @Inject constructor(
    private val hotpGenerator: HotpGenerator,
    private val timeProvider: TimeProvider
) {
    fun currentTimeSeconds(): Long = timeProvider.currentTimeSeconds()

    fun generate(
        secret: ByteArray,
        period: Long = 30,
        digits: Int = 6,
        algorithm: OtpAlgorithm = OtpAlgorithm.SHA1,
        timestampSeconds: Long = timeProvider.currentTimeSeconds()
    ): OtpResult<String> {
        if (period <= 0) return OtpResult.Failure(OtpError.InvalidPeriod)
        val counter = timestampSeconds / period
        return hotpGenerator.generate(secret, counter, digits, algorithm)
    }

    /** Seconds until the current code expires — drives the UI countdown ring. */
    fun secondsRemaining(period: Long, timestampSeconds: Long = timeProvider.currentTimeSeconds()): Int {
        if (period <= 0) return 0
        val elapsed = Math.floorMod(timestampSeconds, period)
        return (period - elapsed).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }
}
