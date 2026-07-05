package tech.thekami.kamiauth.auth.domain.usecase

import android.app.Activity
import tech.thekami.kamiauth.auth.domain.AuthRepository
import tech.thekami.kamiauth.auth.domain.AuthResult
import tech.thekami.kamiauth.auth.domain.model.AuthUser
import javax.inject.Inject

class SignInWithGithubUseCase @Inject constructor(
    private val repository: AuthRepository
) {
    suspend operator fun invoke(activity: Activity): AuthResult<AuthUser> =
        repository.signInWithGithub(activity)
}
