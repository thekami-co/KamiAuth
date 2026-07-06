package com.auth.thekami

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.auth.thekami.lock.AppLockState
import com.auth.thekami.lock.BiometricAuthResult
import com.auth.thekami.lock.BiometricAuthenticator
import com.auth.thekami.navigation.KamiAuthNavGraph
import com.auth.thekami.ui.lock.LockScreen
import com.auth.thekami.ui.settings.SettingsViewModel
import com.auth.thekami.ui.theme.KamiAuthTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var appLockState: AppLockState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KamiAuthTheme {
                val settingsViewModel: SettingsViewModel = hiltViewModel()
                val settings by settingsViewModel.settings.collectAsStateWithLifecycle()

                LaunchedEffect(settings.allowScreenshots) {
                    if (settings.allowScreenshots) {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.setFlags(
                            WindowManager.LayoutParams.FLAG_SECURE,
                            WindowManager.LayoutParams.FLAG_SECURE
                        )
                    }
                }

                var isLocked by remember {
                    mutableStateOf(
                        appLockState.shouldRequireUnlock(
                            settings.biometricLockEnabled,
                            settings.autoLockDuration
                        )
                    )
                }
                var lockError by remember { mutableStateOf<String?>(null) }

                LaunchedEffect(settings.biometricLockEnabled) {
                    if (!settings.biometricLockEnabled) {
                        isLocked = false
                    } else {
                        isLocked = appLockState.shouldRequireUnlock(
                            settings.biometricLockEnabled,
                            settings.autoLockDuration
                        )
                    }
                }

                Surface(modifier = Modifier.fillMaxSize()) {
                    if (isLocked) {
                        LockScreen(
                            errorMessage = lockError,
                            onUnlockClick = {
                                lockError = null
                                BiometricAuthenticator.authenticate(this@MainActivity) { result ->
                                    when (result) {
                                        is BiometricAuthResult.Success -> {
                                            appLockState.markUnlocked()
                                            isLocked = false
                                        }
                                        is BiometricAuthResult.Cancelled -> Unit
                                        is BiometricAuthResult.Failed -> {
                                            lockError = result.message
                                        }
                                        is BiometricAuthResult.NoHardwareOrNotEnrolled -> {
                                            lockError = "No biometric method available on this device"
                                        }
                                    }
                                }
                            }
                        )
                    } else {
                        KamiAuthNavGraph()
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        appLockState.onAppBackgrounded()
    }

    override fun onStart() {
        super.onStart()
        appLockState.onAppForegrounded()
    }
}
