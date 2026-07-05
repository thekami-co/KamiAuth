package tech.thekami.kamiauth.auth.domain.usecase

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import tech.thekami.kamiauth.auth.domain.AuthRepository
import tech.thekami.kamiauth.auth.domain.AuthResult
import tech.thekami.kamiauth.auth.domain.model.AuthUser

/**
 * Test double letting each use-case test control the exact repository
 * response without touching Firebase or Credential Manager at all.
 */
class FakeAuthRepository : AuthRepository {

    var signUpResult: AuthResult<AuthUser> = AuthResult.Failure(
        tech.thekami.kamiauth.auth.domain.AuthError.Unknown(IllegalStateException("not stubbed"))
    )
    var signInResult: AuthResult<AuthUser> = AuthResult.Failure(
        tech.thekami.kamiauth.auth.domain.AuthError.Unknown(IllegalStateException("not stubbed"))
    )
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
        throw UnsupportedOperationException("Google sign-in requires a real device — covered by manual QA / instrumentation testing")
    }

    override suspend fun sendPasswordResetEmail(email: String): AuthResult<Unit> = AuthResult.Success(Unit)

    override suspend fun signOut(context: Context): AuthResult<Unit> {
        authStateFlow.value = null
        return AuthResult.Success(Unit)
    }
}
EOFcat <<'EOF' > auth/src/test/kotlin/tech/thekami/kamiauth/auth/domain/usecase/SignUpWithEmailUseCaseTest.kt
package tech.thekami.kamiauth.auth.domain.usecase

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import tech.thekami.kamiauth.auth.domain.AuthError
import tech.thekami.kamiauth.auth.domain.AuthResult
import tech.thekami.kamiauth.auth.domain.model.AuthUser

class SignUpWithEmailUseCaseTest {

    private lateinit var repository: FakeAuthRepository
    private lateinit var useCase: SignUpWithEmailUseCase

    @Before
    fun setUp() {
        repository = FakeAuthRepository()
        useCase = SignUpWithEmailUseCase(repository)
    }

    @Test
    fun invalidEmail_neverReachesRepository() = runTest {
        val result = useCase("not-an-email", "password123")
        assertTrue(result is AuthResult.Failure)
        assertEquals(AuthError.InvalidEmail, (result as AuthResult.Failure).error)
        assertEquals(null, repository.lastSignUpEmail)
    }

    @Test
    fun weakPassword_neverReachesRepository() = runTest {
        val result = useCase("kami@thekami.tech", "short")
        assertTrue(result is AuthResult.Failure)
        assertEquals(AuthError.WeakPassword, (result as AuthResult.Failure).error)
        assertEquals(null, repository.lastSignUpEmail)
    }

    @Test
    fun validInput_delegatesToRepositoryAndTrimsEmail() = runTest {
        val expectedUser = AuthUser("uid-1", "kami@thekami.tech", "Kami", null, false)
        repository.signUpResult = AuthResult.Success(expectedUser)

        val result = useCase("  kami@thekami.tech  ", "password123")

        assertTrue(result is AuthResult.Success)
        assertEquals(expectedUser, (result as AuthResult.Success).value)
        assertEquals("kami@thekami.tech", repository.lastSignUpEmail)
        assertEquals("password123", repository.lastSignUpPassword)
    }
}
