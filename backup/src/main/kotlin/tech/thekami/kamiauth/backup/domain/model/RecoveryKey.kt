package tech.thekami.kamiauth.backup.domain.model

/**
 * A user-facing recovery key: 32 bytes of entropy rendered as 64 lowercase
 * hex characters, grouped in blocks of 4 for readability, e.g.
 * "a1b2 c3d4 ... ". This key is the only thing that can decrypt a user's
 * cloud backup. It is shown to the user exactly once at backup setup time
 * and is never persisted on-device or uploaded to Firestore in any form —
 * only its derived salt (not the key itself) is stored server-side.
 */
@JvmInline
value class RecoveryKey(val displayValue: String) {

    /** Canonical form used for key derivation: lowercase, no separators. */
    fun normalized(): String = displayValue.replace(" ", "").replace("-", "").lowercase()

    companion object {
        fun fromRawInput(input: String): RecoveryKey = RecoveryKey(input.trim())
    }
}
