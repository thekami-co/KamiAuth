package tech.thekami.kamiauth.auth.domain.usecase

import kotlinx.coroutines.flow.Flow
import tech.thekami.kamiauth.auth.domain.AuthRepository
import tech.thekami.kamiauth.auth.domain.model.AuthUser
import javax.inject.Inject

class ObserveAuthStateUseCase @Inject constructor(
    private val repository: AuthRepository
) {
    operator fun invoke(): Flow<AuthUser?> = repository.authState
}
