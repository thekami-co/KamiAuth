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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.auth.thekami.qr.QrCodeGenerator
import com.auth.thekami.ui.addaccount.ManualEntryTabContent
import com.auth.thekami.ui.components.*
import com.auth.thekami.settings.AccountSort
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
                  preferredName: String, showUsername: Boolean, viewModel: OtpListViewModel = hiltViewModel()) {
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

    Scaffold(topBar = { VaultBar("KamiAuth") {
        IconButton(onSettings) { Icon(Icons.Default.Settings, contentDescription = "Settings") }
    } }, snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).imePadding()) {
            Column(Modifier.align(Alignment.TopCenter).widthIn(max = PageWidth).fillMaxSize()) {
                VaultSearch(query) { viewModel.query.value = it.take(256) }
                Row(Modifier.fillMaxWidth().padding(horizontal = PageGutter), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (preferredName.isBlank()) "Your accounts" else "$preferredName’s accounts", style = MaterialTheme.typography.titleLarge,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (!vault.loading) Text("${accounts.size} ${if (accounts.size == 1) "account" else "accounts"}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Box {
                        TextButton({ sorting = true }) { Text(sort.label) }
                        DropdownMenu(sorting, { sorting = false }) {
                            AccountSort.entries.forEach { item -> DropdownMenuItem({ Text(item.label) }, { viewModel.changeSort(item); sorting = false }) }
                        }
                    }
                }
                if (vault.unreadable > 0) Text("${vault.unreadable} account(s) could not be read. They have not been deleted.",
                    Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.error)
                if (vault.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (vault.error != null) Text(vault.error.orEmpty(), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
                if (!vault.loading && vault.error == null && accounts.isEmpty()) {
                    Column(Modifier.fillMaxWidth().padding(PageGutter).padding(top = 24.dp)) {
                        SectionHeading(if (query.isBlank()) "No accounts yet" else "No matching accounts",
                            if (query.isBlank()) "Move codes from another authenticator or add your first account." else "Try a different issuer, username or email.")
                        if (query.isBlank()) FilledTonalButton(onBackup) { Text("Import accounts") }
                        else TextButton({ viewModel.query.value = "" }) { Text("Clear search") }
                    }
                }
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = PageGutter, end = PageGutter, bottom = 100.dp)) {
                    items(accounts, key = { it.id }) { account ->
                        val entry = account.otpAuthUri
                        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                IssuerIcon(entry.issuer)
                                Column(Modifier.weight(1f)) {
                                    Text(entry.issuer ?: entry.accountName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (showUsername && entry.issuer != null) Text(entry.accountName, style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton({ onDetails(account.id) }) { Icon(Icons.Default.MoreVert, "Details for ${entry.accountName}") }
                            }
                            CodeContent(entry, viewModel) { code ->
                                copyOtp(context, code)
                                scope.launch { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar("Code copied") }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    if (reminder && query.isBlank() && vault.accounts.isNotEmpty()) item {
                        TextButton(onBackup) { Text("Plan for recovery") }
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
                        FilledTonalButton({ menu = false; onBackup() }) { Text("Import a file") }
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
private fun VaultSearch(query: String, update: (String) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focus = LocalFocusManager.current
    OutlinedTextField(query, update, Modifier.fillMaxWidth().padding(horizontal = PageGutter, vertical = 8.dp),
        singleLine = true, shape = RoundedCornerShape(28.dp), interactionSource = interaction,
        placeholder = { Text("Search issuer, username or email") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search accounts") },
        trailingIcon = { if (query.isNotEmpty()) IconButton({ update("") }) { Icon(Icons.Default.Close, "Clear search") } },
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { focus.clearFocus() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant))
}

@Composable
private fun CodeContent(entry: OtpAuthUri, viewModel: OtpListViewModel, onCopy: (String) -> Unit) {
    val now = if (entry.type == OtpType.TOTP) {
        val seconds by viewModel.seconds.collectAsStateWithLifecycle(initialValue = System.currentTimeMillis() / 1000)
        seconds
    } else 0L
    val interval = if (entry.type == OtpType.TOTP) now / entry.period else 0L
    val otp = remember(entry, interval) { (viewModel.codes.generate(entry, now) as? OtpResult.Success)?.value }
    Column(Modifier.fillMaxWidth()) {
        if (otp == null) Text("Code unavailable", color = MaterialTheme.colorScheme.error)
        else {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClickLabel = "Copy one-time code") { onCopy(otp.value) },
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(otp.value.chunked((otp.value.length + 1) / 2).joinToString(" "), Modifier.weight(1f),
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Monospace), color = MaterialTheme.colorScheme.primary)
                Text("Copy", style = MaterialTheme.typography.labelLarge)
            }
            if (entry.type == OtpType.TOTP) {
                val remaining = entry.period - Math.floorMod(now, entry.period)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LinearProgressIndicator(progress = { remaining.toFloat() / entry.period.toFloat() }, modifier = Modifier.weight(1f))
                    Text("${remaining}s", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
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
    BackHandler(edit) { edit = false }
    Scaffold(topBar = { VaultBar(if (edit) "Edit account" else "Account details", { if (edit) edit = false else onBack() }) }) { insets ->
        val entry = account?.otpAuthUri
        if (account == null || entry == null) {
            Column(Modifier.padding(insets).padding(16.dp)) {
                if (vault.loading) CircularProgressIndicator() else Text(vault.error ?: "Account unavailable")
            }
        } else Box(Modifier.fillMaxSize().padding(insets), contentAlignment = Alignment.TopCenter) { Column(Modifier.widthIn(max = PageWidth).fillMaxWidth()) {
            error?.let { Text(it, Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.error) }
            if (edit) ManualEntryTabContent(entry, busy) { issuer, name, secret, type, algorithm, digits, period, counter ->
                viewModel.update(id, OtpAuthUri(type, name.trim(), issuer.trim().ifBlank { null }, secret,
                    algorithm, digits, period, counter)) { edit = false }
            } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                IssuerIcon(entry.issuer)
                SectionHeading(entry.issuer ?: entry.accountName, entry.accountName.takeIf { entry.issuer != null })
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text("One-time code", style = MaterialTheme.typography.labelLarge)
                        CodeContent(entry, viewModel) { copyOtp(context, it); copied = true }
                    }
                }
                SectionHeading("Account configuration", "${entry.type} · ${entry.algorithm} · ${entry.digits} digits · " +
                    if (entry.type == OtpType.HOTP) "Counter ${entry.counter}" else "${entry.period}s interval")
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
        } }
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
