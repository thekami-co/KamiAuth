package tech.thekami.kamiauth.auth.domain.usecase

import android.app.Activity
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import tech.thekami.kamiauth.auth.domain.AuthError
import tech.thekami.kamiauth.auth.domain.AuthRepository
import tech.thekami.kamiauth.auth.domain.AuthResult
import tech.thekami.kamiauth.auth.domain.model.AuthUser

/**
 * Test double letting each use-case test control the exact repository
 * response without touching Firebase or Credential Manager at all.
 */
class FakeAuthRepository : AuthRepository {

    var signUpResult: AuthResult<AuthUser> = AuthResult.Failure(AuthError.Unknown(IllegalStateException("not stubbed")))
    var signInResult: AuthResult<AuthUser> = AuthResult.Failure(AuthError.Unknown(IllegalStateException("not stubbed")))
    var lastSignUpEmail: String? = null
    var lastSignUpPassword: String? = null
    var lastSignInEmail: String? = null

    private val authStateFlow = MutableStateFlow<AuthUser?>(null)
    override val authState: StateFlow<AuthUser?> = authStateFlow

    override fun currentUser(): AuthUser? = authStateFlow.value

    override suspend fun signUpWithEmail(email: String, password: String): AuthResult<AuthUser> {
        lastSignUpEmail = email
        lastSignUpPassword = password
        return signUpResult
    }

    override suspend fun signInWithEmail(email: String, password: String): AuthResult<AuthUser> {
        lastSignInEmail = email
        return signInResult
    }

    override suspend fun signInWithGoogle(context: Context): AuthResult<AuthUser> {
        throw UnsupportedOperationException("Google sign-in requires a real device")
    }

    override suspend fun signInWithGithub(activity: Activity): AuthResult<AuthUser> {
        throw UnsupportedOperationException("GitHub sign-in requires a real device")
    }

    override suspend fun sendPasswordResetEmail(email: String): AuthResult<Unit> = AuthResult.Success(Unit)

    override suspend fun signOut(context: Context): AuthResult<Unit> {
        authStateFlow.value = null
        return AuthResult.Success(Unit)
    }
}
