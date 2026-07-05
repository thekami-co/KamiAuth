package tech.thekami.kamiauth.auth.data

import android.app.Activity
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import tech.thekami.kamiauth.auth.domain.AuthError
import tech.thekami.kamiauth.auth.domain.AuthRepository
import tech.thekami.kamiauth.auth.domain.AuthResult
import tech.thekami.kamiauth.auth.domain.GoogleSignInConfig
import tech.thekami.kamiauth.auth.domain.model.AuthUser
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

private const val GITHUB_PROVIDER_ID = "github.com"

@Singleton
class FirebaseAuthRepository @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val credentialManager: CredentialManager,
    private val googleSignInConfig: GoogleSignInConfig
) : AuthRepository {

    override val authState: Flow<AuthUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser?.toAuthUser())
        }
        firebaseAuth.addAuthStateListener(listener)
        awaitClose { firebaseAuth.removeAuthStateListener(listener) }
    }

    override fun currentUser(): AuthUser? = firebaseAuth.currentUser?.toAuthUser()

    override suspend fun signUpWithEmail(email: String, password: String): AuthResult<AuthUser> {
        return try {
            val result = firebaseAuth.createUserWithEmailAndPassword(email, password).await()
            val user = result.user?.toAuthUser()
                ?: return AuthResult.Failure(AuthError.Unknown(IllegalStateException("No user returned after sign-up")))
            AuthResult.Success(user)
        } catch (e: FirebaseAuthUserCollisionException) {
            AuthResult.Failure(AuthError.EmailAlreadyInUse)
        } catch (e: FirebaseAuthWeakPasswordException) {
            AuthResult.Failure(AuthError.WeakPassword)
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            AuthResult.Failure(AuthError.InvalidEmail)
        } catch (e: FirebaseNetworkException) {
            AuthResult.Failure(AuthError.NetworkError)
        } catch (e: Exception) {
            AuthResult.Failure(AuthError.Unknown(e))
        }
    }

    override suspend fun signInWithEmail(email: String, password: String): AuthResult<AuthUser> {
        return try {
            val result = firebaseAuth.signInWithEmailAndPassword(email, password).await()
            val user = result.user?.toAuthUser()
                ?: return AuthResult.Failure(AuthError.Unknown(IllegalStateException("No user returned after sign-in")))
            AuthResult.Success(user)
        } catch (e: FirebaseAuthInvalidUserException) {
            AuthResult.Failure(AuthError.UserNotFound)
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            AuthResult.Failure(AuthError.WrongPassword)
        } catch (e: FirebaseNetworkException) {
            AuthResult.Failure(AuthError.NetworkError)
        } catch (e: Exception) {
            AuthResult.Failure(AuthError.Unknown(e))
        }
    }

    override suspend fun signInWithGoogle(context: Context): AuthResult<AuthUser> {
        return try {
            val nonce = generateNonce()
            val googleIdOption = GetGoogleIdOption.Builder()
                .setServerClientId(googleSignInConfig.webClientId)
                .setFilterByAuthorizedAccounts(false)
                .setNonce(nonce)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val response = credentialManager.getCredential(context, request)
            val credential = response.credential

            if (credential !is CustomCredential ||
                credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                return AuthResult.Failure(AuthError.GoogleSignInFailed)
            }

            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
            val result = firebaseAuth.signInWithCredential(firebaseCredential).await()

            val user = result.user?.toAuthUser()
                ?: return AuthResult.Failure(AuthError.Unknown(IllegalStateException("No user returned after Google sign-in")))
            AuthResult.Success(user)
        } catch (e: GetCredentialCancellationException) {
            AuthResult.Failure(AuthError.GoogleSignInCancelled)
        } catch (e: NoCredentialException) {
            AuthResult.Failure(AuthError.NoCredentialAvailable)
        } catch (e: GetCredentialException) {
            AuthResult.Failure(AuthError.GoogleSignInFailed)
        } catch (e: FirebaseAuthUserCollisionException) {
            AuthResult.Failure(AuthError.AccountExistsWithDifferentCredential)
        } catch (e: Exception) {
            AuthResult.Failure(AuthError.Unknown(e))
        }
    }

    override suspend fun signInWithGithub(activity: Activity): AuthResult<AuthUser> {
        return try {
            val pending = firebaseAuth.pendingAuthResult
            val result = if (pending != null) {
                pending.await()
            } else {
                val provider = OAuthProvider.newBuilder(GITHUB_PROVIDER_ID).apply {
                    scopes = listOf("read:user", "user:email")
                }.build()
                firebaseAuth.startActivityForSignInWithProvider(activity, provider).await()
            }

            val user = result.user?.toAuthUser()
                ?: return AuthResult.Failure(AuthError.Unknown(IllegalStateException("No user returned after GitHub sign-in")))
            AuthResult.Success(user)
        } catch (e: FirebaseAuthUserCollisionException) {
            AuthResult.Failure(AuthError.AccountExistsWithDifferentCredential)
        } catch (e: FirebaseNetworkException) {
            AuthResult.Failure(AuthError.NetworkError)
        } catch (e: Exception) {
            if (e.message?.contains("cancel", ignoreCase = true) == true) {
                AuthResult.Failure(AuthError.GithubSignInCancelled)
            } else {
                AuthResult.Failure(AuthError.GithubSignInFailed)
            }
        }
    }

    override suspend fun sendPasswordResetEmail(email: String): AuthResult<Unit> {
        return try {
            firebaseAuth.sendPasswordResetEmail(email).await()
            AuthResult.Success(Unit)
        } catch (e: FirebaseAuthInvalidUserException) {
            AuthResult.Failure(AuthError.UserNotFound)
        } catch (e: FirebaseNetworkException) {
            AuthResult.Failure(AuthError.NetworkError)
        } catch (e: Exception) {
            AuthResult.Failure(AuthError.Unknown(e))
        }
    }

    override suspend fun signOut(context: Context): AuthResult<Unit> {
        return try {
            firebaseAuth.signOut()
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
            AuthResult.Success(Unit)
        } catch (e: Exception) {
            AuthResult.Failure(AuthError.Unknown(e))
        }
    }

    /** A fresh random nonce per Google Sign-In attempt, mitigating replay attacks. */
    private fun generateNonce(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun FirebaseUser.toAuthUser(): AuthUser = AuthUser(
        uid = uid,
        email = email,
        displayName = displayName,
        photoUrl = photoUrl?.toString(),
        isEmailVerified = isEmailVerified
    )
}
