package tech.thekami.kamiauth.auth.domain.usecase

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import tech.thekami.kamiauth.auth.domain.AuthError
import tech.thekami.kamiauth.auth.domain.AuthResult
import tech.thekami.kamiauth.auth.domain.model.AuthUser

class SignInWithEmailUseCaseTest {

    private lateinit var repository: FakeAuthRepository
    private lateinit var useCase: SignInWithEmailUseCase

    @Before
    fun setUp() {
        repository = FakeAuthRepository()
        useCase = SignInWithEmailUseCase(repository)
    }

    @Test
    fun emptyPassword_returnsWrongPasswordWithoutCallingRepository() = runTest {
        val result = useCase("kami@thekami.tech", "")
        assertTrue(result is AuthResult.Failure)
        assertEquals(AuthError.WrongPassword, (result as AuthResult.Failure).error)
        assertEquals(null, repository.lastSignInEmail)
    }

    @Test
    fun validCredentials_delegatesToRepository() = runTest {
        val expectedUser = AuthUser("uid-2", "kami@thekami.tech", "Kami", null, true)
        repository.signInResult = AuthResult.Success(expectedUser)

        val result = useCase("kami@thekami.tech", "password123")

        assertTrue(result is AuthResult.Success)
        assertEquals(expectedUser, (result as AuthResult.Success).value)
        assertEquals("kami@thekami.tech", repository.lastSignInEmail)
    }
}
