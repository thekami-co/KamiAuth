package com.auth.thekami.fileio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tech.thekami.kamiauth.otp.OtpAuthUriBuilder
import tech.thekami.kamiauth.storage.domain.StorageResult
import tech.thekami.kamiauth.storage.domain.usecase.AddOtpAccountFromUriUseCase
import tech.thekami.kamiauth.storage.domain.usecase.ObserveOtpAccountsUseCase
import javax.inject.Inject

data class FileExportImportUiState(
    val isLoading: Boolean = false,
    val exportContent: String? = null,
    val exportMimeType: String = "text/plain",
    val message: String? = null,
    val isError: Boolean = false
)

@HiltViewModel
class FileExportImportViewModel @Inject constructor(
    private val observeOtpAccountsUseCase: ObserveOtpAccountsUseCase,
    private val addOtpAccountFromUriUseCase: AddOtpAccountFromUriUseCase,
    private val codec: AccountFileCodec,
    private val otpAuthUriBuilder: OtpAuthUriBuilder
) : ViewModel() {

    private val _uiState = MutableStateFlow(FileExportImportUiState())
    val uiState: StateFlow<FileExportImportUiState> = _uiState.asStateFlow()

    fun prepareTextExport() {
        viewModelScope.launch {
            val accounts = observeOtpAccountsUseCase().first()
            if (accounts.isEmpty()) {
                _uiState.update { it.copy(message = "You have no accounts to export", isError = true) }
                return@launch
            }
            val content = codec.toPlainText(accounts.map { it.otpAuthUri })
            _uiState.update {
                it.copy(exportContent = content, exportMimeType = "text/plain", message = null, isError = false)
            }
        }
    }

    fun prepareJsonExport() {
        viewModelScope.launch {
            val accounts = observeOtpAccountsUseCase().first()
            if (accounts.isEmpty()) {
                _uiState.update { it.copy(message = "You have no accounts to export", isError = true) }
                return@launch
            }
            val content = codec.toJson(accounts.map { it.otpAuthUri })
            _uiState.update {
                it.copy(exportContent = content, exportMimeType = "application/json", message = null, isError = false)
            }
        }
    }

    fun clearExportContent() {
        _uiState.update { it.copy(exportContent = null) }
    }

    fun importFromFileContent(content: String, isJson: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, message = null, isError = false) }

            val rawUris: List<String> = if (isJson) {
                codec.fromJson(content).map { uri ->
                    // Re-serialize through the builder so downstream parsing stays uniform.
                    otpAuthUriBuilder.build(uri)
                }
            } else {
                codec.fromPlainText(content)
            }

            if (rawUris.isEmpty()) {
                _uiState.update {
                    it.copy(isLoading = false, message = "No valid accounts found in this file", isError = true)
                }
                return@launch
            }

            var successCount = 0
            for (rawUri in rawUris) {
                val result = addOtpAccountFromUriUseCase(rawUri)
                if (result is StorageResult.Success) successCount++
            }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    message = "Imported $successCount of ${rawUris.size} account(s)",
                    isError = successCount == 0
                )
            }
        }
    }

    fun dismissMessage() {
        _uiState.update { it.copy(message = null) }
    }
}
