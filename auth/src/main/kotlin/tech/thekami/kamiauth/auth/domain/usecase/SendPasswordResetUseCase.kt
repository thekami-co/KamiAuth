package tech.thekami.kamiauth.auth.domain.usecase

import tech.thekami.kamiauth.auth.domain.AuthError
import tech.thekami.kamiauth.auth.domain.AuthRepository
import tech.thekami.kamiauth.auth.domain.AuthResult
import tech.thekami.kamiauth.auth.domain.EmailValidator
import javax.inject.Inject

class SendPasswordResetUseCase @Inject constructor(
    private val repository: AuthRepository
) {
    suspend operator fun invoke(email: String): AuthResult<Unit> {
        val trimmedEmail = email.trim()
        if (!EmailValidator.isValid(trimmedEmail)) {
            return AuthResult.Failure(AuthError.InvalidEmail)
        }
        return repository.sendPasswordResetEmail(trimmedEmail)
    }
}
