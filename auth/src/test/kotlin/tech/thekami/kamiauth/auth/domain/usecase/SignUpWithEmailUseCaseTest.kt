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
