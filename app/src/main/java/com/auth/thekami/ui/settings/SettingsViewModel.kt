package com.auth.thekami.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.auth.thekami.lock.ProtectedPasswordVerifier
import com.auth.thekami.settings.AppSettingsRepository
import com.auth.thekami.settings.AppTheme
import com.auth.thekami.settings.AccountSort
import com.auth.thekami.settings.AccountDensity
import com.auth.thekami.settings.AccountIdentity
import com.auth.thekami.settings.AutoLockDuration
import com.auth.thekami.settings.LockMethod
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(private val repository: AppSettingsRepository,
                                              private val passwordVerifier: ProtectedPasswordVerifier) : ViewModel() {
    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()
    fun clearError() { _error.value = null }

    fun screenshots(allow: Boolean) = save { repository.setAllowScreenshots(allow) }
    fun recents(hidden: Boolean) = save { repository.setHideRecents(hidden) }
    fun copyHaptics(enabled: Boolean) = save { repository.setCopyHaptics(enabled) }
    fun touchFeedback(enabled: Boolean) = save { repository.setTouchFeedback(enabled) }
    fun trashButton(enabled: Boolean) = save { repository.setTrashButton(enabled) }
    fun focusSearch(enabled: Boolean) = save { repository.setFocusSearch(enabled) }
    fun minimizeCopy(enabled: Boolean) = save { repository.setMinimizeCopy(enabled) }
    fun duration(value: AutoLockDuration) = save { repository.setAutoLockDuration(value) }
    fun theme(value: AppTheme) = save { repository.setTheme(value) }
    fun dynamicColor(enabled: Boolean) = save { repository.setDynamicColor(enabled) }
    fun identity(value: AccountIdentity) = save { repository.setIdentity(value) }
    fun density(value: AccountDensity) = save { repository.setDensity(value) }
    fun showCurrent(show: Boolean) = save { repository.setShowCurrent(show) }
    fun showNext(show: Boolean) = save { repository.setShowNext(show) }
    fun sort(value: AccountSort) = save { repository.setSort(value) }
    fun showUsername(value: Boolean) = save { repository.setShowUsername(value) }
    fun finishOnboarding(name: String) = save { repository.completeOnboarding(name) }
    fun acknowledgeLogos() = save { repository.acknowledgeLogoNotice() }

    fun pinBiometric(expected: String, enabled: Boolean) = save { repository.setPinBiometric(expected, enabled) }

    fun lock(currentVerifier: String?, currentPassword: String?, method: LockMethod, newPassword: String? = null,
             biometric: Boolean = false) = save {
        val verifier = withContext(Dispatchers.Default) {
            if (currentVerifier != null) {
                val supplied = currentPassword.orEmpty().toCharArray()
                try {
                    if (!passwordVerifier.matches(supplied, currentVerifier)) throw InvalidPassword()
                } finally { supplied.fill('\u0000') }
            }
            if (method == LockMethod.PIN) passwordVerifier.createPin(requireNotNull(newPassword))
            else if (method != LockMethod.PASSWORD) null else {
                val chars = newPassword.orEmpty().toCharArray()
                try { passwordVerifier.create(chars) } finally { chars.fill('\u0000') }
            }
        }
        repository.setLock(method, verifier, if (method == LockMethod.PIN) requireNotNull(newPassword).length else 6, biometric)
    }

    private class InvalidPassword : RuntimeException()
    private fun save(block: suspend () -> Unit) {
        if (_busy.value) return
        _busy.value = true
        _error.value = null
        viewModelScope.launch {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (_: InvalidPassword) { _error.value = "Incorrect current app password" }
            catch (_: Exception) { _error.value = "Couldn't save settings" }
            finally { _busy.value = false }
        }
    }
}
