package com.auth.thekami.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.auth.thekami.settings.AppSettings
import com.auth.thekami.settings.AppSettingsRepository
import com.auth.thekami.settings.AutoLockDuration
import com.auth.thekami.settings.LocalModeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tech.thekami.kamiauth.auth.domain.AuthResult
import tech.thekami.kamiauth.auth.domain.usecase.SignOutUseCase
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val settingsRepository: AppSettingsRepository,
    private val signOutUseCase: SignOutUseCase,
    private val localModeRepository: LocalModeRepository
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings()
    )

    private val _isSignedOut = MutableStateFlow(false)
    val isSignedOut: StateFlow<Boolean> = _isSignedOut.asStateFlow()

    fun setAllowScreenshots(allowed: Boolean) {
        viewModelScope.launch { settingsRepository.setAllowScreenshots(allowed) }
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setBiometricLockEnabled(enabled) }
    }

    fun setAutoLockDuration(duration: AutoLockDuration) {
        viewModelScope.launch { settingsRepository.setAutoLockDuration(duration) }
    }

    fun signOut() {
        viewModelScope.launch {
            when (signOutUseCase(appContext)) {
                is AuthResult.Success -> {
                    localModeRepository.setEnabled(false)
                    _isSignedOut.update { true }
                }
                is AuthResult.Failure -> Unit
            }
        }
    }
}
