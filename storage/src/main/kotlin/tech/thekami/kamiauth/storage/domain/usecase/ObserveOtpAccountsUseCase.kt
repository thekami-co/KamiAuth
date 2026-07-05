package tech.thekami.kamiauth.storage.domain.usecase

import kotlinx.coroutines.flow.Flow
import tech.thekami.kamiauth.storage.domain.OtpAccountRepository
import tech.thekami.kamiauth.storage.domain.model.OtpAccount
import javax.inject.Inject

class ObserveOtpAccountsUseCase @Inject constructor(
    private val repository: OtpAccountRepository
) {
    operator fun invoke(): Flow<List<OtpAccount>> = repository.observeAccounts()
}
