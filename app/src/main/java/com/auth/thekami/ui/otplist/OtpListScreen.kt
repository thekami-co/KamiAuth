package com.auth.thekami.ui.otplist

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.auth.thekami.qr.QrCodeGenerator
import com.auth.thekami.ui.addaccount.ManualEntryTabContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.otp.OtpAuthUriBuilder
import tech.thekami.kamiauth.otp.OtpResult
import tech.thekami.kamiauth.otp.OtpType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OtpListScreen(onSettings: () -> Unit, onManual: () -> Unit, onScan: () -> Unit,
                  onDetails: (String) -> Unit, onBackup: () -> Unit, reminder: Boolean,
                  preferredName: String, viewModel: OtpListViewModel = hiltViewModel()) {
    val vault by viewModel.vault.collectAsStateWithLifecycle()
    val accounts by viewModel.displayed.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    var sorting by remember { mutableStateOf(false) }
    val rotation by animateFloatAsState(if (menu) 45f else 0f, label = "Add menu")
    BackHandler(menu) { menu = false }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); viewModel.copyErrorCleared() } }

    Scaffold(topBar = { TopAppBar(title = { Text("KamiAuth") }, actions = {
        IconButton(onSettings) { Icon(Icons.Default.Settings, contentDescription = "Settings") }
    }) }, snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.fillMaxSize()) {
                OutlinedTextField(query, { viewModel.query.value = it.take(256) }, label = { Text("Search accounts") },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), singleLine = true,
                    trailingIcon = { if (query.isNotEmpty()) TextButton({ viewModel.query.value = "" }) { Text("Clear") } })
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (preferredName.isNotBlank()) Text("Hi, $preferredName", Modifier.weight(1f)) else Spacer(Modifier.weight(1f))
                    Box {
                        TextButton({ sorting = true }) { Text(sort.label) }
                        DropdownMenu(sorting, { sorting = false }) {
                            AccountSort.entries.forEach { item -> DropdownMenuItem({ Text(item.label) }, { viewModel.sort.value = item; sorting = false }) }
                        }
                    }
                }
                if (vault.unreadable > 0) Text("${vault.unreadable} account(s) could not be read. They have not been deleted.",
                    Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.error)
                if (vault.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (vault.error != null) Text(vault.error.orEmpty(), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
                if (reminder && vault.accounts.isNotEmpty()) TextButton(onBackup, Modifier.padding(horizontal = 8.dp)) { Text("Create an encrypted backup") }
                if (!vault.loading && vault.error == null && accounts.isEmpty()) {
                    Text(if (query.isBlank()) "No accounts yet. Tap Add account to get started." else "No matching accounts.", Modifier.padding(20.dp))
                }
                LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(accounts, key = { it.id }) { account ->
                        val entry = account.otpAuthUri
                        Card {
                            ListItem(leadingContent = {
                                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.secondaryContainer) {
                                    Text((entry.issuer ?: entry.accountName).take(1).uppercase(), Modifier.padding(12.dp))
                                }
                            }, headlineContent = { Text(entry.issuer ?: entry.accountName) },
                                supportingContent = { Text(entry.accountName) }, trailingContent = {
                                    TextButton({ onDetails(account.id) }) { Text("Details") }
                                })
                            CodeContent(entry, viewModel) { code ->
                                copyOtp(context, code)
                                scope.launch { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar("Code copied") }
                            }
                        }
                    }
                }
            }
            if (menu) Box(Modifier.matchParentSize().clickable(onClickLabel = "Close add menu") { menu = false })
            Column(Modifier.align(Alignment.BottomEnd).padding(16.dp), horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AnimatedVisibility(menu) {
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton({ menu = false; onManual() }) { Text("Enter manually") }
                        FilledTonalButton({ menu = false; onScan() }) { Text("Scan QR") }
                    }
                }
                FloatingActionButton({ menu = !menu }) {
                    Icon(Icons.Default.Add, if (menu) "Close add menu" else "Add account", Modifier.rotate(rotation))
                }
            }
        }
    }
}

