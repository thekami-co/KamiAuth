package tech.thekami.kamiauth.storage.domain

import kotlinx.coroutines.flow.Flow
import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.storage.domain.model.OtpAccount

interface OtpAccountRepository {
    fun observeAccounts(): Flow<List<OtpAccount>>
    fun observeVault(): Flow<VaultSnapshot>
    suspend fun addAccount(otpAuthUri: OtpAuthUri): StorageResult<OtpAccount>
    /** Returns one outcome per input, in input order, after the transaction commits. */
    suspend fun importAccounts(entries: List<OtpAuthUri>): StorageResult<List<ImportWrite>>
    suspend fun updateAccount(id: String, otpAuthUri: OtpAuthUri): StorageResult<Unit>
    suspend fun deleteAccount(id: String): StorageResult<Unit>
    suspend fun setPinned(id: String, pinned: Boolean): StorageResult<Unit>
    suspend fun accountCount(): Int
    suspend fun moveAccount(id: String, offset: Int): StorageResult<Unit>
    suspend fun advanceCounter(id: String): StorageResult<Unit>
}

data class VaultSnapshot(val accounts: List<OtpAccount>, val unreadableCount: Int = 0)
enum class ImportWrite { IMPORTED, DUPLICATE }
