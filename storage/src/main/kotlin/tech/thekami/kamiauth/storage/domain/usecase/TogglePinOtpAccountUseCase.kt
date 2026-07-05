package tech.thekami.kamiauth.storage.domain.usecase

import tech.thekami.kamiauth.storage.domain.OtpAccountRepository
import tech.thekami.kamiauth.storage.domain.StorageResult
import javax.inject.Inject

class TogglePinOtpAccountUseCase @Inject constructor(
    private val repository: OtpAccountRepository
) {
    suspend operator fun invoke(id: String, pinned: Boolean): StorageResult<Unit> =
        repository.setPinned(id, pinned)
}
