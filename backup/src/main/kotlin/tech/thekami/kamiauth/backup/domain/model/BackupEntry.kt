package tech.thekami.kamiauth.backup.domain.model

import tech.thekami.kamiauth.otp.OtpAuthUri

/**
 * A single 2FA account entry as stored in the encrypted cloud backup.
 * [id] is a stable client-generated identifier so re-uploading an edited
 * entry overwrites the same Firestore document rather than duplicating it.
 */
data class BackupEntry(
    val id: String,
    val otpAuthUri: OtpAuthUri,
    val updatedAtEpochMillis: Long
)
