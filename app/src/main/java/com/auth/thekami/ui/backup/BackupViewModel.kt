package com.auth.thekami.ui.backup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tech.thekami.kamiauth.backup.domain.BackupResult
import tech.thekami.kamiauth.backup.domain.model.BackupEntry
import tech.thekami.kamiauth.backup.domain.usecase.BackupEntriesUseCase
import tech.thekami.kamiauth.backup.domain.usecase.EnableBackupUseCase
import tech.thekami.kamiauth.backup.domain.usecase.RestoreBackupUseCase
import tech.thekami.kamiauth.otp.OtpAuthUriBuilder
import tech.thekami.kamiauth.storage.domain.StorageResult
import tech.thekami.kamiauth.storage.domain.usecase.AddOtpAccountFromUriUseCase
import tech.thekami.kamiauth.storage.domain.usecase.ObserveOtpAccountsUseCase
import javax.inject.Inject

data class BackupUiState(
    val isLoading: Boolean = false,
    val isBackupEnabled: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

@HiltViewModel
class BackupViewModel @Inject constructor(
    private val enableBackupUseCase: EnableBackupUseCase,
    private val backupEntriesUseCase: BackupEntriesUseCase,
    private val restoreBackupUseCase: RestoreBackupUseCase,
    private val observeOtpAccountsUseCase: ObserveOtpAccountsUseCase,
    private val addOtpAccountFromUriUseCase: AddOtpAccountFromUriUseCase,
    private val otpAuthUriBuilder: OtpAuthUriBuilder
) : ViewModel() {

    private val _uiState = MutableStateFlow(BackupUiState())
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    /** Enables backup (if not already) and immediately uploads current accounts. */
    fun enableBackupAndUpload() {
        if (_uiState.value.isLoading) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }

            val enableResult = enableBackupUseCase()
            val enabledOrAlready = enableResult is BackupResult.Success ||
                (enableResult is BackupResult.Failure &&
                    enableResult.error == tech.thekami.kamiauth.backup.domain.BackupError.BackupAlreadyEnabled)

            if (!enabledOrAlready) {
                val message = (enableResult as BackupResult.Failure).error.message
                _uiState.update { it.copy(isLoading = false, errorMessage = message) }
                return@launch
            }

            val localAccounts = observeOtpAccountsUseCase().first()
            val entries = localAccounts.map { account ->
                BackupEntry(
                    id = account.id,
                    otpAuthUri = account.otpAuthUri,
                    updatedAtEpochMillis = account.createdAt
                )
            }

            when (val uploadResult = backupEntriesUseCase(entries)) {
                is BackupResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isBackupEnabled = true,
                            successMessage = "Backup enabled — your accounts are now synced"
                        )
                    }
                }
                is BackupResult.Failure -> {
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = uploadResult.error.message)
                    }
                }
            }
        }
    }

    /** Called automatically (e.g. right after sign-in) to pull down any existing backup. */
    fun restoreIfAvailable() {
        if (_uiState.value.isLoading) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }

            when (val result = restoreBackupUseCase()) {
                is BackupResult.Success -> {
                    var restoredCount = 0
                    result.value.forEach { entry ->
                        val rawUri = otpAuthUriBuilder.build(entry.otpAuthUri)
                        val addResult = addOtpAccountFromUriUseCase(rawUri)
                        if (addResult is StorageResult.Success) {
                            restoredCount++
                        }
                    }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isBackupEnabled = true,
                            successMessage = if (restoredCount > 0) {
                                "Restored $restoredCount account(s) from backup"
                            } else {
                                null
                            }
                        )
                    }
                }
                is BackupResult.Failure -> {
                    // BackupNotEnabled just means this is a fresh account — not an error to surface.
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
        }
    }
}
