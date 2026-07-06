package com.auth.thekami.lock

import com.auth.thekami.settings.AutoLockDuration
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppLockState @Inject constructor() {

    private var lastBackgroundedAtMillis: Long? = null
    var isUnlockedForThisSession: Boolean = false
        private set

    fun onAppBackgrounded() {
        lastBackgroundedAtMillis = System.currentTimeMillis()
    }

    fun onAppForegrounded() {
        // Intentionally no-op here; shouldRequireUnlock() decides based on elapsed time.
    }

    fun markUnlocked() {
        isUnlockedForThisSession = true
    }

    fun shouldRequireUnlock(biometricEnabled: Boolean, duration: AutoLockDuration): Boolean {
        if (!biometricEnabled) return false
        if (!isUnlockedForThisSession) return true

        val backgroundedAt = lastBackgroundedAtMillis ?: return false
        val elapsedSeconds = (System.currentTimeMillis() - backgroundedAt) / 1000

        val thresholdSeconds = when (duration) {
            AutoLockDuration.IMMEDIATELY -> 0L
            AutoLockDuration.THIRTY_SECONDS -> 30L
            AutoLockDuration.ONE_MINUTE -> 60L
            AutoLockDuration.FIVE_MINUTES -> 300L
        }

        return elapsedSeconds >= thresholdSeconds
    }

    fun reset() {
        isUnlockedForThisSession = false
        lastBackgroundedAtMillis = null
    }
}
