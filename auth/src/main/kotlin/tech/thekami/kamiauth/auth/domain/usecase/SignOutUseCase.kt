package tech.thekami.kamiauth.auth.domain.usecase

import android.content.Context
import tech.thekami.kamiauth.auth.domain.AuthRepository
import tech.thekami.kamiauth.auth.domain.AuthResult
import javax.inject.Inject

class SignOutUseCase @Inject constructor(
    private val repository: AuthRepository
) {
    suspend operator fun invoke(context: Context): AuthResult<Unit> = repository.signOut(context)
}
