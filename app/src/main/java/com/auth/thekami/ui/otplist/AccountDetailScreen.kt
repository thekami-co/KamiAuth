package com.auth.thekami.ui.otplist

import android.content.Intent
import android.content.ActivityNotFoundException
import android.widget.Toast

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.auth.thekami.qr.QrCodeGenerator
import com.auth.thekami.settings.AccountAppearance
import com.auth.thekami.settings.AccountIdentity
import com.auth.thekami.ui.addaccount.ManualEntryTabContent
import com.auth.thekami.ui.components.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.otp.OtpAuthUriBuilder
import tech.thekami.kamiauth.otp.OtpType

internal enum class AccountAction { DETAILS, EDIT, SHARE, QR, DELETE }

@Composable
internal fun AccountDetailScreen(id: String, onBack: () -> Unit, appearance: AccountAppearance,
                        initialAction: AccountAction = AccountAction.DETAILS,
                        copyHaptics: Boolean = false,
                        viewModel: OtpListViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val vault by viewModel.vault.collectAsStateWithLifecycle()
    val account = vault.accounts.find { it.id == id }
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val error by viewModel.message.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(initialAction == AccountAction.EDIT) }
    var delete by remember { mutableStateOf(initialAction == AccountAction.DELETE) }
    var qr by remember { mutableStateOf(initialAction == AccountAction.QR) }
    var share by remember { mutableStateOf(initialAction == AccountAction.SHARE) }
    val up = { if (editing && initialAction != AccountAction.EDIT) editing = false else onBack() }
    BackHandler(editing) { up() }
    if (editing && account != null) {
        VaultPage("Edit Account", up) {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            ManualEntryTabContent(account.otpAuthUri, busy, embedded = true, editing = true, details = account.details) {
                issuer, name, secret, type, algorithm, digits, period, counter, details ->
                val changed = OtpAuthUri(type, name.trim(), issuer.trim().ifBlank { null }, secret, algorithm, digits, period, counter)
                viewModel.update(id, changed, details) { if (initialAction == AccountAction.EDIT) onBack() else editing = false }
            }
        }
        return
    }
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing, topBar = { VaultBar(if (editing) "Edit account" else "Account details", up) }) { insets ->
        Box(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets), contentAlignment = Alignment.TopCenter) {
            val entry = account?.otpAuthUri
            Column(Modifier.widthIn(max = PageWidth).fillMaxWidth()) {
                error?.let { Text(it, Modifier.padding(PageGutter), color = MaterialTheme.colorScheme.error) }
                when {
                    account == null || entry == null -> {
                        if (vault.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                        else Text(vault.error ?: "Account unavailable", Modifier.padding(PageGutter))
                    }
                    else -> Column(Modifier.verticalScroll(rememberScrollState()).padding(PageGutter),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AccountCard(entry, viewModel, appearance.copy(identity = AccountIdentity.LOGO_AND_NAME), true,
                            copyHaptics = copyHaptics,
                            onCopied = { viewModel.copied(id) })
                        SectionHeading("Account configuration", "${entry.type} · ${entry.algorithm} · ${entry.digits} digits")
                        if (entry.type == OtpType.HOTP) {
                            Text("Counter: ${entry.counter}")
                            OutlinedButton({ viewModel.advance(id) }, enabled = !busy) { Text("Advance counter") }
                        } else Text("Period: ${entry.period}s")
                        Button({ editing = true }, enabled = !busy) { Text("Edit account") }
                        OutlinedButton({ qr = true }) { Text("Show account QR") }
                        SectionHeading("Custom order", "These positions apply when General → Default sorting is set to Custom.")
                        val index = vault.accounts.indexOf(account)
                        OutlinedButton({ viewModel.move(id, -1) }, enabled = !busy && vault.accounts.getOrNull(index - 1)?.pinned == account.pinned) { Text("Move up") }
                        OutlinedButton({ viewModel.move(id, 1) }, enabled = !busy && vault.accounts.getOrNull(index + 1)?.pinned == account.pinned) { Text("Move down") }
                        TextButton({ delete = true }, enabled = !busy) { Text("Delete account", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }
    if (delete && account != null) AlertDialog(onDismissRequest = { delete = false }, title = { Text("Move this account to Trash?") },
        text = { Text("It will stop generating codes here. You can restore it from Trash for 30 days.") },
        confirmButton = { TextButton({ delete = false; viewModel.delete(id, onBack) }, enabled = !busy) { Text("Move to Trash") } },
        dismissButton = { TextButton({ delete = false }) { Text("Cancel") } })
    if (qr && account != null) AccountQrDialog(account.otpAuthUri) { qr = false }
    if (share && account != null) AlertDialog({ share = false }, title = { Text("Share account setup link?") },
        text = { Text("This link contains a reusable secret. The receiving app or person can generate your codes. Only continue if you trust them.") },
        confirmButton = { TextButton({
            share = false
            val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, OtpAuthUriBuilder().build(account.otpAuthUri))
            try { context.startActivity(Intent.createChooser(intent, "Share setup link")) }
            catch (_: ActivityNotFoundException) { Toast.makeText(context, "No sharing app available", Toast.LENGTH_SHORT).show() }
        }) { Text("Continue to Share") } }, dismissButton = { TextButton({ share = false }) { Text("Cancel") } })
}

@Composable
private fun AccountQrDialog(entry: OtpAuthUri, close: () -> Unit) {
    var ready by remember(entry) { mutableStateOf(false) }
    val image by produceState<android.graphics.Bitmap?>(null, entry) {
        value = withContext(Dispatchers.Default) { QrCodeGenerator.generate(OtpAuthUriBuilder().build(entry)) }
        ready = true
    }
    AlertDialog(close, title = { Text("Account QR") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text("This QR contains the secret. Show it only to a trusted device.")
            val bitmap = image
            if (bitmap != null) Image(bitmap.asImageBitmap(), "Account transfer QR", Modifier.size(240.dp))
            else if (ready) Text("Could not generate the QR") else LinearProgressIndicator()
        }
    }, confirmButton = { TextButton(close) { Text("Close") } })
}
