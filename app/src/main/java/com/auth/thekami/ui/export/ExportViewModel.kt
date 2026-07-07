package com.auth.thekami.ui.export

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.auth.thekami.migration.GoogleAuthMigrationBuilder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tech.thekami.kamiauth.storage.domain.usecase.ObserveOtpAccountsUseCase
import javax.inject.Inject

data class ExportUiState(
    val isLoading: Boolean = false,
    val qrBatches: List<String>? = null,
    val currentBatchIndex: Int = 0,
    val errorMessage: String? = null
)

@HiltViewModel
class ExportViewModel @Inject constructor(
    private val observeOtpAccountsUseCase: ObserveOtpAccountsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExportUiState())
    val uiState: StateFlow<ExportUiState> = _uiState.asStateFlow()

    fun generateExportQr() {
        if (_uiState.value.isLoading) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            val accounts = observeOtpAccountsUseCase().first()
            if (accounts.isEmpty()) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "You have no accounts to export")
                }
                return@launch
            }

            val batches = GoogleAuthMigrationBuilder.buildBatches(accounts.map { it.otpAuthUri })
            _uiState.update {
                it.copy(isLoading = false, qrBatches = batches, currentBatchIndex = 0)
            }
        }
    }

    fun nextBatch() {
        val batches = _uiState.value.qrBatches ?: return
        val next = (_uiState.value.currentBatchIndex + 1).coerceAtMost(batches.size - 1)
        _uiState.update { it.copy(currentBatchIndex = next) }
    }

    fun previousBatch() {
        val prev = (_uiState.value.currentBatchIndex - 1).coerceAtLeast(0)
        _uiState.update { it.copy(currentBatchIndex = prev) }
    }

    fun dismiss() {
        _uiState.update { it.copy(qrBatches = null) }
    }
}
