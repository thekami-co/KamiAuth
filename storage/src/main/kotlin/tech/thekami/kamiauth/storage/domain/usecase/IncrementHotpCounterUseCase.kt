package tech.thekami.kamiauth.storage.domain.usecase

import tech.thekami.kamiauth.storage.domain.OtpAccountRepository
import tech.thekami.kamiauth.storage.domain.StorageResult
import tech.thekami.kamiauth.storage.domain.model.OtpAccount
import javax.inject.Inject

class IncrementHotpCounterUseCase @Inject constructor(
    private val repository: OtpAccountRepository
) {
    suspend operator fun invoke(account: OtpAccount): StorageResult<Unit> {
        return repository.advanceCounter(account.id)
    }
}
