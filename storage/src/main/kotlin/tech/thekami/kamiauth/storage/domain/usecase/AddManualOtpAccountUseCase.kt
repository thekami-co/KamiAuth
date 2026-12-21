package tech.thekami.kamiauth.storage.domain.usecase

import tech.thekami.kamiauth.otp.Base32
import tech.thekami.kamiauth.otp.OtpAlgorithm
import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.otp.OtpType
import tech.thekami.kamiauth.storage.domain.OtpAccountRepository
import tech.thekami.kamiauth.storage.domain.StorageError
import tech.thekami.kamiauth.storage.domain.StorageResult
import tech.thekami.kamiauth.storage.domain.model.OtpAccount
import tech.thekami.kamiauth.storage.domain.model.AccountDetails
import javax.inject.Inject

class AddManualOtpAccountUseCase @Inject constructor(
    private val repository: OtpAccountRepository
) {
    suspend operator fun invoke(
        issuer: String?,
        accountName: String,
        secret: String,
        type: OtpType,
        algorithm: OtpAlgorithm,
        digits: Int,
        period: Long,
        counter: Long,
        details: AccountDetails = AccountDetails()
    ): StorageResult<OtpAccount> {
        if (accountName.isBlank()) {
            return StorageResult.Failure(StorageError.InvalidAccountName)
        }

        val normalizedSecret = secret.trim().uppercase().replace(" ", "")
        if (!Base32.isValidSecret(normalizedSecret)) {
            return StorageResult.Failure(StorageError.InvalidSecret)
        }

        val otpAuthUri = OtpAuthUri(
            type = type,
            accountName = accountName.trim(),
            issuer = issuer?.trim()?.ifBlank { null },
            secret = normalizedSecret,
            algorithm = algorithm,
            digits = digits,
            period = period,
            counter = counter
        )

        return repository.addAccount(otpAuthUri, details)
    }
}
