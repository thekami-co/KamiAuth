package tech.thekami.kamiauth.storage.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * [encryptedPayload] is the AES-256-GCM ciphertext of a serialized
 * otpauth:// URI, encrypted via core:crypto's Keystore-bound cipher.
 * The plaintext secret never touches disk in any form.
 */
@Entity(tableName = "otp_accounts")
data class OtpAccountEntity(
    @PrimaryKey val id: String,
    val encryptedPayload: ByteArray,
    val displayOrder: Int,
    val createdAt: Long,
    val pinned: Boolean
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is OtpAccountEntity) return false
        return id == other.id &&
            encryptedPayload.contentEquals(other.encryptedPayload) &&
            displayOrder == other.displayOrder &&
            createdAt == other.createdAt &&
            pinned == other.pinned
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + encryptedPayload.contentHashCode()
        result = 31 * result + displayOrder
        result = 31 * result + createdAt.hashCode()
        result = 31 * result + pinned.hashCode()
        return result
    }
}
