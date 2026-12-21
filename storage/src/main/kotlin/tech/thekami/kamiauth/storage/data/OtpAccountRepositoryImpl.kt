package tech.thekami.kamiauth.storage.data

import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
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
import tech.thekami.kamiauth.storage.domain.StorageError
import tech.thekami.kamiauth.storage.domain.StorageResult
import tech.thekami.kamiauth.storage.domain.VaultSnapshot
import tech.thekami.kamiauth.storage.domain.model.OtpAccount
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

    override fun observeVault(): Flow<VaultSnapshot> = dao.observeAll().map { rows ->
        val accounts = rows.mapNotNull(::decode)
        VaultSnapshot(accounts, rows.size - accounts.size)
    }.flowOn(Dispatchers.IO)

    override fun observeAccounts(): Flow<List<OtpAccount>> = observeVault().map { it.accounts }

    private fun decode(row: OtpAccountEntity): OtpAccount? {
        val decrypted = cipher.decrypt(row.encryptedPayload) as? CryptoResult.Success ?: return null
        val parsed = try {
            uriParser.parse(decrypted.value.toString(Charsets.UTF_8), legacy = true)
        } finally {
            decrypted.value.fill(0)
        }
        return (parsed as? OtpResult.Success)?.value?.let {
            OtpAccount(row.id, it, row.createdAt, row.pinned)
        }
    }

    private fun validated(entry: OtpAuthUri): OtpAuthUri =
        (uriParser.parse(uriBuilder.build(entry)) as? OtpResult.Success)?.value
            ?: fail(StorageError.InvalidOtpAuthUri)

    private fun encrypt(entry: OtpAuthUri): ByteArray {
        val bytes = uriBuilder.build(entry).toByteArray(Charsets.UTF_8)
        return try {
            (cipher.encrypt(bytes) as? CryptoResult.Success)?.value ?: fail(StorageError.EncryptionFailed)
        } finally {
            bytes.fill(0)
        }
    }

    private fun requireReadable(rows: List<OtpAccountEntity>): List<OtpAccount> =
        rows.map { decode(it) ?: fail(StorageError.VaultUnavailable) }

    private suspend fun insert(entry: OtpAuthUri, order: Int): OtpAccount {
        val row = OtpAccountEntity(UUID.randomUUID().toString(), encrypt(entry), order,
            System.currentTimeMillis(), false)
        dao.insert(row)
        return OtpAccount(row.id, entry, row.createdAt, false)
    }

    override suspend fun addAccount(otpAuthUri: OtpAuthUri): StorageResult<OtpAccount> = write {
        val entry = validated(otpAuthUri)
        val rows = dao.all()
        val identity = entry.provisioningIdentity()
        if (requireReadable(rows).any { it.otpAuthUri.provisioningIdentity() == identity }) {
            fail(StorageError.DuplicateAccount)
        }
        insert(entry, (rows.maxOfOrNull { it.displayOrder } ?: -1) + 1)
    }

    override suspend fun importAccounts(entries: List<OtpAuthUri>): StorageResult<List<ImportWrite>> = write {
        val rows = dao.all()
        val seen = requireReadable(rows).mapTo(mutableSetOf()) { it.otpAuthUri.provisioningIdentity() }
        var order = (rows.maxOfOrNull { it.displayOrder } ?: -1) + 1
        entries.map {
            val entry = validated(it)
            if (seen.add(entry.provisioningIdentity())) {
                insert(entry, order++)
                ImportWrite.IMPORTED
            } else ImportWrite.DUPLICATE
        }
    }

    override suspend fun updateAccount(id: String, otpAuthUri: OtpAuthUri): StorageResult<Unit> = write {
        val entry = validated(otpAuthUri)
        val accounts = requireReadable(dao.all())
        if (accounts.none { it.id == id }) fail(StorageError.AccountNotFound)
        val identity = entry.provisioningIdentity()
        if (accounts.any { it.id != id && it.otpAuthUri.provisioningIdentity() == identity }) {
            fail(StorageError.DuplicateAccount)
        }
        dao.updatePayload(id, encrypt(entry))
    }

    override suspend fun advanceCounter(id: String): StorageResult<Unit> = write {
        val row = dao.all().find { it.id == id } ?: fail(StorageError.AccountNotFound)
        val entry = decode(row)?.otpAuthUri ?: fail(StorageError.VaultUnavailable)
        if (entry.type != OtpType.HOTP || entry.counter !in 0 until Long.MAX_VALUE) fail(StorageError.InvalidOtpAuthUri)
        dao.updatePayload(id, encrypt(entry.copy(counter = entry.counter + 1)))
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

    override suspend fun deleteAccount(id: String): StorageResult<Unit> = write { dao.deleteById(id) }
    override suspend fun setPinned(id: String, pinned: Boolean): StorageResult<Unit> = write { dao.setPinned(id, pinned) }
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
