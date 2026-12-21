package com.auth.thekami.lock

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.auth.thekami.settings.LockMethod

object BiometricAuthenticator {
    fun available(context: Context): Set<LockMethod> = buildSet {
        val manager = BiometricManager.from(context)
        if (manager.canAuthenticate(BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS) add(LockMethod.BIOMETRIC)
        if (context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true) add(LockMethod.DEVICE)
        if (Build.VERSION.SDK_INT >= 30 && LockMethod.BIOMETRIC in this && LockMethod.DEVICE in this) add(LockMethod.SYSTEM)
    }

    fun prompt(activity: FragmentActivity, method: LockMethod, done: (Boolean, String?) -> Unit) {
        val allowed = when (method) {
            LockMethod.BIOMETRIC -> BIOMETRIC_WEAK
            LockMethod.DEVICE -> DEVICE_CREDENTIAL
            LockMethod.SYSTEM -> BIOMETRIC_WEAK or DEVICE_CREDENTIAL
            else -> return
        }
        try {
            val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = done(true, null)
                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = done(false, errString.toString())
                })
            val info = BiometricPrompt.PromptInfo.Builder().setTitle("Unlock KamiAuth")
                .setAllowedAuthenticators(allowed)
                .apply { if (method == LockMethod.BIOMETRIC) setNegativeButtonText("Cancel") }
                .build()
            prompt.authenticate(info)
        } catch (_: IllegalArgumentException) { done(false, "This unlock method is unavailable") }
    }
}
