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
import tech.thekami.kamiauth.backup.domain.model.RecoveryKey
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
    val newlyGeneratedRecoveryKey: String? = null,
    val restoreInput: String = "",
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

    fun onRestoreInputChanged(value: String) {
        _uiState.update { it.copy(restoreInput = value, errorMessage = null) }
    }

    fun enableBackupAndUpload() {
        if (_uiState.value.isLoading) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }

            when (val enableResult = enableBackupUseCase()) {
                is BackupResult.Failure -> {
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = enableResult.error.message)
                    }
                    return@launch
                }
                is BackupResult.Success -> {
                    val recoveryKey = enableResult.value
                    val localAccounts = observeOtpAccountsUseCase().first()
                    val entries = localAccounts.map { account ->
                        BackupEntry(
                            id = account.id,
                            otpAuthUri = account.otpAuthUri,
                            updatedAtEpochMillis = account.createdAt
                        )
                    }

                    when (val uploadResult = backupEntriesUseCase(entries, recoveryKey)) {
                        is BackupResult.Success -> {
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    newlyGeneratedRecoveryKey = recoveryKey.displayValue,
                                    successMessage = "Backup enabled — save your recovery key"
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
        }
    }

    fun dismissRecoveryKeyDisplay() {
        _uiState.update { it.copy(newlyGeneratedRecoveryKey = null) }
    }

    fun restoreFromRecoveryKey() {
        val currentInput = _uiState.value.restoreInput
        if (currentInput.isBlank() || _uiState.value.isLoading) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }

            val recoveryKey = RecoveryKey.fromRawInput(currentInput)

            when (val result = restoreBackupUseCase(recoveryKey)) {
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
                            successMessage = "Restored $restoredCount account(s)",
                            restoreInput = ""
                        )
                    }
                }
                is BackupResult.Failure -> {
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = result.error.message)
                    }
                }
            }
        }
    }
}
