package tech.thekami.kamiauth.storage.domain.usecase

import tech.thekami.kamiauth.storage.domain.OtpAccountRepository
import tech.thekami.kamiauth.storage.domain.StorageResult
import javax.inject.Inject

class DeleteOtpAccountUseCase @Inject constructor(
    private val repository: OtpAccountRepository
) {
    suspend operator fun invoke(id: String): StorageResult<Unit> = repository.deleteAccount(id)
}
