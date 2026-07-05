package tech.thekami.kamiauth.otp

import javax.inject.Inject

/**
 * Abstraction over "current Unix time in seconds" so TOTP generation is
 * deterministic and testable without mocking [System].
 */
interface TimeProvider {
    fun currentTimeSeconds(): Long
}

class SystemTimeProvider @Inject constructor() : TimeProvider {
    override fun currentTimeSeconds(): Long = System.currentTimeMillis() / 1000
}
