package tech.thekami.kamiauth.auth.domain

object EmailValidator {
    private val EMAIL_REGEX = Regex(
        "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    )

    fun isValid(email: String): Boolean = EMAIL_REGEX.matches(email.trim())
}
