package com.auth.thekami.ui.addaccount

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tech.thekami.kamiauth.otp.OtpAlgorithm
import tech.thekami.kamiauth.otp.OtpType
import tech.thekami.kamiauth.storage.domain.StorageResult
import tech.thekami.kamiauth.storage.domain.model.AccountDetails
import tech.thekami.kamiauth.storage.domain.usecase.AddManualOtpAccountUseCase
import javax.inject.Inject

data class AddAccountUiState(val accountAdded: Boolean = false, val errorMessage: String? = null, val busy: Boolean = false)

@HiltViewModel
class AddAccountViewModel @Inject constructor(private val addManual: AddManualOtpAccountUseCase) : ViewModel() {
    private val state = MutableStateFlow(AddAccountUiState())
    val uiState = state.asStateFlow()

    fun addManualAccount(issuer: String, accountName: String, secret: String, type: OtpType,
                         algorithm: OtpAlgorithm, digits: Int, period: Long, counter: Long, details: AccountDetails) {
        if (state.value.busy) return
        state.value = AddAccountUiState(busy = true)
        viewModelScope.launch {
            state.value = when (val result = addManual(issuer, accountName, secret, type, algorithm, digits, period, counter, details)) {
                is StorageResult.Success -> AddAccountUiState(accountAdded = true)
                is StorageResult.Failure -> AddAccountUiState(errorMessage = result.error.message)
            }
        }
    }

    fun clearError() { state.update { it.copy(errorMessage = null) } }
}
