package com.auth.thekami.ui.otplist

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.auth.thekami.R
import com.auth.thekami.settings.AccountSort
import com.auth.thekami.settings.AppSettings
import com.auth.thekami.ui.components.*
import com.auth.thekami.ui.settings.SettingsViewModel
import kotlinx.coroutines.launch
import tech.thekami.kamiauth.storage.domain.model.OtpAccount

internal val AccountSort.sortLabel: Int get() = when (this) {
    AccountSort.MANUAL -> R.string.sort_custom
    AccountSort.RECENT -> R.string.sort_recent
    AccountSort.FREQUENT -> R.string.sort_frequent
    AccountSort.ISSUER -> R.string.sort_service
    AccountSort.ISSUER_DESC -> R.string.sort_service_reverse
    AccountSort.ACCOUNT -> R.string.sort_account
    AccountSort.NEWEST -> R.string.sort_newest
    AccountSort.OLDEST -> R.string.sort_oldest
}

@Composable
internal fun AccountSortSheet(selected: AccountSort, dismiss: () -> Unit, reorder: () -> Unit,
                              vm: SettingsViewModel = hiltViewModel()) {
    val busy by vm.busy.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    var requested by remember { mutableStateOf<AccountSort?>(null) }
    LaunchedEffect(selected, requested) { if (requested == selected) dismiss() }
    VaultSheet(stringResource(R.string.edit_order), dismiss) {
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.selectableGroup()) {
                listOf(AccountSort.ISSUER, AccountSort.ACCOUNT, AccountSort.FREQUENT, AccountSort.RECENT,
                    AccountSort.NEWEST, AccountSort.MANUAL, AccountSort.ISSUER_DESC, AccountSort.OLDEST).forEachIndexed { i, mode ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .35f))
                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).selectable(mode == selected, !busy, Role.RadioButton) {
                        if (mode == selected) dismiss() else { requested = mode; vm.sort(mode) }
                    }.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(mode.sortLabel), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        RadioButton(mode == selected, onClick = null, enabled = !busy)
                    }
                }
            }
        }
        PreferenceLink(stringResource(R.string.reorder_accounts), enabled = !busy,
            icon = { Icon(painterResource(R.drawable.ic_order_handle), null) }, onOpen = reorder)
        Text(stringResource(R.string.sort_usage_hint), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
    }
}

/** Keep only row IDs across rotation. No vault data is written until Save. */
internal class OrderDraft : ViewModel() {
    val ids = mutableStateListOf<String>()
    var original by mutableStateOf(emptyList<String>())
        private set

    fun start(order: List<String>) {
        if (original == order) return
        original = order
        ids.clear()
        ids.addAll(order)
    }

    fun move(from: Int, to: Int) {
        if (from != to && from in ids.indices && to in ids.indices) ids.add(to, ids.removeAt(from))
    }
}

@Composable
internal fun ReorderScreen(back: () -> Unit, settings: AppSettings, vm: OtpListViewModel = hiltViewModel(),
                          draft: OrderDraft = viewModel()) {
    val vault by vm.vault.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val error by vm.message.collectAsStateWithLifecycle()
    val accounts = remember(vault.accounts) { vault.accounts.associateBy { it.id } }
    val order = remember(vault.accounts) { vault.accounts.map { it.id } }
    LaunchedEffect(order, vault.loading) {
        if (!vault.loading && vault.error == null && vault.unreadable == 0) draft.start(order)
    }
    val dirty by remember(draft) { derivedStateOf { draft.ids != draft.original } }
    var discard by remember { mutableStateOf(false) }
    val exit: () -> Unit = { if (!busy) { if (dirty) discard = true else back() } }
    BackHandler { exit() }
    val problem = vault.error ?: when {
        vault.unreadable > 0 -> stringResource(R.string.reorder_unreadable)
        !vault.loading && accounts.size < 2 -> stringResource(R.string.reorder_empty)
        else -> null
    }
    val ready = !vault.loading && problem == null && draft.original == order
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing, topBar = {
        VaultBar(stringResource(R.string.reorder_accounts), exit)
    }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = PageWidth).fillMaxSize().padding(horizontal = PageGutter)) {
                when {
                    problem != null -> Text(problem, Modifier.padding(vertical = 16.dp))
                    !ready -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    else -> {
                        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        ReorderList(draft, accounts, settings.showUsername, !busy, Modifier.weight(1f))
                        Button({ vm.saveOrder(order, draft.ids.toList(), back) },
                            Modifier.fillMaxWidth().padding(vertical = 12.dp).heightIn(min = 48.dp),
                            enabled = !busy && (dirty || settings.sort != AccountSort.MANUAL)) {
                            Text(stringResource(R.string.reorder_save))
                        }
                    }
                }
            }
        }
    }
    if (discard) AlertDialog(onDismissRequest = { discard = false }, title = { Text(stringResource(R.string.discard_order)) },
        confirmButton = { TextButton(back) { Text(stringResource(R.string.discard_action)) } },
        dismissButton = { TextButton({ discard = false }) { Text(stringResource(R.string.keep_editing)) } })
}

