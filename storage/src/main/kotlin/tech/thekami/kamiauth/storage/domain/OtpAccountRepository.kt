package tech.thekami.kamiauth.storage.domain

import kotlinx.coroutines.flow.Flow
import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.storage.domain.model.OtpAccount

interface OtpAccountRepository {
    fun observeAccounts(): Flow<List<OtpAccount>>
    suspend fun addAccount(otpAuthUri: OtpAuthUri): StorageResult<OtpAccount>
    suspend fun updateAccount(id: String, otpAuthUri: OtpAuthUri): StorageResult<Unit>
    suspend fun deleteAccount(id: String): StorageResult<Unit>
    suspend fun setPinned(id: String, pinned: Boolean): StorageResult<Unit>
    suspend fun accountCount(): Int
}
