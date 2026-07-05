package tech.thekami.kamiauth.storage.domain.model

import tech.thekami.kamiauth.otp.OtpAuthUri

data class OtpAccount(
    val id: String,
    val otpAuthUri: OtpAuthUri,
    val createdAt: Long,
    val pinned: Boolean
)
