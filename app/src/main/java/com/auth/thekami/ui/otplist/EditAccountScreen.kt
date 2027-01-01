package com.auth.thekami.ui.otplist

import android.content.Intent
import android.content.ActivityNotFoundException
import android.widget.Toast

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.auth.thekami.R
import com.auth.thekami.qr.QrCodeGenerator
import com.auth.thekami.settings.AccountAppearance
import com.auth.thekami.settings.AccountIdentity
import com.auth.thekami.ui.addaccount.ManualEntryTabContent
import com.auth.thekami.ui.addaccount.rememberFormExit
import com.auth.thekami.ui.components.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.otp.OtpAuthUriBuilder
import tech.thekami.kamiauth.otp.OtpType

internal enum class AccountAction { EDIT, QR, SHARE, DELETE }

@Composable
internal fun EditAccountScreen(id: String, onBack: () -> Unit, appearance: AccountAppearance,
                        action: AccountAction = AccountAction.EDIT,
                        copyHaptics: Boolean = false,
                        viewModel: OtpListViewModel = hiltViewModel()) {
    val context = LocalContext.current
    if (action == AccountAction.QR || action == AccountAction.SHARE) {
        var authorized by remember(id, action) { mutableStateOf(false) }
        if (!authorized) {
            com.auth.thekami.ui.lock.ConfirmIdentity(onBack) { authorized = true }
            return
        }
    }
    val vault by viewModel.vault.collectAsStateWithLifecycle()
    val account = vault.accounts.find { it.id == id }
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val error by viewModel.message.collectAsStateWithLifecycle()
    val title = stringResource(when (action) {
        AccountAction.EDIT -> R.string.edit_account_title
        AccountAction.QR -> R.string.account_menu_qr
        AccountAction.SHARE -> R.string.account_menu_share
        AccountAction.DELETE -> R.string.account_menu_delete
    })
    val entry = account?.otpAuthUri
    var advancingFrom by remember(id) { mutableStateOf<Long?>(null) }
    // Keep Save disabled until the vault publishes the advanced counter, not just until the write returns.
    LaunchedEffect(entry?.counter, busy, error, advancingFrom) {
        if (advancingFrom != null && (entry?.counter != advancingFrom || !busy && error != null)) advancingFrom = null
    }
    val editBusy = busy || advancingFrom != null
    var dirty by remember(id) { mutableStateOf(false) }
    val exit = if (action == AccountAction.EDIT) rememberFormExit(dirty, editBusy, onBack) else onBack
    VaultPage(title, exit) {
        if (account == null || entry == null) {
            if (vault.loading) LoadingHint(R.string.loading_accounts)
            else Text(vault.error ?: stringResource(R.string.account_unavailable))
        } else if (action == AccountAction.EDIT) {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            AccountCard(id, entry, viewModel, appearance.copy(identity = AccountIdentity.LOGO_AND_NAME), true,
                logoDomain = account.details.logoDomain, copyHaptics = copyHaptics, onCopied = { viewModel.copied(id) })
            ManualEntryTabContent(entry, editBusy, onDirtyChange = { dirty = it }, editing = true, details = account.details,
                accountControls = { canAdvance ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (entry.type == OtpType.HOTP) {
                            Text(stringResource(R.string.account_counter, entry.counter))
                            OutlinedButton({
                                advancingFrom = entry.counter
                                viewModel.advance(id)
                            }, enabled = !editBusy && canAdvance) { Text(stringResource(R.string.advance_counter)) }
                        }
                        SectionHeading(stringResource(R.string.custom_order), stringResource(R.string.custom_order_hint))
                        val index = vault.accounts.indexOf(account)
                        OutlinedButton({ viewModel.move(id, -1) }, enabled = !editBusy && vault.accounts.getOrNull(index - 1)?.pinned == account.pinned) {
                            Text(stringResource(R.string.move_account_up))
                        }
                        OutlinedButton({ viewModel.move(id, 1) }, enabled = !editBusy && vault.accounts.getOrNull(index + 1)?.pinned == account.pinned) {
                            Text(stringResource(R.string.move_account_down))
                        }
                    }
                }) { issuer, name, secret, type, algorithm, digits, period, counter, details ->
                val changed = OtpAuthUri(type, name.trim(), issuer.trim().ifBlank { null }, secret, algorithm, digits, period, counter)
                viewModel.update(id, changed, details, onBack)
            }
        }
    }
    if (entry == null) return
    when (action) {
        AccountAction.EDIT -> Unit
        AccountAction.QR -> AccountQrDialog(entry, onBack)
        AccountAction.DELETE -> AlertDialog(
            onDismissRequest = { if (!busy) onBack() }, title = { Text(stringResource(R.string.trash_account_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.trash_account_warning))
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = { TextButton({ viewModel.delete(id, onBack) }, enabled = !busy) { Text(stringResource(R.string.move_to_trash)) } },
            dismissButton = { TextButton(onBack, enabled = !busy) { Text(stringResource(R.string.cancel_account_action)) } })
        AccountAction.SHARE -> {
            val chooserTitle = stringResource(R.string.share_setup_link)
            AlertDialog(onDismissRequest = onBack, title = { Text(stringResource(R.string.share_account_title)) },
                text = { Text(stringResource(R.string.share_account_warning)) },
                confirmButton = { TextButton({
                    val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, OtpAuthUriBuilder().build(entry))
                    try { context.startActivity(Intent.createChooser(intent, chooserTitle)) }
                    catch (_: ActivityNotFoundException) { Toast.makeText(context, R.string.no_sharing_app, Toast.LENGTH_SHORT).show() }
                    onBack()
                }) { Text(stringResource(R.string.account_menu_share)) } },
                dismissButton = { TextButton(onBack) { Text(stringResource(R.string.cancel_account_action)) } })
        }
    }
}

@Composable
private fun AccountQrDialog(entry: OtpAuthUri, close: () -> Unit) {
    var ready by remember(entry) { mutableStateOf(false) }
    val image by produceState<android.graphics.Bitmap?>(null, entry) {
        value = withContext(Dispatchers.Default) { QrCodeGenerator.generate(OtpAuthUriBuilder().build(entry)) }
        ready = true
    }
    AlertDialog(close, title = { Text(stringResource(R.string.account_qr_title)) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(stringResource(R.string.account_qr_warning))
            val bitmap = image
            if (bitmap != null) Image(bitmap.asImageBitmap(), stringResource(R.string.account_qr_description), Modifier.size(240.dp))
            else if (ready) Text(stringResource(R.string.account_qr_error)) else Box(Modifier.size(240.dp),
                contentAlignment = androidx.compose.ui.Alignment.Center) { LoadingHint(R.string.loading_qr) }
        }
    }, confirmButton = { TextButton(close) { Text(stringResource(R.string.close_account_action)) } })
}
