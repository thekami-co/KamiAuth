package tech.thekami.kamiauth.otp

/** An exact provisioning identity, independent of Base32 formatting and HOTP progress. */
fun OtpAuthUri.provisioningIdentity(): OtpAuthUri = copy(
    issuer = issuer?.trim()?.lowercase()?.ifBlank { null },
    accountName = accountName.trim().lowercase(),
    secret = Base32.decode(secret).let { decoded ->
        try { Base32.encode(decoded) } finally { decoded.fill(0) }
    },
    period = if (type == OtpType.TOTP) period else 30L,
    counter = 0L
)
