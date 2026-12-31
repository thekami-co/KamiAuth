package com.auth.thekami.ui.otplist

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.auth.thekami.R
import com.auth.thekami.ui.components.*
import tech.thekami.kamiauth.otp.OtpType
import tech.thekami.kamiauth.storage.domain.TrashRetentionMillis
import tech.thekami.kamiauth.storage.domain.TrashedAccount
import java.text.DateFormat
import java.util.Date

private class ConfirmAction(val title: Int, val label: Int, val run: () -> Unit)

@Composable
internal fun AccountManagementScreen(trash: Boolean, onBack: () -> Unit, openAccount: (String) -> Unit, showNames: Boolean,
                                     vm: AccountManagementViewModel = hiltViewModel()) {
    val busy by vm.busy.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val deleted = if (trash) vm.deleted.collectAsStateWithLifecycle().value else null
    val report = if (!trash) vm.active.collectAsStateWithLifecycle().value else null
    var pending by remember { mutableStateOf<ConfirmAction?>(null) }
    var query by remember { mutableStateOf<String?>(null) }
    val hasTrash = !deleted.isNullOrEmpty()
    LaunchedEffect(hasTrash) { if (!hasTrash) query = null }
    BackHandler(query != null) { query = null }
    val title = stringResource(if (trash) R.string.backup_trash else R.string.backup_duplicates)
    VaultScaffold(title, { if (query != null) query = null else onBack() }, actions = {
        if (hasTrash) {
            IconButton({ query = if (query == null) "" else null }) {
                if (query != null) Icon(painterResource(R.drawable.ic_x), stringResource(R.string.close_search))
                else Icon(painterResource(R.drawable.ic_search), stringResource(R.string.search_accounts))
            }
            if (query == null) AccountMenu(!busy, title) { dismiss ->
                DestructiveItem(R.string.empty_trash) {
                    dismiss()
                    pending = ConfirmAction(R.string.empty_trash_question, R.string.empty_trash, vm::empty)
                }
            }
        }
    }) {
        Column(Modifier.fillMaxSize().padding(horizontal = PageGutter)) {
            error?.let { Text(it, Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.error) }
            if (busy || (deleted == null && report == null && error == null)) LinearProgressIndicator(Modifier.fillMaxWidth())
            when {
                deleted != null -> TrashList(deleted, showNames, query, { query = it.take(256) }, busy, vm::restore) { id ->
                    pending = ConfirmAction(R.string.erase_question, R.string.erase_account) { vm.erase(id) }
                }
                report != null -> DuplicateList(report, showNames, busy, openAccount) { id ->
                    pending = ConfirmAction(R.string.duplicate_trash_question, R.string.move_to_trash) { vm.trash(id) }
                }
            }
        }
    }
    pending?.let { action ->
        AlertDialog({ pending = null }, title = { Text(stringResource(action.title)) },
            text = { Text(stringResource(if (trash) R.string.erase_warning else R.string.trash_restore_hint)) },
            confirmButton = { TextButton({ pending = null; action.run() }, enabled = !busy) {
                Text(stringResource(action.label), color = MaterialTheme.colorScheme.error)
            } }, dismissButton = { TextButton({ pending = null }) { Text(stringResource(R.string.cancel_account_action)) } })
    }
}

@Composable
private fun AccountMenu(enabled: Boolean, label: String, content: @Composable (() -> Unit) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton({ expanded = true }, enabled = enabled) {
            Icon(painterResource(R.drawable.ic_ellipsis_vertical), stringResource(R.string.actions_for, label))
        }
        DropdownMenu(expanded, { expanded = false }) { content { expanded = false } }
    }
}

@Composable
private fun DestructiveItem(label: Int, action: () -> Unit) {
    DropdownMenuItem(text = { Text(stringResource(label), color = MaterialTheme.colorScheme.error) }, onClick = action)
}

