package com.auth.thekami.ui.addaccount

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tech.thekami.kamiauth.otp.OtpAlgorithm
import tech.thekami.kamiauth.otp.OtpType
import tech.thekami.kamiauth.storage.domain.StorageResult
import tech.thekami.kamiauth.storage.domain.usecase.AddManualOtpAccountUseCase
import tech.thekami.kamiauth.storage.domain.usecase.AddOtpAccountFromUriUseCase
import javax.inject.Inject

data class AddAccountUiState(
    val accountAdded: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class AddAccountViewModel @Inject constructor(
    private val addOtpAccountFromUriUseCase: AddOtpAccountFromUriUseCase,
    private val addManualOtpAccountUseCase: AddManualOtpAccountUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddAccountUiState())
    val uiState: StateFlow<AddAccountUiState> = _uiState.asStateFlow()

    fun onQrCodeScanned(rawValue: String) {
        viewModelScope.launch {
            when (val result = addOtpAccountFromUriUseCase(rawValue)) {
                is StorageResult.Success -> _uiState.update { it.copy(accountAdded = true) }
                is StorageResult.Failure -> _uiState.update { it.copy(errorMessage = result.error.message) }
            }
        }
    }

    fun addManualAccount(
        issuer: String,
        accountName: String,
        secret: String,
        type: OtpType,
        algorithm: OtpAlgorithm,
        digits: Int,
        period: Long,
        counter: Long
    ) {
        viewModelScope.launch {
            val result = addManualOtpAccountUseCase(
                issuer = issuer,
                accountName = accountName,
                secret = secret,
                type = type,
                algorithm = algorithm,
                digits = digits,
                period = period,
                counter = counter
            )
            when (result) {
                is StorageResult.Success -> _uiState.update { it.copy(accountAdded = true) }
                is StorageResult.Failure -> _uiState.update { it.copy(errorMessage = result.error.message) }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}
