package com.auth.thekami.ui.otplist

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.auth.thekami.R
import com.auth.thekami.ui.components.*
import tech.thekami.kamiauth.storage.domain.SelectionChange
import tech.thekami.kamiauth.storage.domain.model.OtpAccount

@Composable
internal fun SelectionHeader(count: Int, total: Int, busy: Boolean, all: () -> Unit, close: () -> Unit) {
    Row(Modifier.fillMaxWidth().windowInsetsPadding(VaultTopBarInsets).heightIn(min = 60.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        IconButton(close, enabled = !busy) { Icon(Icons.Default.Close, stringResource(R.string.close_account_action)) }
        Text(stringResource(R.string.selection_count, count), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        TextButton(all, enabled = !busy && count < total) { Text(stringResource(R.string.select_all)) }
    }
}

@Composable
internal fun SelectionDock(accounts: List<OtpAccount>, busy: Boolean, error: String?,
                           onOpen: (String, AccountAction) -> Unit, onApply: (SelectionChange) -> Unit) {
    if (accounts.isEmpty()) return
    val single = accounts.singleOrNull()
    var expanded by remember(single?.id) { mutableStateOf(false) }
    val unpin = accounts.all { it.pinned }
    var tag by remember { mutableStateOf<String?>(null) }
    var trash by remember { mutableStateOf(false) }
    val limit = LocalConfiguration.current.screenHeightDp.dp * .43f
    Box(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
        .padding(horizontal = 12.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
        Surface(Modifier.widthIn(max = PageWidth).fillMaxWidth(), shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 6.dp) {
            Column(Modifier.animateContentSize().heightIn(max = limit).verticalScroll(rememberScrollState()).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (single != null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionTile(R.string.account_menu_edit, !busy, { onOpen(single.id, AccountAction.EDIT) }) { Icon(painterResource(R.drawable.ic_pencil_line), null) }
                    ActionTile(R.string.account_menu_share, !busy, { onOpen(single.id, AccountAction.SHARE) }) { Icon(painterResource(R.drawable.ic_send_line), null) }
                    ActionTile(R.string.account_menu_qr, !busy, { onOpen(single.id, AccountAction.QR) }) { Icon(painterResource(R.drawable.ic_quick_scan), null) }
                    ActionTile(if (expanded) R.string.selection_less else R.string.selection_more, !busy, { expanded = !expanded }) {
                        Icon(if (expanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp, null)
                    }
                }
                if (single == null || expanded) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionTile(if (unpin) R.string.unpin else R.string.pin, !busy, { onApply(SelectionChange.Pin(!unpin)) }) {
                        Icon(painterResource(R.drawable.ic_account_pin), null)
                    }
                    ActionTile(R.string.add_tag_action, !busy, { tag = "" }) { Icon(painterResource(R.drawable.ic_account_tag), null) }
                    ActionTile(R.string.backup_trash, !busy, { trash = true }) { Icon(painterResource(R.drawable.ic_trash_line), null) }
                }
            }
        }
    }
    if (trash) AlertDialog(onDismissRequest = { trash = false }, title = { Text(stringResource(R.string.trash_count, accounts.size)) },
        text = { Text(stringResource(R.string.trash_account_warning)) },
        confirmButton = { TextButton({ trash = false; onApply(SelectionChange.Trash) }, enabled = !busy) {
            Text(stringResource(R.string.move_to_trash), color = MaterialTheme.colorScheme.error)
        } }, dismissButton = { TextButton({ trash = false }) { Text(stringResource(R.string.cancel_account_action)) } })
    tag?.let { input ->
        val value = input.trim()
        val invalid = value.length > 40 || ',' in value
        AlertDialog(onDismissRequest = { tag = null }, title = { Text(stringResource(R.string.add_tag_action)) }, text = {
            OutlinedTextField(input, { tag = it }, Modifier.fillMaxWidth(), singleLine = true, isError = invalid,
                label = { Text(stringResource(R.string.tag_label)) }, supportingText = { Text(stringResource(R.string.tag_rules)) })
        }, confirmButton = { TextButton({ tag = null; onApply(SelectionChange.AddTag(value)) }, enabled = !busy && !invalid && value.isNotEmpty()) {
            Text(stringResource(R.string.add_tag_action))
        } }, dismissButton = { TextButton({ tag = null }) { Text(stringResource(R.string.cancel_account_action)) } })
    }
}

@Composable
private fun RowScope.ActionTile(label: Int, enabled: Boolean, action: () -> Unit, icon: @Composable () -> Unit) {
    val touch = LocalTouch.current
    Surface(onClick = { touch.tick(); action() }, enabled = enabled, modifier = Modifier.weight(1f),
        shape = MaterialTheme.shapes.large, color = androidx.compose.ui.graphics.Color.Transparent,
        contentColor = if (label == R.string.backup_trash) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface) {
        Column(Modifier.heightIn(min = 64.dp).padding(horizontal = 2.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) {
            Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) { icon() }
            Text(stringResource(label), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
        }
    }
}
