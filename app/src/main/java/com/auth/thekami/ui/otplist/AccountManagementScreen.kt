package com.auth.thekami.ui.otplist

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.auth.thekami.R
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.auth.thekami.ui.components.*
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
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
                    is StorageResult.Success -> if (removeIcons.isNotEmpty() && !icons.removeChoices(removeIcons)) {
                        _error.value = "Accounts deleted, but some custom icons could not be removed."
                    }
                }
            }
            finally { _busy.value = false }
        }
    }
}

@Composable
internal fun AccountManagementScreen(trash: Boolean, onBack: () -> Unit, openAccount: (String) -> Unit,
                                     vm: AccountManagementViewModel = hiltViewModel(),
                                     header: (@Composable () -> Unit)? = null, query: String = "") {
    val busy by vm.busy.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf<(() -> Unit)?>(null) }
    var confirmTitle by remember { mutableStateOf("") }
    fun ask(title: String, action: () -> Unit) { confirmTitle = title; confirm = action }
    val deletedAccounts = if (trash) vm.deleted.collectAsStateWithLifecycle().value else null
    val entries = remember(deletedAccounts, query) {
        if (query.isBlank()) deletedAccounts else deletedAccounts?.filter {
            "${it.issuer.orEmpty()} ${it.name.orEmpty()}".contains(query.trim(), ignoreCase = true)
        }
    }
    val report = if (!trash) vm.active.collectAsStateWithLifecycle().value else null
    val title = stringResource(if (trash) R.string.backup_trash else R.string.backup_duplicates)
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing, topBar = { if (header != null) header() else VaultBar(title, onBack) }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(Modifier.widthIn(max = PageWidth).fillMaxSize().scrollFeedback(), contentPadding = PaddingValues(PageGutter),
                verticalArrangement = Arrangement.spacedBy(SectionSpacing)) {
                error?.let { message -> item { Text(message, color = MaterialTheme.colorScheme.error) } }
                if (entries == null && report == null && error == null) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                if (trash) {
                    item { Text(stringResource(R.string.trash_retention)) }
                    if (entries?.isEmpty() == true) item { SectionHeading(stringResource(if (query.isBlank()) R.string.trash_empty else R.string.no_matches)) }
                    if (!entries.isNullOrEmpty() && query.isBlank()) item {
                        val question = stringResource(R.string.empty_trash_question)
                        TextButton({ ask(question, vm::empty) }, enabled = !busy) { Text(stringResource(R.string.empty_trash)) }
                    }
                    items(entries.orEmpty(), key = { it.id }) { entry ->
                        val deleted = java.text.DateFormat.getDateInstance().format(java.util.Date(entry.deletedAt))
                        val days = ((TrashRetentionMillis - (System.currentTimeMillis() - entry.deletedAt).coerceAtLeast(0L) + 86_399_999L) / 86_400_000L).coerceAtLeast(0L)
                        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
                            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    IssuerIcon(entry.issuer)
                                    Column(Modifier.weight(1f)) {
                                        Text(entry.issuer ?: entry.name ?: stringResource(R.string.unreadable_account), style = MaterialTheme.typography.titleMedium)
                                        if (entry.issuer != null) entry.name?.let { Text(it) }
                                        Text("Deleted $deleted · $days days left", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                TextButton({ vm.restore(entry.id) }, enabled = !busy && entry.name != null) { Text(stringResource(R.string.backup_restore)) }
                                val question = stringResource(R.string.erase_question)
                                TextButton({ ask(question) { vm.erase(entry.id) } }, enabled = !busy) {
                                    Text(stringResource(R.string.erase_account), color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                } else {
                    item { Text(stringResource(R.string.duplicates_hint)) }
                    if ((report?.unreadable ?: 0) > 0) item { Text(stringResource(R.string.duplicates_unreadable)) }
                    if (report?.groups?.isEmpty() == true) item { Text(stringResource(R.string.duplicates_empty)) }
                    report?.groups.orEmpty().forEach { group ->
                        item { HorizontalDivider() }
                        items(group, key = { it.id }) { account ->
                            val entry = account.otpAuthUri
                            ActionRow(entry.issuer ?: entry.accountName, "${entry.accountName} · ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(account.createdAt))}", null) {
                                openAccount(account.id)
                            }
                            val question = stringResource(R.string.duplicate_trash_question)
                            TextButton({ ask(question) { vm.trash(account.id) } }, enabled = !busy) { Text(stringResource(R.string.move_to_trash)) }
                        }
                    }
                }
            }
        }
    }
    confirm?.let { action ->
        AlertDialog({ confirm = null }, title = { Text(confirmTitle) },
            text = { Text(if (trash) stringResource(R.string.erase_warning) else stringResource(R.string.trash_restore_hint)) },
            confirmButton = { TextButton({ confirm = null; action() }) { Text(if (trash) stringResource(R.string.erase_account) else stringResource(R.string.move_to_trash)) } },
            dismissButton = { TextButton({ confirm = null }) { Text(stringResource(R.string.cancel_account_action)) } })
    }
}
