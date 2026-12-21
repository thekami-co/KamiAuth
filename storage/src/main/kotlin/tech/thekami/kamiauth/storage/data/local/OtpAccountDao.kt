package tech.thekami.kamiauth.storage.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface OtpAccountDao {

    @Query("SELECT * FROM otp_accounts ORDER BY pinned DESC, displayOrder ASC, createdAt ASC, id ASC")
    fun observeAll(): Flow<List<OtpAccountEntity>>

    @Query("SELECT * FROM otp_accounts ORDER BY pinned DESC, displayOrder ASC, createdAt ASC, id ASC")
    suspend fun all(): List<OtpAccountEntity>

    @Query("UPDATE otp_accounts SET displayOrder = :position WHERE id = :id")
    suspend fun setOrder(id: String, position: Int)

    @Query("SELECT COUNT(*) FROM otp_accounts")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: OtpAccountEntity)

    @Query("UPDATE otp_accounts SET encryptedPayload = :payload WHERE id = :id")
    suspend fun updatePayload(id: String, payload: ByteArray)

    @Query("DELETE FROM otp_accounts WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE otp_accounts SET pinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean)
}
