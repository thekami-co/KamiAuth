package tech.thekami.kamiauth.storage.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import tech.thekami.kamiauth.core.crypto.AesGcmCipher
import tech.thekami.kamiauth.core.crypto.CryptoResult
import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.otp.OtpAuthUriBuilder
import tech.thekami.kamiauth.otp.OtpAuthUriParser
import tech.thekami.kamiauth.otp.OtpResult
import tech.thekami.kamiauth.storage.data.local.OtpAccountDao
import tech.thekami.kamiauth.storage.data.local.OtpAccountEntity
import tech.thekami.kamiauth.storage.domain.OtpAccountRepository
import tech.thekami.kamiauth.storage.domain.StorageError
import tech.thekami.kamiauth.storage.domain.StorageResult
import tech.thekami.kamiauth.storage.domain.model.OtpAccount
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OtpAccountRepositoryImpl @Inject constructor(
    private val dao: OtpAccountDao,
    private val cipher: AesGcmCipher,
    private val uriBuilder: OtpAuthUriBuilder,
    private val uriParser: OtpAuthUriParser
) : OtpAccountRepository {

    override fun observeAccounts(): Flow<List<OtpAccount>> =
        dao.observeAll().map { entities -> entities.mapNotNull(::decode) }

    private fun decode(entity: OtpAccountEntity): OtpAccount? {
        val decrypted = cipher.decrypt(entity.encryptedPayload)
        if (decrypted is CryptoResult.Failure) return null
        val uriString = (decrypted as CryptoResult.Success).value.toString(Charsets.UTF_8)

        val parsed = uriParser.parse(uriString)
        if (parsed is OtpResult.Failure) return null

        return OtpAccount(
            id = entity.id,
            otpAuthUri = (parsed as OtpResult.Success).value,
            createdAt = entity.createdAt,
            pinned = entity.pinned
        )
    }

    private fun encryptUri(otpAuthUri: OtpAuthUri): StorageResult<ByteArray> {
        val uriString = uriBuilder.build(otpAuthUri)
        val result = cipher.encrypt(uriString.toByteArray(Charsets.UTF_8))
        return when (result) {
            is CryptoResult.Success -> StorageResult.Success(result.value)
            is CryptoResult.Failure -> StorageResult.Failure(StorageError.EncryptionFailed)
        }
    }

    override suspend fun addAccount(otpAuthUri: OtpAuthUri): StorageResult<OtpAccount> {
        val encrypted = encryptUri(otpAuthUri)
        if (encrypted is StorageResult.Failure) return encrypted
        val ciphertext = (encrypted as StorageResult.Success).value

        val id = UUID.randomUUID().toString()
        val order = dao.count()
        val createdAt = System.currentTimeMillis()

        dao.insert(
            OtpAccountEntity(
                id = id,
                encryptedPayload = ciphertext,
                displayOrder = order,
                createdAt = createdAt,
                pinned = false
            )
        )

        return StorageResult.Success(OtpAccount(id, otpAuthUri, createdAt, false))
    }

    override suspend fun updateAccount(id: String, otpAuthUri: OtpAuthUri): StorageResult<Unit> {
        val encrypted = encryptUri(otpAuthUri)
        if (encrypted is StorageResult.Failure) return encrypted
        dao.updatePayload(id, (encrypted as StorageResult.Success).value)
        return StorageResult.Success(Unit)
    }

    override suspend fun deleteAccount(id: String): StorageResult<Unit> {
        dao.deleteById(id)
        return StorageResult.Success(Unit)
    }

    override suspend fun setPinned(id: String, pinned: Boolean): StorageResult<Unit> {
        dao.setPinned(id, pinned)
        return StorageResult.Success(Unit)
    }

    override suspend fun accountCount(): Int = dao.count()
}
