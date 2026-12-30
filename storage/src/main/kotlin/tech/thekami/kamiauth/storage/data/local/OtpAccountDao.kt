package tech.thekami.kamiauth.storage.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface OtpAccountDao {

    @Query("SELECT * FROM otp_accounts WHERE deletedAt IS NULL ORDER BY pinned DESC, displayOrder ASC, createdAt ASC, id ASC")
    fun observeAll(): Flow<List<OtpAccountEntity>>

    @Query("SELECT * FROM otp_accounts WHERE deletedAt IS NULL ORDER BY pinned DESC, displayOrder ASC, createdAt ASC, id ASC")
    suspend fun all(): List<OtpAccountEntity>

    @Query("SELECT * FROM otp_accounts")
    suspend fun includingTrash(): List<OtpAccountEntity>

    @Query("UPDATE otp_accounts SET displayOrder = :position WHERE id = :id")
    suspend fun setOrder(id: String, position: Int)

    @Query("SELECT COUNT(*) FROM otp_accounts WHERE deletedAt IS NULL")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: OtpAccountEntity)

    @Query("UPDATE otp_accounts SET encryptedPayload = :payload WHERE id = :id AND deletedAt IS NULL")
    suspend fun updatePayload(id: String, payload: ByteArray)

    @Query("UPDATE otp_accounts SET deletedAt = :now WHERE id = :id AND deletedAt IS NULL")
    suspend fun trash(id: String, now: Long): Int

    @Query("SELECT * FROM otp_accounts WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeTrash(): Flow<List<OtpAccountEntity>>

    @Query("SELECT * FROM otp_accounts WHERE id = :id AND deletedAt > :cutoff")
    suspend fun restorable(id: String, cutoff: Long): OtpAccountEntity?

    @Query("UPDATE otp_accounts SET deletedAt = NULL, displayOrder = :position WHERE id = :id AND deletedAt IS NOT NULL")
    suspend fun restore(id: String, position: Int)

    @Query("DELETE FROM otp_accounts WHERE id = :id AND deletedAt IS NOT NULL")
    suspend fun erase(id: String): Int

    @Query("DELETE FROM otp_accounts WHERE deletedAt IS NOT NULL")
    suspend fun emptyTrash()

    @Query("DELETE FROM otp_accounts WHERE deletedAt <= :cutoff")
    suspend fun purgeTrash(cutoff: Long): Int

    @Query("UPDATE otp_accounts SET usageCount = CASE WHEN usageCount < 9223372036854775807 THEN usageCount + 1 ELSE usageCount END, lastUsedAt = :now WHERE id = :id AND deletedAt IS NULL")
    suspend fun recordCopy(id: String, now: Long)

    @Query("UPDATE otp_accounts SET pinned = :pinned WHERE id = :id AND deletedAt IS NULL")
    suspend fun setPinned(id: String, pinned: Boolean)
}
