package com.auth.thekami.ui.otplist

import androidx.lifecycle.ViewModel
import com.auth.thekami.settings.AccountSort
import com.auth.thekami.settings.orderedBy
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
                          val query: String = "",
                          val sort: AccountSort = AccountSort.MANUAL, val repeated: Set<String> = emptySet())

@HiltViewModel
class OtpListViewModel @Inject constructor(private val storage: OtpAccountRepository, val codes: OtpCodeGenerator,
    private val settings: AppSettingsRepository) : ViewModel() {
    val query = MutableStateFlow("")
    val selection = MutableStateFlow<Set<String>>(emptySet())
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()

    val vault = storage.observeVault().map { HomeState(it.accounts, false, it.unreadableCount) }
        .catch { emit(HomeState(loading = false, error = "The local vault couldn't be read")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(0), HomeState())
    private val whitespace = Regex("\\s+")
    private val preferences = settings.settings.map { it.sort to it.showUsername }.distinctUntilChanged()
    private var hasCompleteList = false
    private val home = storage.observeHome().map { snapshot ->
        val data = snapshot.vault
        HomeState(data.accounts, snapshot.partial, data.unreadableCount)
    }.catch { emit(HomeState(loading = false, error = "The local vault couldn't be read")) }
    val displayed: StateFlow<DisplayedVault> = combineTransform(home, query, preferences) { state, term, options ->
        val (order, showNames) = options
        // An incomplete list cannot be alphabetised or searched reliably. On resubscribe
        // keep the existing complete list until the next full Room snapshot arrives.
        if (state.loading && hasCompleteList) return@combineTransform
        if (state.loading && (order != AccountSort.MANUAL || term.isNotBlank())) {
            emit(DisplayedVault(query = term, sort = order))
            return@combineTransform
        }
        if (!state.loading) hasCompleteList = true
        val words = if (term.isBlank()) emptyList() else term.trim().lowercase().split(whitespace)
        val matches = if (words.isEmpty()) state.accounts else state.accounts.filter { account ->
            val otp = account.otpAuthUri
            val name = if (showNames) otp.accountName else account.id.take(6)
            val search = "${otp.issuer.orEmpty()} $name ${otp.type} ${otp.algorithm} ${otp.digits} ${otp.period} ${account.details.tags.joinToString(" ")}".lowercase()
            words.all { it in search }
        }
        val sorted = matches.orderedBy(order)
        val visible = if (order == AccountSort.MANUAL || sorted.none { it.pinned }) sorted else {
            val (pinned, regular) = sorted.partition { it.pinned }
            pinned + regular
        }
        val repeated = if (showNames) emptySet() else repeatedIssuers(state.accounts.map { it.otpAuthUri.issuer })
        emit(DisplayedVault(state, visible, term, order, repeated))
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
    fun applySelection(ids: Set<String>, change: tech.thekami.kamiauth.storage.domain.SelectionChange, done: () -> Unit) =
        mutate(done) { storage.changeSelection(ids, change) }
    fun saveOrder(original: List<String>, updated: List<String>, done: () -> Unit) = mutate(done) {
        var previous: AccountSort? = null
        try {
            val result = storage.saveOrder(original, updated) {
                previous = settings.selectManualOrder()
            }
            if (result is StorageResult.Success) previous = null
            result
        } finally {
            // Room can also fail during commit, after the preference has changed.
            previous?.let { old ->
                kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                    try { settings.restoreSortIfManual(old) } catch (_: java.io.IOException) { /* Write failure is already reported. */ }
                }
            }
        }
    }
    fun copied(id: String) { viewModelScope.launch { storage.recordCopy(id) } }
    fun dismissGestureHint() {
        viewModelScope.launch {
            try { settings.dismissGestureHint() } catch (_: java.io.IOException) { /* Optional hint only. */ }
        }
    }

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
