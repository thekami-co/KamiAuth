package tech.thekami.kamiauth.otp

import javax.inject.Inject

/**
 * Single entry point the rest of the app calls to get a live code for an
 * [OtpAuthUri] entry, dispatching to TOTP or HOTP as needed.
 */
class OtpCodeGenerator @Inject constructor(
    private val hotpGenerator: HotpGenerator,
    private val totpGenerator: TotpGenerator
) {

    fun generate(entry: OtpAuthUri): OtpResult<OtpCode> {
        val secretBytes = try {
            Base32.decode(entry.secret)
        } catch (e: Exception) {
            return OtpResult.Failure(OtpError.InvalidSecret)
        }
        if (secretBytes.isEmpty()) return OtpResult.Failure(OtpError.InvalidSecret)

        return when (entry.type) {
            OtpType.TOTP -> totpGenerator.generate(
                secret = secretBytes,
                period = entry.period,
                digits = entry.digits,
                algorithm = entry.algorithm
            ).map { code ->
                OtpCode(
                    value = code,
                    secondsRemaining = totpGenerator.secondsRemaining(entry.period),
                    period = entry.period
                )
            }

            OtpType.HOTP -> hotpGenerator.generate(
                secret = secretBytes,
                counter = entry.counter,
                digits = entry.digits,
                algorithm = entry.algorithm
            ).map { code ->
                OtpCode(value = code, secondsRemaining = null, period = null)
            }
        }
    }
}
