package tech.thekami.kamiauth.auth.domain.usecase

import tech.thekami.kamiauth.auth.domain.AuthError
import tech.thekami.kamiauth.auth.domain.AuthRepository
import tech.thekami.kamiauth.auth.domain.AuthResult
import tech.thekami.kamiauth.auth.domain.EmailValidator
import tech.thekami.kamiauth.auth.domain.model.AuthUser
import javax.inject.Inject

class SignInWithEmailUseCase @Inject constructor(
    private val repository: AuthRepository
) {
    suspend operator fun invoke(email: String, password: String): AuthResult<AuthUser> {
        val trimmedEmail = email.trim()
        if (!EmailValidator.isValid(trimmedEmail)) {
            return AuthResult.Failure(AuthError.InvalidEmail)
        }
        if (password.isEmpty()) {
            return AuthResult.Failure(AuthError.WrongPassword)
        }
        return repository.signInWithEmail(trimmedEmail, password)
    }
}
