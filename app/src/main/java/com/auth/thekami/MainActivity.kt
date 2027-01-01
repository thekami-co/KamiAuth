package com.auth.thekami

import android.animation.ValueAnimator
import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.res.stringResource
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.auth.thekami.lock.AppLockState
import com.auth.thekami.lock.BiometricAuthenticator
import com.auth.thekami.lock.ProtectedPasswordVerifier
import com.auth.thekami.navigation.KamiAuthNavGraph
import com.auth.thekami.settings.AppSettings
import com.auth.thekami.settings.AppTheme
import com.auth.thekami.settings.AppSettingsRepository
import com.auth.thekami.settings.LockMethod
import com.auth.thekami.ui.lock.LockScreen
import com.auth.thekami.ui.components.TouchFeedback
import androidx.compose.runtime.saveable.rememberSaveable
import com.auth.thekami.ui.onboarding.KeytailSplash
import com.auth.thekami.ui.theme.KamiAuthTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import tech.thekami.kamiauth.storage.domain.OtpAccountRepository

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    @Inject lateinit var appLock: AppLockState
    @Inject lateinit var repository: AppSettingsRepository
    @Inject lateinit var vault: OtpAccountRepository
    @Inject internal lateinit var icons: com.auth.thekami.icons.IconRepository
    private var cleanupRevision by mutableStateOf(0L)
    @Inject lateinit var passwordVerifier: ProtectedPasswordVerifier
    private var trashCleanup: Job? = null
    private var settings by mutableStateOf<AppSettings?>(null)
    private var settingsFailed by mutableStateOf(false)
    private var foreground by mutableStateOf(false)
    private var unlocked by mutableStateOf(false)
    private var authError by mutableStateOf<String?>(null)
    private var authBusy by mutableStateOf(false)
    private var methods by mutableStateOf(emptySet<LockMethod>())
    private var shortcut by mutableStateOf<String?>(null)
    private var showSplash by mutableStateOf(false)
    private var logoNoticeSeenThisSession by mutableStateOf(false)

    private val credentialLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        // Never accept a credential result for a different configured policy.
        if (result.resultCode == RESULT_OK && settings?.lockMethod in setOf(LockMethod.DEVICE, LockMethod.SYSTEM)) {
            unlock()
        }
        authBusy = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) appLock.invalidate()
        applyProtection(true)
        enableEdgeToEdge()
        shortcut = shortcutOf(intent)
        showSplash = savedInstanceState == null && shortcut == null && ValueAnimator.areAnimatorsEnabled()
        if (showSplash && Build.VERSION.SDK_INT >= 31) {
            // Swap identical first frames without the platform's additional exit fade.
            splashScreen.setOnExitAnimationListener { it.remove() }
        }
        lifecycleScope.launch {
            repository.settings.catch { settingsFailed = true; settings = null; applyProtection(true) }
                .collect { next ->
                    if (settings == null && foreground) appLock.foreground(next.autoLockDuration)
                    if (settings?.let { it.lockMethod != next.lockMethod || it.passwordVerifier != next.passwordVerifier } == true) {
                        appLock.invalidate()
                    }
                    unlocked = appLock.isUnlocked()
                    settings = next
                    updateProtection()
                }
        }
        setContent {
            val config = settings
            // Returning users can enter Home or the lock gate as soon as settings are known.
            if (showSplash && !settingsFailed && config?.onboardingDone != true) {
                KeytailSplash(ready = config != null) { showSplash = false }
                return@setContent
            }
            val screenState = rememberSaveableStateHolder()
            KamiAuthTheme(config?.theme ?: AppTheme.SYSTEM, config?.dynamicColor ?: false) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (config != null && config.lockMethod != LockMethod.NONE && !unlocked) {
                        // Once per visible lock screen, not on rotation, biometric return or PIN retries.
                        var notified by rememberSaveable { mutableStateOf(false) }
                        androidx.compose.runtime.LaunchedEffect(foreground) {
                            if (foreground && !notified) {
                                notified = true
                                TouchFeedback(window.decorView, config.touchFeedback).locked()
                            }
                        }
                    }
                    when {
                        settingsFailed -> Box(contentAlignment = Alignment.Center) {
                            Text("Security settings cannot be read. Your vault has not been deleted.")
                        }
                        config == null -> Box(contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                        // Do not compose any account cards (including a restored back stack)
                        // before an upgraded user has seen the new network behavior.
                        (config.lockMethod == LockMethod.NONE || unlocked) && config.onboardingDone &&
                            !config.logoNoticeSeen && !logoNoticeSeenThisSession -> AlertDialog(
                            onDismissRequest = { finish() },
                            title = { Text(stringResource(R.string.logo_notice_title)) },
                            text = { Text(stringResource(R.string.logo_notice_update)) },
                            confirmButton = { TextButton({
                                logoNoticeSeenThisSession = true
                                lifecycleScope.launch {
                                    try { repository.acknowledgeLogoNotice() }
                                    catch (_: java.io.IOException) { /* Show again next launch. */ }
                                }
                            }) { Text(stringResource(R.string.logo_notice_ack)) } }
                        )
                        config.lockMethod == LockMethod.NONE || unlocked -> screenState.SaveableStateProvider("vault") {
                            androidx.compose.runtime.LaunchedEffect(cleanupRevision) {
                                // Logo cleanup also reads encrypted rows. Give the visible vault priority.
                                delay(3_000)
                                icons.pruneUnused(vault)
                            }
                            com.auth.thekami.ui.components.TouchHost(config.touchFeedback) {
                                com.auth.thekami.updates.UpdateHost {
                                    KamiAuthNavGraph(config, shortcut) {
                                        shortcut = null
                                        if (shortcutOf(intent) != null) intent.action = null
                                    }
                                }
                            }
                        }
                        config.lockMethod == LockMethod.PIN -> com.auth.thekami.ui.components.TouchHost(config.touchFeedback) {
                            androidx.compose.runtime.key(config.passwordVerifier) {
                                com.auth.thekami.ui.lock.PinGate(config) {
                                    if (foreground && settings?.passwordVerifier == config.passwordVerifier) unlock()
                                }
                            }
                        }
                        else -> LockScreen(config.lockMethod, methods, authBusy, authError, ::authenticate, ::checkPassword)
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        trashCleanup = lifecycleScope.launch {
            while (true) {
                val purged = vault.purgeExpiredTrash()
                if (purged is tech.thekami.kamiauth.storage.domain.StorageResult.Success && purged.value > 0) cleanupRevision++
                delay(60_000L)
            }
        }
        settings?.let { appLock.foreground(it.autoLockDuration) }
        unlocked = appLock.isUnlocked()
        methods = BiometricAuthenticator.available(this)
        foreground = true
        updateProtection()
    }

    override fun onStop() {
        trashCleanup?.cancel()
        trashCleanup = null
        foreground = false
        if (settings?.lockMethod != LockMethod.NONE) applyProtection(true)
        if (!isChangingConfigurations) appLock.background()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        shortcut = shortcutOf(intent)
        if (shortcut != null) showSplash = false
    }

    private fun shortcutOf(intent: Intent?): String? = intent?.action?.takeIf { it == ACTION_ADD }

    private fun applyProtection(protect: Boolean) {
        if (protect) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(!protect && settings?.hideRecents != true)
    }

    private fun updateProtection() {
        val config = settings
        applyProtection(config == null || !config.allowScreenshots ||
            (config.lockMethod != LockMethod.NONE && (!unlocked || !foreground)))
    }

    private fun unlock() {
        if (!unlocked && foreground) TouchFeedback(window.decorView, settings?.touchFeedback == true).success()
        appLock.markUnlocked()
        unlocked = true
        authError = null
        updateProtection()
    }

    private fun authenticate(method: LockMethod) {
        if (authBusy) return
        methods = BiometricAuthenticator.available(this)
        val configured = settings?.lockMethod ?: return
        if (method !in methods || (configured != method && configured != LockMethod.SYSTEM)) return
        authBusy = true
        authError = null
        if (method == LockMethod.DEVICE && Build.VERSION.SDK_INT < 30) {
            @Suppress("DEPRECATION")
            val prompt = getSystemService(KeyguardManager::class.java)
                ?.createConfirmDeviceCredentialIntent("Unlock KamiAuth", null)
            if (prompt != null) {
                try { credentialLauncher.launch(prompt); return } catch (_: android.content.ActivityNotFoundException) { }
            }
            authBusy = false
            authError = "Device credentials are unavailable"
        } else BiometricAuthenticator.prompt(this, method) { success, message ->
            authBusy = false
            if (success && settings?.lockMethod == configured) unlock() else authError = message
        }
    }

    private fun checkPassword(value: String) {
        val verifier = settings?.passwordVerifier ?: return
        if (authBusy || settings?.lockMethod != LockMethod.PASSWORD) return
        if (!appLock.canAttemptPassword()) { authError = "Wait before trying again"; return }
        authError = null
        authBusy = true
        lifecycleScope.launch {
            val correct = withContext(Dispatchers.Default) {
                val password = value.toCharArray()
                try { passwordVerifier.matches(password, verifier) }
                catch (_: java.security.GeneralSecurityException) { false }
                finally { password.fill('\u0000') }
            }
            authBusy = false
            if (correct && settings?.passwordVerifier == verifier && foreground) unlock()
            else if (!correct) {
                appLock.recordIncorrectPassword()
                authError = "Incorrect app password"
                if (foreground) TouchFeedback(window.decorView, settings?.touchFeedback == true).rejected()
            }
        }
    }

    companion object {
        const val ACTION_ADD = "com.auth.thekami.ADD_ACCOUNT"
    }
}
