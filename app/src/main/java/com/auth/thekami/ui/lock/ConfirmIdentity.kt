package com.auth.thekami.ui.lock

import android.app.Activity
import android.app.KeyguardManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.auth.thekami.R
import com.auth.thekami.fileio.PasswordDialog
import com.auth.thekami.lock.AppLockState
import com.auth.thekami.lock.BiometricAuthenticator
import com.auth.thekami.lock.ProtectedPasswordVerifier
import com.auth.thekami.settings.AppSettingsRepository
import com.auth.thekami.settings.LockMethod
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

@HiltViewModel
internal class ConfirmationViewModel @Inject constructor(
    repository: AppSettingsRepository,
    private val verifier: ProtectedPasswordVerifier,
    private val lock: AppLockState
) : ViewModel() {
    val settings = repository.settings

    suspend fun verify(value: String): Boolean {
        if (!lock.canAttemptPassword()) return false
        val config = settings.first()
        val stored = config.passwordVerifier ?: return false
        if (config.lockMethod != LockMethod.PASSWORD) return false
        val chars = value.toCharArray()
        val valid = try { withContext(Dispatchers.Default) { verifier.matches(chars, stored) } }
        finally { chars.fill('\u0000') }
        if (!valid) lock.recordIncorrectPassword()
        return valid && settings.first().passwordVerifier == stored
    }
}

/** Single-use verification for sharing, revealing secrets, and changing a lock. */
@Composable
internal fun ConfirmIdentity(cancel: () -> Unit, vm: ConfirmationViewModel = hiltViewModel(), proceed: () -> Unit) {
    val config by vm.settings.collectAsStateWithLifecycle(null)
    val settings = config ?: return
    val method = settings.lockMethod
    val activity = LocalContext.current as? FragmentActivity
    val scope = rememberCoroutineScope()
    val confirmed by rememberUpdatedState(proceed)
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val credential = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK && method == LockMethod.DEVICE) confirmed() else cancel()
    }
    when (method) {
        LockMethod.PIN -> PinDialog(cancel) { PinGate(settings, cancel, verified = proceed) }
        LockMethod.PASSWORD -> {
            val failed = stringResource(R.string.transfer_unlock_failed)
            PasswordDialog(stringResource(R.string.confirm_app_password), false, cancel, busy, error) { value ->
                busy = true
                scope.launch {
                    try { if (vm.verify(value)) confirmed() else error = failed }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { error = failed }
                    finally { busy = false }
                }
            }
        }
        else -> LaunchedEffect(method) {
            when {
                method == LockMethod.NONE -> confirmed()
                activity == null -> cancel()
                method == LockMethod.DEVICE && Build.VERSION.SDK_INT < 30 -> {
                    @Suppress("DEPRECATION")
                    val intent = activity.getSystemService(KeyguardManager::class.java)
                        ?.createConfirmDeviceCredentialIntent(activity.getString(R.string.unlock_title), null)
                    if (intent == null) cancel() else try { credential.launch(intent) }
                    catch (_: android.content.ActivityNotFoundException) { cancel() }
                }
                else -> BiometricAuthenticator.prompt(activity, method) { success, _ ->
                    scope.launch { if (success && config?.lockMethod == method) confirmed() else cancel() }
                }
            }
        }
    }
}
