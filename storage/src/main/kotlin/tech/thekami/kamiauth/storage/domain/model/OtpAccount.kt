package tech.thekami.kamiauth.storage.domain.model

import tech.thekami.kamiauth.otp.OtpAuthUri

data class OtpAccount(
    val id: String,
    val otpAuthUri: OtpAuthUri,
    val createdAt: Long,
    val pinned: Boolean,
    val lastUsedAt: Long = 0,
    val usageCount: Long = 0,
    val details: AccountDetails = AccountDetails()
)

data class AccountDetails(val notes: String = "", val tags: List<String> = emptyList(), val logoDomain: String = "") {
    /** Add information without overwriting a note, dropping tags, or changing the local logo. */
    fun mergedWith(incoming: AccountDetails): AccountDetails? {
        val note = when {
            incoming.notes.isBlank() || incoming.notes == notes || notes.endsWith("\n\n${incoming.notes}") -> notes
            notes.isBlank() -> incoming.notes
            else -> "$notes\n\n${incoming.notes}"
        }
        return copy(notes = note, tags = (tags + incoming.tags).distinct()).takeIf { it.isValid() }
    }

    fun isValid(): Boolean = logoDomain.length <= 253 && notes.length <= 2048 && tags.size <= 20 &&
        tags.all { it.isNotBlank() && it.length <= 40 && ',' !in it }
}
