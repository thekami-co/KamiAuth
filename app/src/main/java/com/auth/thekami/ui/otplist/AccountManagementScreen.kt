package com.auth.thekami.ui.otplist

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

@HiltViewModel
internal class AccountManagementViewModel @Inject constructor(private val vault: OtpAccountRepository) : ViewModel() {
    val active = vault.observeVault().map<VaultSnapshot, VaultSnapshot?> { it }
        .catch { receiveError() }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val deleted = vault.observeTrash().map<List<TrashedAccount>, List<TrashedAccount>?> { it }
        .catch { receiveError() }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()
    private fun receiveError() { _error.value = "Couldn't read the local vault" }
    fun restore(id: String) = act { vault.restoreAccount(id) }
    fun erase(id: String) = act { vault.eraseAccount(id) }
    fun empty() = act { vault.emptyTrash() }
    fun trash(id: String) = act { vault.deleteAccount(id) }
    private fun act(operation: suspend () -> StorageResult<Unit>) {
        if (_busy.value) return
        _busy.value = true
        _error.value = null
        viewModelScope.launch {
            try { _error.value = (operation() as? StorageResult.Failure)?.error?.message }
            finally { _busy.value = false }
        }
    }
}

@Composable
internal fun AccountManagementScreen(trash: Boolean, onBack: () -> Unit, openAccount: (String) -> Unit,
                                     vm: AccountManagementViewModel = hiltViewModel()) {
    val busy by vm.busy.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf<(() -> Unit)?>(null) }
    var confirmTitle by remember { mutableStateOf("") }
    fun ask(title: String, action: () -> Unit) { confirmTitle = title; confirm = action }
    VaultPage(if (trash) "Recently Deleted" else "Duplicate Accounts", onBack) {
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (trash) {
            val entries by vm.deleted.collectAsStateWithLifecycle()
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
                Text("Deleted accounts are kept for 30 days. Expired entries are removed when KamiAuth runs.", Modifier.padding(16.dp))
            }
            if (entries == null && error == null) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (entries?.isEmpty() == true) SectionHeading("Trash is empty")
            if (entries?.isNotEmpty() == true) TextButton({ ask("Empty Trash?", vm::empty) }, enabled = !busy,
                modifier = Modifier.align(Alignment.End)) { Text("Empty Trash") }
            entries.orEmpty().forEach { entry ->
                val deleted = java.text.DateFormat.getDateInstance().format(java.util.Date(entry.deletedAt))
                val days = ((TrashRetentionMillis - (System.currentTimeMillis() - entry.deletedAt).coerceAtLeast(0L) + 86_399_999L) / 86_400_000L).coerceAtLeast(0L)
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            IssuerIcon(entry.issuer)
                            Column(Modifier.weight(1f)) {
                                Text(entry.issuer ?: entry.name ?: "Unreadable account", style = MaterialTheme.typography.titleMedium)
                                if (entry.issuer != null && entry.name != null) Text(entry.name)
                                Text("Deleted $deleted · $days days left", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        TextButton({ vm.restore(entry.id) }, enabled = !busy && entry.name != null) { Text("Restore") }
                        TextButton({ ask("Permanently delete this account?") { vm.erase(entry.id) } }, enabled = !busy) { Text("Permanently delete") }
                    }
                }
            }
        } else {
            val active by vm.active.collectAsStateWithLifecycle()
            val groups = remember(active) { active?.accounts.orEmpty().groupBy { it.otpAuthUri.provisioningIdentity() }.values.filter { it.size > 1 } }
            SectionHeading("Review matching accounts", "Matches have the same setup key, identity and OTP configuration. Nothing is merged automatically.")
            if (active == null && error == null) LinearProgressIndicator(Modifier.fillMaxWidth())
            if ((active?.unreadableCount ?: 0) > 0) Text("Unreadable accounts are not included in this check.")
            if (active != null && groups.isEmpty()) Text("No matching accounts in the readable vault.")
            groups.forEach { group ->
                HorizontalDivider()
                group.forEach { account ->
                    val entry = account.otpAuthUri
                    ActionRow(entry.issuer ?: entry.accountName, "${entry.accountName} · ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(account.createdAt))}", null) {
                        openAccount(account.id)
                    }
                    TextButton({ ask("Move this duplicate to Trash?") { vm.trash(account.id) } }, enabled = !busy) { Text("Move to Trash") }
                }
            }
        }
    }
    confirm?.let { action ->
        AlertDialog({ confirm = null }, title = { Text(confirmTitle) },
            text = { Text(if (trash) "This removes the selected data from the vault and cannot be undone." else "The account can be restored for 30 days.") },
            confirmButton = { TextButton({ confirm = null; action() }) { Text(if (trash) "Delete permanently" else "Move to Trash") } },
            dismissButton = { TextButton({ confirm = null }) { Text("Cancel") } })
    }
}