@Composable
private fun TrashList(deleted: List<TrashedAccount>, showNames: Boolean, query: String?, updateQuery: (String) -> Unit,
                      busy: Boolean, restore: (String) -> Unit, erase: (String) -> Unit) {
    if (deleted.isEmpty()) {
        EmptyAccounts(R.string.trash_empty, R.drawable.ic_empty_trash)
        return
    }
    if (query != null) {
        val focus = remember { FocusRequester() }
        OutlinedTextField(query, updateQuery, Modifier.fillMaxWidth().focusRequester(focus), singleLine = true,
            shape = MaterialTheme.shapes.large, label = { Text(stringResource(R.string.search_accounts)) })
        LaunchedEffect(Unit) { focus.requestFocus() }
    }
    val repeated = remember(deleted) { repeatedIssuers(deleted.map { it.issuer }) }
    val entries = remember(deleted, query, showNames) {
        val term = query.orEmpty().trim()
        if (term.isEmpty()) deleted else deleted.filter {
            val name = if (showNames) it.name.orEmpty() else it.id.take(6)
            "${it.issuer.orEmpty()} $name".contains(term, ignoreCase = true)
        }
    }
    if (entries.isEmpty()) {
        EmptyAccounts(R.string.no_matches, R.drawable.ic_nav_help)
        return
    }
    val dates = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = SectionSpacing),
        verticalArrangement = Arrangement.spacedBy(SectionSpacing)) {
        items(entries, key = { it.id }) { entry ->
            val title = if (entry.name == null) stringResource(R.string.unreadable_account) else
                accountLabel(entry.issuer, entry.name, showNames, stringResource(R.string.hidden_account_label, entry.id.take(6)),
                    entry.issuer.orEmpty().trim().lowercase() in repeated)
            val elapsed = (System.currentTimeMillis() - entry.deletedAt).coerceAtLeast(0L)
            val days = ((TrashRetentionMillis - elapsed + 86_399_999L) / 86_400_000L).coerceAtLeast(0L)
            val remaining = pluralStringResource(R.plurals.trash_days_left, days.toInt(), dates.format(Date(entry.deletedAt)), days)
            val name = entry.name?.takeIf { showNames && it.isNotBlank() && it != title }
            PreferenceCard {
                PreferenceRow(title, if (name == null) remaining else "$name\n$remaining", icon = { IssuerIcon(entry.issuer) }, trailing = {
                    AccountMenu(!busy, name ?: title) { dismiss ->
                        DropdownMenuItem(text = { Text(stringResource(R.string.backup_restore)) }, enabled = entry.name != null,
                            onClick = { dismiss(); restore(entry.id) })
                        DestructiveItem(R.string.erase_account) { dismiss(); erase(entry.id) }
                    }
                })
            }
        }
        item { ManagementHint(R.string.trash_retention) }
    }
}

@Composable
private fun DuplicateList(report: DuplicateReport, showNames: Boolean, busy: Boolean, open: (String) -> Unit, trash: (String) -> Unit) {
    if (report.groups.isEmpty()) {
        if (report.unreadable > 0) EmptyAccounts(R.string.incomplete_duplicate_scan, R.drawable.ic_nav_help)
        else EmptyAccounts(R.string.duplicates_empty, R.drawable.ic_no_duplicates)
        return
    }
    val dates = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = SectionSpacing),
        verticalArrangement = Arrangement.spacedBy(SectionSpacing)) {
        if (report.unreadable > 0) item { ManagementHint(R.string.duplicates_unreadable) }
        item { ManagementHint(R.string.duplicates_hint) }
        items(report.groups, key = { it.first().id }) { group ->
            val entry = group.first().otpAuthUri
            val title = accountLabel(entry.issuer, entry.accountName, showNames,
                stringResource(R.string.hidden_account_label, group.first().id.take(6)))
            PreferenceCard {
                PreferenceRow(title, entry.accountName.takeIf { showNames && it != title }, icon = { IssuerIcon(entry.issuer) }, trailing = {
                    Text(pluralStringResource(R.plurals.matching_accounts, group.size, group.size), color = MaterialTheme.colorScheme.primary)
                })
                group.forEach { account ->
                    key(account.id) {
                        PreferenceDivider()
                        val added = stringResource(R.string.account_added_date, dates.format(Date(account.createdAt)))
                        val counter = if (account.otpAuthUri.type == OtpType.HOTP)
                            stringResource(R.string.account_counter, account.otpAuthUri.counter) else null
                        PreferenceRow(added, counter, trailing = {
                            AccountMenu(!busy, added) { dismiss ->
                                DropdownMenuItem(text = { Text(stringResource(R.string.account_menu_edit)) },
                                    onClick = { dismiss(); open(account.id) })
                                DestructiveItem(R.string.move_to_trash) { dismiss(); trash(account.id) }
                            }
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun ManagementHint(label: Int) {
    Text(stringResource(label), Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun EmptyAccounts(message: Int, icon: Int) {
    val intro = remember(message) { Animatable(0f) }
    LaunchedEffect(intro) { intro.animateTo(1f, tween(280)) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Surface(Modifier.size(84.dp).graphicsLayer {
            alpha = intro.value
            scaleX = .82f + .18f * intro.value
            scaleY = scaleX
        }, shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
            Icon(painterResource(icon), null, Modifier.padding(21.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        Text(stringResource(message), Modifier.padding(top = 16.dp), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
