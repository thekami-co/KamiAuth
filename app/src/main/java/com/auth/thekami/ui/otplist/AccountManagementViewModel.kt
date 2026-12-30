package com.auth.thekami.ui.otplist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import tech.thekami.kamiauth.otp.provisioningIdentity
import tech.thekami.kamiauth.storage.domain.*
import tech.thekami.kamiauth.storage.domain.model.OtpAccount

internal data class DuplicateReport(val unreadable: Int, val groups: List<List<OtpAccount>>)

@HiltViewModel
internal class AccountManagementViewModel @Inject constructor(
    private val vault: OtpAccountRepository,
    private val icons: com.auth.thekami.icons.IconRepository
) : ViewModel() {
    val active = vault.observeVault().map<VaultSnapshot, DuplicateReport?> { snapshot ->
        DuplicateReport(snapshot.unreadableCount, snapshot.accounts.groupBy { it.otpAuthUri.provisioningIdentity() }
            .values.filter { it.size > 1 })
    }.flowOn(Dispatchers.Default)
        .catch { receiveError() }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val deleted = vault.observeTrash().map<List<TrashedAccount>, List<TrashedAccount>?> { it }
        .catch { receiveError() }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()
    private fun receiveError() { _error.value = "Couldn't read the local vault" }
    fun restore(id: String) = act { vault.restoreAccount(id) }
    fun erase(id: String) = act(listOf(id)) { vault.eraseAccount(id) }
    fun empty() = act(deleted.value.orEmpty().map { it.id }) { vault.emptyTrash() }
    fun trash(id: String) = act { vault.deleteAccount(id) }
    private fun act(removeIcons: List<String> = emptyList(), operation: suspend () -> StorageResult<Unit>) {
        if (_busy.value) return
        _busy.value = true
        _error.value = null
        viewModelScope.launch {
            try {
                when (val result = operation()) {
                    is StorageResult.Failure -> _error.value = result.error.message
                    is StorageResult.Success -> if (removeIcons.isNotEmpty()) {
                        if (!icons.removeChoices(removeIcons)) _error.value = "Accounts deleted, but some custom icons could not be removed."
                        icons.pruneUnused(vault)
                    }
                }
            }
            finally { _busy.value = false }
        }
    }
}
