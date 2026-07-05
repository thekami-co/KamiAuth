package tech.thekami.kamiauth.storage.domain.usecase

import tech.thekami.kamiauth.otp.OtpAuthUriParser
import tech.thekami.kamiauth.otp.OtpResult
import tech.thekami.kamiauth.storage.domain.OtpAccountRepository
import tech.thekami.kamiauth.storage.domain.StorageError
import tech.thekami.kamiauth.storage.domain.StorageResult
import tech.thekami.kamiauth.storage.domain.model.OtpAccount
import javax.inject.Inject

class AddOtpAccountFromUriUseCase @Inject constructor(
    private val repository: OtpAccountRepository,
    private val uriParser: OtpAuthUriParser
) {
    suspend operator fun invoke(rawUri: String): StorageResult<OtpAccount> {
        val parsed = uriParser.parse(rawUri)
        if (parsed is OtpResult.Failure) {
            return StorageResult.Failure(StorageError.InvalidOtpAuthUri)
        }
        return repository.addAccount((parsed as OtpResult.Success).value)
    }
}
