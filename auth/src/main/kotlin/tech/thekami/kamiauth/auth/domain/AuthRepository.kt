package tech.thekami.kamiauth.auth.domain

import android.content.Context
import kotlinx.coroutines.flow.Flow
import tech.thekami.kamiauth.auth.domain.model.AuthUser

/**
 * Contract for all authentication operations. [signInWithGoogle] deliberately
 * takes an Android [Context] — Credential Manager requires a real Activity
 * or Application context to launch its account picker UI, so this is a
 * pragmatic boundary crossing rather than a leaky abstraction: no Firebase
 * or Credential Manager types appear anywhere in this interface.
 */
interface AuthRepository {

    /** Emits the current user on every sign-in/sign-out, including at collection start. */
    val authState: Flow<AuthUser?>

    fun currentUser(): AuthUser?

    suspend fun signUpWithEmail(email: String, password: String): AuthResult<AuthUser>

    suspend fun signInWithEmail(email: String, password: String): AuthResult<AuthUser>

    suspend fun signInWithGoogle(context: Context): AuthResult<AuthUser>

    suspend fun sendPasswordResetEmail(email: String): AuthResult<Unit>

    suspend fun signOut(context: Context): AuthResult<Unit>
}
