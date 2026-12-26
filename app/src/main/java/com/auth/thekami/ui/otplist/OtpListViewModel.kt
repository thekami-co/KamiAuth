package com.auth.thekami.ui.otplist

import androidx.lifecycle.ViewModel
import com.auth.thekami.settings.AccountSort
import com.auth.thekami.settings.AppSettingsRepository
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.otp.OtpCodeGenerator
import tech.thekami.kamiauth.storage.domain.OtpAccountRepository
import tech.thekami.kamiauth.storage.domain.StorageResult
import tech.thekami.kamiauth.storage.domain.model.OtpAccount
import tech.thekami.kamiauth.storage.domain.model.AccountDetails
import javax.inject.Inject

data class HomeState(val accounts: List<OtpAccount> = emptyList(), val loading: Boolean = true,
                     val unreadable: Int = 0, val error: String? = null)

data class DisplayedVault(val vault: HomeState = HomeState(), val accounts: List<OtpAccount> = emptyList(),
                          val issuerCounts: Map<String?, Int> = emptyMap(), val query: String = "")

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
    private val indexed = vault.map { state ->
        state to state.accounts.groupingBy { it.otpAuthUri.issuer?.lowercase() }.eachCount()
    }
    private val whitespace = Regex("\\s+")
    val displayed = combine(indexed, query, sort) { (state, counts), term, order ->
        val words = term.trim().lowercase().split(whitespace).filter { it.isNotEmpty() }
        val matches = if (words.isEmpty()) state.accounts else state.accounts.filter { account ->
            val otp = account.otpAuthUri
            val search = "${otp.issuer.orEmpty()} ${otp.accountName} ${otp.type} ${otp.algorithm} ${otp.digits} ${otp.period} ${account.details.tags.joinToString(" ")}".lowercase()
            words.all { it in search }
        }
        val sorted = when (order) {
            AccountSort.MANUAL -> matches
            AccountSort.ISSUER -> matches.sortedBy { (it.otpAuthUri.issuer ?: it.otpAuthUri.accountName).lowercase() }
            AccountSort.ACCOUNT -> matches.sortedBy { it.otpAuthUri.accountName.lowercase() }
            AccountSort.NEWEST -> matches.sortedByDescending { it.createdAt }
            AccountSort.RECENT -> matches.sortedByDescending { it.lastUsedAt }
            AccountSort.FREQUENT -> matches.sortedWith(compareByDescending<OtpAccount> { it.usageCount }.thenByDescending { it.lastUsedAt })
        }
        DisplayedVault(state, sorted, counts, term)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(0), DisplayedVault())

    // Visible TOTP cards share one wall-clock ticker. There is no tick on an empty/HOTP-only screen.
    val seconds = flow {
        while (true) {
            val millis = System.currentTimeMillis()
            emit(millis / 1000L)
            delay(1000L - Math.floorMod(millis, 1000L))
        }
    }.shareIn(viewModelScope, SharingStarted.WhileSubscribed(0, replayExpirationMillis = 0), replay = 1)

    fun delete(id: String, done: () -> Unit = {}) = mutate(done) { storage.deleteAccount(id) }
    fun update(id: String, entry: OtpAuthUri, details: AccountDetails, done: () -> Unit) = mutate(done) { storage.updateAccount(id, entry, details) }
    fun advance(id: String) = mutate { storage.advanceCounter(id) }
    fun move(id: String, offset: Int) = mutate { storage.moveAccount(id, offset) }
    fun copied(id: String) { viewModelScope.launch { storage.recordCopy(id) } }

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
