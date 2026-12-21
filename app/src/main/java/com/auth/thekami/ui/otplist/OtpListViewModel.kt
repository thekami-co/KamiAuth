package com.auth.thekami.ui.otplist

import androidx.lifecycle.ViewModel
import com.auth.thekami.settings.AccountSort
import com.auth.thekami.settings.AppSettingsRepository
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.otp.OtpCodeGenerator
import tech.thekami.kamiauth.storage.domain.OtpAccountRepository
import tech.thekami.kamiauth.storage.domain.StorageResult
import tech.thekami.kamiauth.storage.domain.model.OtpAccount
import javax.inject.Inject

data class HomeState(val accounts: List<OtpAccount> = emptyList(), val loading: Boolean = true,
                     val unreadable: Int = 0, val error: String? = null)

@HiltViewModel
class OtpListViewModel @Inject constructor(private val storage: OtpAccountRepository, val codes: OtpCodeGenerator,
    private val settings: AppSettingsRepository) : ViewModel() {
    val query = MutableStateFlow("")
    val sort = settings.settings.map { it.sort }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0), AccountSort.MANUAL)
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()

    val vault = storage.observeVault().map { HomeState(it.accounts, false, it.unreadableCount) }
        .catch { emit(HomeState(loading = false, error = "The local vault couldn't be read")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0), HomeState())
    val displayed = combine(vault, query, sort) { state, term, order ->
        val words = term.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val matches = state.accounts.filter { account ->
            val otp = account.otpAuthUri
            val search = "${otp.issuer.orEmpty()} ${otp.accountName} ${otp.type} ${otp.algorithm} ${otp.digits} ${otp.period}".lowercase()
            words.all { it in search }
        }
        when (order) {
            AccountSort.MANUAL -> matches
            AccountSort.ISSUER -> matches.sortedBy { (it.otpAuthUri.issuer ?: it.otpAuthUri.accountName).lowercase() }
            AccountSort.ACCOUNT -> matches.sortedBy { it.otpAuthUri.accountName.lowercase() }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(0), emptyList())

    // Visible TOTP cards share one wall-clock ticker. There is no tick on an empty/HOTP-only screen.
    val seconds = flow {
        while (true) {
            val millis = System.currentTimeMillis()
            emit(millis / 1000L)
            delay(1000L - Math.floorMod(millis, 1000L))
        }
    }.shareIn(viewModelScope, SharingStarted.WhileSubscribed(0, replayExpirationMillis = 0), replay = 1)

    fun copyErrorCleared() { _message.value = null }
    fun changeSort(order: AccountSort) {
        viewModelScope.launch {
            try { settings.setSort(order) }
            catch (_: java.io.IOException) { _message.value = "Couldn't save sort preference" }
        }
    }
    fun delete(id: String, done: () -> Unit = {}) = mutate(done) { storage.deleteAccount(id) }
    fun update(id: String, entry: OtpAuthUri, done: () -> Unit) = mutate(done) { storage.updateAccount(id, entry) }
    fun advance(id: String) = mutate { storage.advanceCounter(id) }
    fun move(id: String, offset: Int) = mutate { storage.moveAccount(id, offset) }

    private fun mutate(done: () -> Unit = {}, operation: suspend () -> StorageResult<Unit>) {
        if (_busy.value) return
        _busy.value = true
        _message.value = null
        viewModelScope.launch {
            try {
                when (val result = operation()) {
                    is StorageResult.Success -> done()
                    is StorageResult.Failure -> _message.value = result.error.message
                }
            } finally { _busy.value = false }
        }
    }
}
