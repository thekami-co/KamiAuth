package com.auth.thekami.ui.otplist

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

@Composable
fun AccountDetailScreen(id: String, onBack: () -> Unit, appearance: AccountAppearance,
                        viewModel: OtpListViewModel = hiltViewModel()) {
    val vault by viewModel.vault.collectAsStateWithLifecycle()
    val account = vault.accounts.find { it.id == id }
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val error by viewModel.message.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }
    var qr by remember { mutableStateOf(false) }
    val up = { if (editing) editing = false else onBack() }
    BackHandler(editing) { editing = false }
    Scaffold(topBar = { VaultBar(if (editing) "Edit account" else "Account details", up) }) { insets ->
        Box(Modifier.fillMaxSize().padding(insets), contentAlignment = Alignment.TopCenter) {
            val entry = account?.otpAuthUri
            Column(Modifier.widthIn(max = PageWidth).fillMaxWidth()) {
                error?.let { Text(it, Modifier.padding(PageGutter), color = MaterialTheme.colorScheme.error) }
                when {
                    account == null || entry == null -> {
                        if (vault.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                        else Text(vault.error ?: "Account unavailable", Modifier.padding(PageGutter))
                    }
                    editing -> ManualEntryTabContent(entry, busy) { issuer, name, secret, type, algorithm, digits, period, counter ->
                        val changed = OtpAuthUri(type, name.trim(), issuer.trim().ifBlank { null }, secret, algorithm, digits, period, counter)
                        viewModel.update(id, changed) { editing = false }
                    }
                    else -> Column(Modifier.verticalScroll(rememberScrollState()).padding(PageGutter),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AccountCard(entry, viewModel, appearance.copy(identity = AccountIdentity.LOGO_AND_NAME), true)
                        SectionHeading("Account configuration", "${entry.type} · ${entry.algorithm} · ${entry.digits} digits")
                        if (entry.type == OtpType.HOTP) {
                            Text("Counter: ${entry.counter}")
                            OutlinedButton({ viewModel.advance(id) }, enabled = !busy) { Text("Advance counter") }
                        } else Text("Period: ${entry.period}s")
                        Button({ editing = true }, enabled = !busy) { Text("Edit account") }
                        OutlinedButton({ qr = true }) { Text("Show account QR") }
                        val index = vault.accounts.indexOf(account)
                        OutlinedButton({ viewModel.move(id, -1) }, enabled = !busy && vault.accounts.getOrNull(index - 1)?.pinned == account.pinned) { Text("Move up") }
                        OutlinedButton({ viewModel.move(id, 1) }, enabled = !busy && vault.accounts.getOrNull(index + 1)?.pinned == account.pinned) { Text("Move down") }
                        TextButton({ delete = true }, enabled = !busy) { Text("Delete account", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }
    if (delete) AlertDialog(onDismissRequest = { delete = false }, title = { Text("Delete this account?") },
        text = { Text("Make sure you have another way to sign in. This removes the local account and cannot be undone.") },
        confirmButton = { TextButton({ delete = false; viewModel.delete(id, onBack) }, enabled = !busy) { Text("Delete") } },
        dismissButton = { TextButton({ delete = false }) { Text("Cancel") } })
    if (qr && account != null) AccountQrDialog(account.otpAuthUri) { qr = false }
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
