package tech.thekami.kamiauth.auth.domain.model

/**
 * Domain-level representation of a signed-in user. Deliberately decoupled
 * from FirebaseUser so the rest of the app never imports Firebase types.
 */
data class AuthUser(
    val uid: String,
    val email: String?,
    val displayName: String?,
    val photoUrl: String?,
    val isEmailVerified: Boolean
)
