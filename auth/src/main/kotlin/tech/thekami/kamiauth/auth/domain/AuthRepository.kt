package tech.thekami.kamiauth.auth.domain

import android.app.Activity
import android.content.Context
import kotlinx.coroutines.flow.Flow
import tech.thekami.kamiauth.auth.domain.model.AuthUser

/**
 * Contract for all authentication operations.
 *
 * [signInWithGoogle] takes a [Context] because Credential Manager can launch
 * its account picker from an Application context. [signInWithGithub] takes
 * an [Activity] because Firebase's generic OAuth IDP flow
 * (`startActivityForSignInWithProvider`) requires one to host the browser
 * redirect. Neither Firebase nor Credential Manager types appear in this
 * interface itself.
 */
interface AuthRepository {

    /** Emits the current user on every sign-in/sign-out, including at collection start. */
    val authState: Flow<AuthUser?>

    fun currentUser(): AuthUser?

    suspend fun signUpWithEmail(email: String, password: String): AuthResult<AuthUser>

    suspend fun signInWithEmail(email: String, password: String): AuthResult<AuthUser>

    suspend fun signInWithGoogle(context: Context): AuthResult<AuthUser>

    suspend fun signInWithGithub(activity: Activity): AuthResult<AuthUser>

    suspend fun sendPasswordResetEmail(email: String): AuthResult<Unit>

    suspend fun signOut(context: Context): AuthResult<Unit>
}
