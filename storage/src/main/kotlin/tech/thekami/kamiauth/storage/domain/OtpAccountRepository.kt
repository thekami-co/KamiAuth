package tech.thekami.kamiauth.storage.domain

import kotlinx.coroutines.flow.Flow
import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.storage.domain.model.OtpAccount
import tech.thekami.kamiauth.storage.domain.model.AccountDetails

interface OtpAccountRepository {
    fun observeAccounts(): Flow<List<OtpAccount>>
    fun observeVault(): Flow<VaultSnapshot>
    /** Home only. The first emission may contain just the leading cards in saved order. */
    fun observeHome(): Flow<HomeSnapshot>
    suspend fun addAccount(otpAuthUri: OtpAuthUri, details: AccountDetails = AccountDetails()): StorageResult<OtpAccount>
    /** Returns one outcome per input, in input order, after the transaction commits. */
    suspend fun importAccounts(entries: List<ImportAccount>): StorageResult<List<ImportWrite>>
    suspend fun updateAccount(id: String, otpAuthUri: OtpAuthUri, details: AccountDetails? = null): StorageResult<Unit>
    suspend fun deleteAccount(id: String): StorageResult<Unit>
    suspend fun setPinned(id: String, pinned: Boolean): StorageResult<Unit>
    suspend fun changeSelection(ids: Set<String>, change: SelectionChange): StorageResult<Unit>
    suspend fun accountCount(): Int
    suspend fun moveAccount(id: String, offset: Int): StorageResult<Unit>
    suspend fun saveOrder(original: List<String>, updated: List<String>, beforeCommit: suspend () -> Unit = {}): StorageResult<Unit>
    suspend fun advanceCounter(id: String): StorageResult<Unit>
    suspend fun recordCopy(id: String): StorageResult<Unit>
    fun observeTrash(): Flow<List<TrashedAccount>>
    suspend fun purgeExpiredTrash(): StorageResult<Int>
    suspend fun iconReferences(): List<IconReference>?
    suspend fun restoreAccount(id: String): StorageResult<Unit>
    suspend fun eraseAccount(id: String): StorageResult<Unit>
    suspend fun emptyTrash(): StorageResult<Unit>
}

const val TrashRetentionMillis = 30L * 86_400_000L
data class IconReference(val id: String, val issuer: String?, val domain: String)
data class TrashedAccount(val id: String, val issuer: String?, val name: String?, val deletedAt: Long)
data class ImportAccount(val entry: OtpAuthUri, val details: AccountDetails = AccountDetails(),
                         val mergeInto: String? = null)

data class VaultSnapshot(val accounts: List<OtpAccount>, val unreadableCount: Int = 0)
data class HomeSnapshot(val vault: VaultSnapshot, val partial: Boolean)
enum class ImportWrite { IMPORTED, DUPLICATE }

sealed interface SelectionChange {
    data class Pin(val value: Boolean) : SelectionChange
    data class AddTag(val value: String) : SelectionChange
    data object Trash : SelectionChange
}