@Composable
private fun CodeContent(entry: OtpAuthUri, viewModel: OtpListViewModel, onCopy: (String) -> Unit) {
    val now = if (entry.type == OtpType.TOTP) {
        val seconds by viewModel.seconds.collectAsStateWithLifecycle(initialValue = System.currentTimeMillis() / 1000)
        seconds
    } else 0L
    val interval = if (entry.type == OtpType.TOTP) now / entry.period else 0L
    val otp = remember(entry, interval) { (viewModel.codes.generate(entry, now) as? OtpResult.Success)?.value }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        if (otp == null) Text("Code unavailable", color = MaterialTheme.colorScheme.error)
        else {
            Text(otp.value, Modifier.fillMaxWidth().clickable(onClickLabel = "Copy code") { onCopy(otp.value) }.padding(vertical = 10.dp),
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Monospace))
            if (entry.type == OtpType.TOTP) {
                val remaining = entry.period - Math.floorMod(now, entry.period)
                LinearProgressIndicator(progress = { remaining.toFloat() / entry.period.toFloat() }, modifier = Modifier.fillMaxWidth())
                Text("${remaining}s remaining", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountDetailScreen(id: String, onBack: () -> Unit, viewModel: OtpListViewModel = hiltViewModel()) {
    val vault by viewModel.vault.collectAsStateWithLifecycle()
    val account = vault.accounts.find { it.id == id }
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val error by viewModel.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var edit by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }
    var qr by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { kotlinx.coroutines.delay(1800); copied = false } }
    Scaffold(topBar = { TopAppBar(title = { Text(if (edit) "Edit account" else "Account details") },
        navigationIcon = { TextButton({ if (edit) edit = false else onBack() }) { Text("Back") } }) }) { insets ->
        val entry = account?.otpAuthUri
        if (account == null || entry == null) {
            Column(Modifier.padding(insets).padding(16.dp)) {
                if (vault.loading) CircularProgressIndicator() else Text(vault.error ?: "Account unavailable")
            }
        } else Column(Modifier.padding(insets)) {
            error?.let { Text(it, Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.error) }
            if (edit) ManualEntryTabContent(entry, busy) { issuer, name, secret, type, algorithm, digits, period, counter ->
                viewModel.update(id, OtpAuthUri(type, name.trim(), issuer.trim().ifBlank { null }, secret,
                    algorithm, digits, period, counter)) { edit = false }
            } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(entry.issuer ?: entry.accountName, style = MaterialTheme.typography.headlineSmall)
                Text(entry.accountName)
                Text("${entry.type} · ${entry.algorithm} · ${entry.digits} digits")
                Text(if (entry.type == OtpType.HOTP) "Counter: ${entry.counter}" else "Period: ${entry.period}s")
                CodeContent(entry, viewModel) { copyOtp(context, it); copied = true }
                if (copied) Text("Code copied")
                if (entry.type == OtpType.HOTP) OutlinedButton({ viewModel.advance(id) }, enabled = !busy) { Text("Advance counter") }
                Button({ edit = true }, enabled = !busy) { Text("Edit account") }
                OutlinedButton({ qr = true }) { Text("Show account QR") }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val index = vault.accounts.indexOf(account)
                    OutlinedButton({ viewModel.move(id, -1) }, enabled = !busy && vault.accounts.getOrNull(index - 1)?.pinned == account.pinned) { Text("Move up") }
                    OutlinedButton({ viewModel.move(id, 1) }, enabled = !busy && vault.accounts.getOrNull(index + 1)?.pinned == account.pinned) { Text("Move down") }
                }
                TextButton({ delete = true }, enabled = !busy) { Text("Delete account", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
    if (delete) AlertDialog({ delete = false }, title = { Text("Delete this account?") },
        text = { Text("Make sure you have another way to sign in. This removes the local account and cannot be undone.") },
        confirmButton = { TextButton({ delete = false; viewModel.delete(id, onBack) }, enabled = !busy) { Text("Delete") } },
        dismissButton = { TextButton({ delete = false }) { Text("Cancel") } })
    if (qr && account != null) AccountQrDialog(account.otpAuthUri) { qr = false }
}

@Composable
private fun AccountQrDialog(entry: OtpAuthUri, close: () -> Unit) {
    var bitmap by remember(entry) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var ready by remember(entry) { mutableStateOf(false) }
    LaunchedEffect(entry) {
        bitmap = withContext(Dispatchers.Default) { QrCodeGenerator.generate(OtpAuthUriBuilder().build(entry)) }
        ready = true
    }
    AlertDialog(close, title = { Text("Account QR") }, text = {
        Column {
            Text("This QR contains the secret. Show it only to a trusted device.")
            val image = bitmap
            if (image != null) Image(image.asImageBitmap(), "Account transfer QR", Modifier.size(240.dp))
            else if (ready) Text("Could not generate the QR") else LinearProgressIndicator()
        }
    }, confirmButton = { TextButton(close) { Text("Close") } })
}

private fun copyOtp(context: Context, code: String) {
    val clip = ClipData.newPlainText("One-time code", code)
    clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
}
