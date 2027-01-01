package tech.thekami.kamiauth.storage.data

import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import tech.thekami.kamiauth.storage.domain.IconReference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import tech.thekami.kamiauth.core.crypto.AesGcmCipher
import tech.thekami.kamiauth.core.crypto.CryptoResult
import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.otp.OtpAuthUriBuilder
import tech.thekami.kamiauth.otp.OtpAuthUriParser
import tech.thekami.kamiauth.otp.OtpResult
import tech.thekami.kamiauth.otp.OtpType
import tech.thekami.kamiauth.otp.provisioningIdentity
import tech.thekami.kamiauth.storage.data.local.KamiAuthDatabase
import tech.thekami.kamiauth.storage.data.local.OtpAccountDao
import tech.thekami.kamiauth.storage.data.local.OtpAccountEntity
import tech.thekami.kamiauth.storage.domain.OtpAccountRepository
import tech.thekami.kamiauth.storage.domain.ImportWrite
import tech.thekami.kamiauth.storage.domain.ImportAccount
import tech.thekami.kamiauth.storage.domain.StorageError
import tech.thekami.kamiauth.storage.domain.StorageResult
import tech.thekami.kamiauth.storage.domain.SelectionChange
import tech.thekami.kamiauth.storage.domain.VaultSnapshot
import tech.thekami.kamiauth.storage.domain.HomeSnapshot
import tech.thekami.kamiauth.storage.domain.TrashedAccount
import tech.thekami.kamiauth.storage.domain.TrashRetentionMillis
import tech.thekami.kamiauth.storage.domain.model.OtpAccount
import tech.thekami.kamiauth.storage.domain.model.AccountDetails
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OtpAccountRepositoryImpl @Inject constructor(
    private val database: KamiAuthDatabase,
    private val dao: OtpAccountDao,
    private val cipher: AesGcmCipher,
    private val uriBuilder: OtpAuthUriBuilder,
    private val uriParser: OtpAuthUriParser
) : OtpAccountRepository {

    override fun observeVault(): Flow<VaultSnapshot> = snapshots(false).map { it.vault }
    override fun observeHome(): Flow<HomeSnapshot> = snapshots(true)

    private fun snapshots(preview: Boolean): Flow<HomeSnapshot> = kotlinx.coroutines.flow.flow {
        // Per-collector only: Room invalidates the table even for copy statistics. Reuse
        // immutable content only for the same ID and identical ciphertext, never failed reads.
        var previous = emptyMap<String, Pair<ByteArray, OtpAccount>>()
        var first = preview
        dao.observeAll().collect { rows ->
            val next = HashMap<String, Pair<ByteArray, OtpAccount>>(rows.size)
            val accounts = ArrayList<OtpAccount>(rows.size)
            val context = currentCoroutineContext()
            for ((index, row) in rows.withIndex()) {
                context.ensureActive()
                val cached = previous[row.id]?.takeIf { it.first.contentEquals(row.encryptedPayload) }?.second
                val account = cached?.copy(createdAt = row.createdAt, pinned = row.pinned,
                    lastUsedAt = row.lastUsedAt, usageCount = row.usageCount) ?: decode(row) ?: continue
                next[row.id] = row.encryptedPayload to account
                accounts.add(account)
                // The DAO already orders pinned and custom rows. Never publish a mutable list.
                if (first && accounts.size == 6 && index < rows.lastIndex) {
                    emit(HomeSnapshot(VaultSnapshot(accounts.toList(), index + 1 - accounts.size), partial = true))
                }
            }
            first = false
            previous = next
            emit(HomeSnapshot(VaultSnapshot(accounts, rows.size - accounts.size), partial = false))
        }
    }.flowOn(Dispatchers.IO)

    override fun observeAccounts(): Flow<List<OtpAccount>> = observeVault().map { it.accounts }

    private fun decode(row: OtpAccountEntity): OtpAccount? {
        val decrypted = cipher.decrypt(row.encryptedPayload) as? CryptoResult.Success ?: return null
        return try {
            val text = decrypted.value.toString(Charsets.UTF_8)
            val payload = if (text.startsWith('{')) JSONObject(text) else null
            if (payload != null && payload.getInt("version") != 1) return null
            val parsed = uriParser.parse(payload?.getString("uri") ?: text, legacy = true)
            val entry = (parsed as? OtpResult.Success)?.value ?: return null
            val detail = payload?.let {
                val tags = it.getJSONArray("tags")
                AccountDetails(it.getString("notes"), List(tags.length()) { i -> tags.getString(i) }, it.optString("logoDomain", ""))
            } ?: AccountDetails()
            OtpAccount(row.id, entry, row.createdAt, row.pinned, row.lastUsedAt, row.usageCount, detail)
        } catch (_: JSONException) {
            null
        } finally {
            decrypted.value.fill(0)
        }
    }

    private fun validated(entry: OtpAuthUri): OtpAuthUri =
        (uriParser.parse(uriBuilder.build(entry)) as? OtpResult.Success)?.value
            ?: fail(StorageError.InvalidOtpAuthUri)

    private fun encrypt(entry: OtpAuthUri, details: AccountDetails = AccountDetails()): ByteArray {
        if (!details.isValid()) {
            fail(StorageError.InvalidDetails)
        }
        val uri = uriBuilder.build(entry)
        val text = if (details == AccountDetails()) uri else JSONObject().put("version", 1).put("uri", uri)
            .put("notes", details.notes).put("tags", JSONArray(details.tags))
            .putOpt("logoDomain", details.logoDomain.ifEmpty { null }).toString()
        val bytes = text.toByteArray(Charsets.UTF_8)
        return try {
            (cipher.encrypt(bytes) as? CryptoResult.Success)?.value ?: fail(StorageError.EncryptionFailed)
        } finally {
            bytes.fill(0)
        }
    }

    private fun requireReadable(rows: List<OtpAccountEntity>): List<OtpAccount> =
        rows.map { decode(it) ?: fail(StorageError.VaultUnavailable) }

    private suspend fun insert(entry: OtpAuthUri, order: Int, details: AccountDetails = AccountDetails()): OtpAccount {
        val row = OtpAccountEntity(UUID.randomUUID().toString(), encrypt(entry, details), order,
            System.currentTimeMillis(), false)
        dao.insert(row)
        return OtpAccount(row.id, entry, row.createdAt, false, details = details)
    }

    override suspend fun addAccount(otpAuthUri: OtpAuthUri, details: AccountDetails): StorageResult<OtpAccount> = write {
        val entry = validated(otpAuthUri)
        val rows = dao.all()
        val identity = entry.provisioningIdentity()
        if (requireReadable(rows).any { it.otpAuthUri.provisioningIdentity() == identity }) {
            fail(StorageError.DuplicateAccount)
        }
        insert(entry, (rows.maxOfOrNull { it.displayOrder } ?: -1) + 1, details)
    }

    override suspend fun importAccounts(entries: List<ImportAccount>): StorageResult<List<ImportWrite>> = write {
        val rows = dao.all()
        val existing = requireReadable(rows).associateBy { it.id }.toMutableMap()
        val seen = existing.values.mapTo(mutableSetOf()) { it.otpAuthUri.provisioningIdentity() }
        var order = (rows.maxOfOrNull { it.displayOrder } ?: -1) + 1
        entries.map { input ->
            val entry = validated(input.entry)
            if (input.mergeInto != null) {
                val current = existing[input.mergeInto] ?: fail(StorageError.AccountNotFound)
                if (current.otpAuthUri.provisioningIdentity() != entry.provisioningIdentity()) fail(StorageError.WriteFailed)
                val merged = current.details.mergedWith(input.details) ?: fail(StorageError.InvalidDetails)
                dao.updatePayload(current.id, encrypt(current.otpAuthUri, merged))
                existing[current.id] = current.copy(details = merged)
                ImportWrite.IMPORTED
            } else if (seen.add(entry.provisioningIdentity())) {
                insert(entry, order++, input.details)
                ImportWrite.IMPORTED
            } else ImportWrite.DUPLICATE
        }
    }

    override suspend fun updateAccount(id: String, otpAuthUri: OtpAuthUri, details: AccountDetails?): StorageResult<Unit> = write {
        val entry = validated(otpAuthUri)
        val accounts = requireReadable(dao.all())
        val current = accounts.find { it.id == id } ?: fail(StorageError.AccountNotFound)
        val identity = entry.provisioningIdentity()
        if (accounts.any { it.id != id && it.otpAuthUri.provisioningIdentity() == identity }) {
            fail(StorageError.DuplicateAccount)
        }
        dao.updatePayload(id, encrypt(entry, details ?: current.details))
    }

    override suspend fun advanceCounter(id: String): StorageResult<Unit> = write {
        val row = dao.all().find { it.id == id } ?: fail(StorageError.AccountNotFound)
        val account = decode(row) ?: fail(StorageError.VaultUnavailable)
        val entry = account.otpAuthUri
        if (entry.type != OtpType.HOTP || entry.counter !in 0 until Long.MAX_VALUE) fail(StorageError.InvalidOtpAuthUri)
        dao.updatePayload(id, encrypt(entry.copy(counter = entry.counter + 1), account.details))
    }

    override suspend fun moveAccount(id: String, offset: Int): StorageResult<Unit> = write {
        val rows = dao.all().toMutableList()
        val position = rows.indexOfFirst { it.id == id }
        if (position < 0) fail(StorageError.AccountNotFound)
        val destination = position + offset.coerceIn(-1, 1)
        if (destination in rows.indices && rows[destination].pinned == rows[position].pinned) {
            rows.add(destination, rows.removeAt(position))
            rows.forEachIndexed { index, row -> dao.setOrder(row.id, index) }
        }
    }

    // Apply the entire edit in one transaction. Reject a stale list rather than overwriting a newer order.
    override suspend fun saveOrder(original: List<String>, updated: List<String>, beforeCommit: suspend () -> Unit): StorageResult<Unit> = write {
        val rows = dao.all()
        val byId = rows.associateBy { it.id }
        if (rows.map { it.id } != original || updated.size != rows.size || updated.toSet() != byId.keys) {
            fail(StorageError.WriteFailed)
        }
        updated.forEachIndexed { position, id ->
            val row = byId.getValue(id)
            if (row.pinned != rows[position].pinned) fail(StorageError.WriteFailed)
            if (row.displayOrder != position) dao.setOrder(id, position)
        }
        // An exception while persisting the selected sort rolls back all position writes.
        beforeCommit()
    }

    private fun cutoff() = System.currentTimeMillis() - TrashRetentionMillis

    override suspend fun deleteAccount(id: String): StorageResult<Unit> = write {
        if (dao.trash(id, System.currentTimeMillis()) == 0) fail(StorageError.AccountNotFound)
    }

    override fun observeTrash(): Flow<List<TrashedAccount>> = dao.observeTrash().map { rows ->
        val cutoff = cutoff()
        rows.mapNotNull { row ->
            val deleted = row.deletedAt?.takeIf { it > cutoff } ?: return@mapNotNull null
            val entry = decode(row)?.otpAuthUri
            TrashedAccount(row.id, entry?.issuer, entry?.accountName, deleted)
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun purgeExpiredTrash(): StorageResult<Int> = write { dao.purgeTrash(cutoff()) }

    // One snapshot includes recoverable accounts. Never prune if any reference is unreadable.
    override suspend fun iconReferences(): List<IconReference>? = withContext(Dispatchers.IO) {
        dao.includingTrash().map { row ->
            val account = decode(row) ?: return@withContext null
            IconReference(row.id, account.otpAuthUri.issuer, account.details.logoDomain)
        }
    }

    override suspend fun restoreAccount(id: String): StorageResult<Unit> = write {
        val row = dao.restorable(id, cutoff()) ?: fail(StorageError.AccountNotFound)
        val entry = decode(row)?.otpAuthUri ?: fail(StorageError.VaultUnavailable)
        val active = dao.all()
        val identity = entry.provisioningIdentity()
        if (requireReadable(active).any { it.otpAuthUri.provisioningIdentity() == identity }) fail(StorageError.DuplicateAccount)
        dao.restore(id, (active.maxOfOrNull { it.displayOrder } ?: -1) + 1)
    }

    override suspend fun eraseAccount(id: String): StorageResult<Unit> = write {
        if (dao.erase(id) == 0) fail(StorageError.AccountNotFound)
    }
    override suspend fun emptyTrash(): StorageResult<Unit> = write { dao.emptyTrash() }
    override suspend fun recordCopy(id: String): StorageResult<Unit> = write { dao.recordCopy(id, System.currentTimeMillis()) }
    override suspend fun setPinned(id: String, pinned: Boolean): StorageResult<Unit> = write { dao.setPinned(id, pinned) }

    override suspend fun changeSelection(ids: Set<String>, change: SelectionChange): StorageResult<Unit> = write {
        val rows = dao.all().filter { it.id in ids }
        if (ids.isEmpty() || rows.size != ids.size) fail(StorageError.AccountNotFound)
        val now = System.currentTimeMillis()
        for (row in rows) when (change) {
            is SelectionChange.Pin -> dao.setPinned(row.id, change.value)
            SelectionChange.Trash -> if (dao.trash(row.id, now) != 1) fail(StorageError.AccountNotFound)
            is SelectionChange.AddTag -> {
                val account = decode(row) ?: fail(StorageError.VaultUnavailable)
                val tag = change.value.trim()
                val tags = account.details.tags
                if (tags.none { it.equals(tag, ignoreCase = true) }) {
                    val details = account.details.copy(tags = tags + tag)
                    if (!details.isValid()) fail(StorageError.InvalidDetails)
                    dao.updatePayload(row.id, encrypt(account.otpAuthUri, details))
                }
            }
        }
    }
    override suspend fun accountCount(): Int = dao.count()

    private class Rejected(val reason: StorageError) : RuntimeException()
    private fun fail(error: StorageError): Nothing = throw Rejected(error)
    private suspend fun <T> write(block: suspend () -> T): StorageResult<T> = try {
        StorageResult.Success(database.withTransaction { block() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Rejected) {
        StorageResult.Failure(e.reason)
    } catch (_: Exception) {
        StorageResult.Failure(StorageError.WriteFailed)
    }
}
