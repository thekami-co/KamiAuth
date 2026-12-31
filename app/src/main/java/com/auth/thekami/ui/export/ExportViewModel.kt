package com.auth.thekami.ui.export

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.auth.thekami.migration.KamiQrTransfer
import com.auth.thekami.fileio.AccountFileCodec
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tech.thekami.kamiauth.storage.domain.OtpAccountRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class ExportUiState(
    val standard: Boolean = false,
    val isLoading: Boolean = false,
    val qrBatches: List<String>? = null,
    val currentBatchIndex: Int = 0,
    val errorMessage: String? = null
)

@HiltViewModel
class ExportViewModel @Inject constructor(
    private val storage: OtpAccountRepository,
    private val codec: AccountFileCodec
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExportUiState())
    val uiState: StateFlow<ExportUiState> = _uiState.asStateFlow()

    fun generateExportQr(selected: List<tech.thekami.kamiauth.storage.domain.model.OtpAccount>? = null) {
        if (_uiState.value.isLoading) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            try {
                val vault = storage.observeVault().first()
                val reason = when {
                    vault.unreadableCount > 0 -> "Some accounts cannot be read"
                    vault.accounts.isEmpty() -> "You have no accounts to export"
                    else -> null
                }
                if (reason != null) {
                    _uiState.update { it.copy(isLoading = false, errorMessage = reason) }
                    return@launch
                }
                val batches = withContext(Dispatchers.Default) {
                    if (selected == null) KamiQrTransfer.frames(codec.toJson(vault.accounts.map { it.otpAuthUri }), vault.accounts.size)
                    else {
                        val current = vault.accounts.associateBy { it.id }
                        require(selected.isNotEmpty() && selected.all { current[it.id]?.otpAuthUri == it.otpAuthUri })
                        selected.map { codec.toUriText(listOf(it.otpAuthUri)) }
                    }
                }
                _uiState.update { it.copy(isLoading = false, qrBatches = batches, currentBatchIndex = 0, standard = selected != null) }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { _uiState.update { it.copy(isLoading = false, errorMessage = "Cannot transfer this vault by QR. Try an encrypted backup.") } }
        }
    }

    fun nextBatch() {
        val batches = _uiState.value.qrBatches ?: return
        val next = (_uiState.value.currentBatchIndex + 1) % batches.size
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