private fun OtpAccount.service() = otpAuthUri.issuer?.trim()?.ifEmpty { null } ?: otpAuthUri.accountName

@Composable
private fun ReorderList(draft: OrderDraft, accounts: Map<String, OtpAccount>, showNames: Boolean,
                        enabled: Boolean, modifier: Modifier) {
    val list = rememberLazyListState()
    val touch = LocalTouch.current
    val scope = rememberCoroutineScope()
    val ids = draft.ids
    val pinned = remember(accounts) { accounts.values.count { it.pinned } }
    val repeated = remember(accounts) { accounts.values.groupingBy { it.service().lowercase() }.eachCount() }
    var editing by remember { mutableStateOf<String?>(null) }
    var dragging by remember { mutableStateOf<String?>(null) }
    var center by remember { mutableFloatStateOf(0f) }
    val edge = with(LocalDensity.current) { 48.dp.toPx() }
    // Use the list's coordinates, so moving the dragged row doesn't move the pointer target.
    LaunchedEffect(dragging, enabled) {
        val id = dragging ?: return@LaunchedEffect
        if (!enabled) return@LaunchedEffect
        while (dragging == id) {
            withFrameNanos { }
            val layout = list.layoutInfo
            val row = layout.visibleItemsInfo.firstOrNull { it.key == id } ?: break
            val from = row.index - 1 // first item is the instructions
            if (ids.getOrNull(from) != id) continue
            val target = layout.visibleItemsInfo.lastOrNull { it.index > 0 && it.offset + it.size / 2f < center }
            val destination = if (center > row.offset + row.size / 2f) target?.index?.minus(1) ?: from
                else layout.visibleItemsInfo.firstOrNull { it.index > 0 && it.offset + it.size / 2f >= center }?.index?.minus(1) ?: from
            val range = if (from < pinned) 0 until pinned else pinned until ids.size
            val to = destination.coerceIn(range)
            if (to != from) { draft.move(from, to); touch.tick() }
            val speed = when {
                center < edge && to > range.first -> (center - edge) / 4f
                center > layout.viewportEndOffset - edge && to < range.last -> (center - layout.viewportEndOffset + edge) / 4f
                else -> 0f
            }
            if (speed != 0f) list.scrollBy(speed.coerceIn(-edge / 4f, edge / 4f))
        }
    }
    LazyColumn(modifier.fillMaxWidth().scrollFeedback(), state = list, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item { Text(stringResource(R.string.reorder_hint), Modifier.padding(vertical = 10.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        itemsIndexed(ids, key = { _, id -> id }) { index, id ->
            val account = accounts.getValue(id)
            val title = account.service()
            val active = dragging == id
            val movement = if (!active) Modifier.animateItem() else Modifier.zIndex(1f).graphicsLayer {
                val row = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == id }
                translationY = if (row == null) 0f else center - row.offset - row.size / 2f
            }
            Surface(movement.fillMaxWidth(), shape = MaterialTheme.shapes.large,
                color = if (active) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer) {
                Row(Modifier.clickable(enabled = enabled, role = Role.Button,
                    onClickLabel = stringResource(R.string.reorder_action, title, index + 1, ids.size)) { editing = id }
                    .heightIn(min = 64.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text((index + 1).toString(), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 8.dp)) {
                        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                        val name = account.otpAuthUri.accountName
                        if ((showNames || repeated.getValue(title.lowercase()) > 1) && name.isNotBlank() && name != title) {
                            Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Icon(painterResource(R.drawable.ic_order_handle), null, Modifier.size(48.dp).pointerInput(id, enabled) {
                        if (!enabled) return@pointerInput
                        detectDragGestures(onDragStart = {
                            list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == id }?.let { row ->
                                center = row.offset + row.size / 2f
                                dragging = id
                            }
                        }, onDragEnd = { dragging = null }, onDragCancel = { dragging = null }) { change, delta ->
                            change.consume()
                            center = (center + delta.y).coerceIn(0f, list.layoutInfo.viewportEndOffset.toFloat())
                        }
                    }.padding(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    editing?.let { id ->
        val from = ids.indexOf(id)
        if (from < 0) return@let
        val range = if (from < pinned) 1..pinned else (pinned + 1)..ids.size
        var input by remember(id) { mutableStateOf("") }
        val position = input.toIntOrNull()?.takeIf { it in range }
        AlertDialog(onDismissRequest = { editing = null }, title = { Text(accounts.getValue(id).service()) }, text = {
            OutlinedTextField(input, { input = it }, Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text((from + 1).toString()) }, isError = input.isNotEmpty() && position == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                label = { Text(stringResource(R.string.reorder_position, range.first, range.last)) })
        }, confirmButton = {
            TextButton({
                val to = checkNotNull(position) - 1
                draft.move(from, to)
                editing = null
                scope.launch { list.scrollToItem(to + 1) }
            }, enabled = position != null && enabled) { Text(stringResource(R.string.reorder_move)) }
        }, dismissButton = { TextButton({ editing = null }) { Text(stringResource(R.string.cancel_account_action)) } })
    }
}
