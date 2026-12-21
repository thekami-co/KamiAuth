package com.auth.thekami.lock

import android.os.SystemClock
import com.auth.thekami.settings.AutoLockDuration
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppLockState @Inject constructor() {
    private var backgroundedAt: Long? = null
    private var unlocked = false
    private var retryAfter = 0L

    fun background() { backgroundedAt = SystemClock.elapsedRealtime() }

    fun foreground(duration: AutoLockDuration) {
        val since = backgroundedAt ?: return
        backgroundedAt = null
        val timeout = when (duration) {
            AutoLockDuration.ON_LAUNCH -> Long.MAX_VALUE
            AutoLockDuration.IMMEDIATELY -> 0L
            AutoLockDuration.THIRTY_SECONDS -> 30_000L
            AutoLockDuration.ONE_MINUTE -> 60_000L
            AutoLockDuration.FIVE_MINUTES -> 300_000L
        }
        if (SystemClock.elapsedRealtime() - since >= timeout) unlocked = false
    }

    fun markUnlocked() { unlocked = true; retryAfter = 0 }
    fun invalidate() { unlocked = false }
    fun isUnlocked(): Boolean = unlocked
    fun canAttemptPassword(): Boolean = SystemClock.elapsedRealtime() >= retryAfter
    fun recordIncorrectPassword() { retryAfter = SystemClock.elapsedRealtime() + 2_000L }
}
