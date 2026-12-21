package tech.thekami.kamiauth.storage.data.local

import androidx.room.Entity
import androidx.room.ColumnInfo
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
    val pinned: Boolean,
    @ColumnInfo(defaultValue = "0") val lastUsedAt: Long = 0,
    @ColumnInfo(defaultValue = "0") val usageCount: Long = 0,
    val deletedAt: Long? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is OtpAccountEntity) return false
        return id == other.id &&
            encryptedPayload.contentEquals(other.encryptedPayload) &&
            displayOrder == other.displayOrder &&
            createdAt == other.createdAt &&
            pinned == other.pinned && lastUsedAt == other.lastUsedAt && usageCount == other.usageCount && deletedAt == other.deletedAt
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + encryptedPayload.contentHashCode()
        result = 31 * result + displayOrder
        result = 31 * result + createdAt.hashCode()
        result = 31 * result + pinned.hashCode()
        result = 31 * result + lastUsedAt.hashCode()
        result = 31 * result + usageCount.hashCode()
        result = 31 * result + (deletedAt?.hashCode() ?: 0)
        return result
    }
}
