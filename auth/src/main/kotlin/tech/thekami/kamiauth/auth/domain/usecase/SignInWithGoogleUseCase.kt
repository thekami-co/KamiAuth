package tech.thekami.kamiauth.auth.domain.usecase

import android.content.Context
import tech.thekami.kamiauth.auth.domain.AuthRepository
import tech.thekami.kamiauth.auth.domain.AuthResult
import tech.thekami.kamiauth.auth.domain.model.AuthUser
import javax.inject.Inject

class SignInWithGoogleUseCase @Inject constructor(
    private val repository: AuthRepository
) {
    suspend operator fun invoke(context: Context): AuthResult<AuthUser> =
        repository.signInWithGoogle(context)
}
