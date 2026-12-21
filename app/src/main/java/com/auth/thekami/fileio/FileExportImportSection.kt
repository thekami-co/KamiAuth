package com.auth.thekami.fileio

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import com.auth.thekami.ui.components.*
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.auth.thekami.ui.export.ExportDialog
import com.auth.thekami.ui.export.ExportViewModel
import com.auth.thekami.ui.settings.PreferenceAnchor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(onBack: () -> Unit, onImported: (() -> Unit)? = null, lastBackup: Long = 0L,
                 onDuplicates: (() -> Unit)? = null, onTrash: (() -> Unit)? = null, onQrImport: (() -> Unit)? = null,
                 target: String? = null,
                 viewModel: FileExportImportViewModel = hiltViewModel(),
                 qrViewModel: ExportViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val qr by qrViewModel.uiState.collectAsStateWithLifecycle()
    var plaintextWarning by remember { mutableStateOf(false) }
    var exportText by remember { mutableStateOf(false) }
    var backupPassword by remember { mutableStateOf(false) }
    var andOtpChoice by remember { mutableStateOf(false) }
    var pasteUri by remember { mutableStateOf(false) }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { viewModel.open(it) } }
    val andOtp = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { viewModel.open(it, false) } }
    val legacy = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { viewModel.open(it, true) } }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        viewModel.finishBackupPicker(uri)
    }
    val plain = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.exportPlain(uri)
    }
    val text = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) viewModel.exportPlain(uri, uriText = true)
    }

    VaultPage("Data & Backup", onBack) {
        SectionHeading("Import accounts", "Review each account before saving it on this device.")
        PreferenceAnchor("import", target) {
            Button({ open.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth(), enabled = !state.busy) { Text("Import or restore from file") }
        }
        TextButton({ pasteUri = true }, enabled = !state.busy) { Text("Enter an OTP setup link") }
        if (onQrImport != null) ActionRow("Import from QR", "Scan a code or select a QR image", Icons.Default.Search, !state.busy, onQrImport)
        TransferFeedback(state)
        Text("Choose Ente Auth TXT, printable HTML or encrypted JSON v1; Aegis, 2FAS v4, Proton v1, andOTP or FreeOTP+; Bitwarden JSON or CSV; or a standard OTP URI list. Encrypted Ente backups may require more memory than this device can provide.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton({ andOtpChoice = true }, enabled = !state.busy) { Text("Open encrypted andOTP file") }
        HorizontalDivider()
        PreferenceAnchor("export", target) {
            SectionHeading("Export accounts", "Keep any exported file private. Plaintext files contain reusable sign-in secrets.")
            ActionRow("OTP URI text", "One standard setup URI per line for compatible apps", Icons.Default.Share, !state.busy) {
                exportText = true; plaintextWarning = true
            }
            ActionRow("Transfer by QR", "Show a sequence to another KamiAuth device", Icons.Default.Share,
                !qr.isLoading && !state.busy, qrViewModel::generateExportQr)
            if (qr.isLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
            qr.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            TextButton({ exportText = false; plaintextWarning = true }, enabled = !state.busy) { Text("Export plaintext JSON") }
        }
        if (onDuplicates != null) ActionRow("Duplicate accounts", "Review matching setup entries", Icons.Default.List, action = onDuplicates)
        HorizontalDivider()
        SectionHeading("Backup", "Encrypted KamiAuth backups include private notes and tags.")
        if (lastBackup > 0L) {
            val date = android.text.format.DateFormat.getMediumDateFormat(LocalContext.current).format(java.util.Date(lastBackup))
            Text("Last encrypted backup saved: $date", style = MaterialTheme.typography.bodyMedium)
        }
        PreferenceAnchor("create", target) {
            ActionRow("Create encrypted backup", "Save a password-protected .kami file. Keep its password separately.", Icons.Default.Lock, !state.busy) {
                backupPassword = true
            }
        }
        PreferenceAnchor("restore", target) {
            ActionRow("Restore backup", "Review a .kami backup and add accounts without replacing existing ones", Icons.Default.Lock, !state.busy) {
                open.launch(arrayOf("*/*"))
            }
        }
        if (onTrash != null) {
            HorizontalDivider()
            SectionHeading("Recently Deleted")
            ActionRow("Trash", "Restore recently deleted accounts", Icons.Default.Delete, action = onTrash)
        }
    }
    if (pasteUri) PasteOtpDialog(onDismiss = { pasteUri = false }, onSubmit = {
        pasteUri = false
        viewModel.scan(it)
    })
    if (andOtpChoice) ModalBottomSheet(onDismissRequest = { andOtpChoice = false }) {
        Column(Modifier.padding(PageGutter)) {
            SectionHeading("Encrypted andOTP", "These files have no format marker. Choose the version used by the exporter.")
            ActionRow("Password-protected backup", "Current andOTP binary format", Icons.Default.Lock) {
                andOtpChoice = false; andOtp.launch(arrayOf("*/*"))
            }
            ActionRow("Legacy encrypted backup", "For older andOTP exports only", Icons.Default.Lock) {
                andOtpChoice = false; legacy.launch(arrayOf("*/*"))
            }
        }
    }
    if (backupPassword) {
        PasswordDialog("Protect your backup", true, { backupPassword = false }) { password ->
            backupPassword = false
            viewModel.stageBackupPassword(password)
            create.launch("KamiAuth.kami")
        }
    }
    if (plaintextWarning) AlertDialog(onDismissRequest = { plaintextWarning = false },
        title = { Text("Export without encryption?") },
        text = { Text("This file exposes every OTP seed. Keep it offline, transfer it privately and remove it when finished.") },
        confirmButton = { TextButton({
            plaintextWarning = false
            if (exportText) text.launch("OTP-accounts.txt") else plain.launch("KamiAuth.json")
        }) { Text("Export plaintext") } },
        dismissButton = { TextButton({ plaintextWarning = false }) { Text("Cancel") } })
    state.passwordFormat?.let { format -> PasswordDialog("$format backup password", false, viewModel::reset,
        state.busy, state.message, viewModel::decrypt) }
    ImportPreviewDialog(state, viewModel::reset, viewModel::confirm, onImported)
    qr.qrBatches?.let { ExportDialog(it, qr.currentBatchIndex, qrViewModel::nextBatch, qrViewModel::previousBatch, qrViewModel::dismiss) }
}

@Composable
private fun PasteOtpDialog(onDismiss: () -> Unit, onSubmit: (String) -> Unit) {
    // Never persist pasted setup links in Android saved instance state.
    var uri by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Enter an OTP setup link") },
        text = {
            OutlinedTextField(uri, { uri = it.take(8192) }, label = { Text("otpauth:// link") },
                visualTransformation = PasswordVisualTransformation(), singleLine = true)
        },
        confirmButton = { TextButton({ onSubmit(uri.trim()) }, enabled = uri.isNotBlank()) { Text("Review account") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } })
}

@Composable
internal fun TransferFeedback(state: TransferState) {
    if (state.busy) LinearProgressIndicator()
    state.progress?.let { Text(it) }
    state.message?.let { Text(it, color = if (state.error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) }
}

@Composable
internal fun ImportPreviewDialog(state: TransferState, cancel: () -> Unit, confirm: () -> Unit,
                                 onImported: (() -> Unit)? = null) {
    val preview = state.preview ?: return
    AlertDialog(onDismissRequest = { if (!state.busy) cancel() },
        title = { Text(if (preview.completed) "Import results" else "Review ${preview.format}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(preview.rows.groupingBy { it.status }.eachCount().entries.joinToString(" · ") { "${it.value} ${it.key.label.lowercase()}" })
                LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 360.dp)) {
                    items(preview.rows, key = { it.row.source }) { item ->
                        ListItem(headlineContent = { Text(item.row.label ?: item.row.source) },
                            supportingContent = {
                                Text(listOfNotNull(item.row.source.takeIf { item.row.label != null },
                                    item.status.label, item.detail).joinToString(" · "))
                            })
                    }
                }
                TransferFeedback(state)
            }
        },
        confirmButton = {
            if (!preview.completed && preview.rows.any { it.status == ImportStatus.READY }) {
                TextButton(confirm, enabled = !state.busy) { Text("Import accounts") }
            } else if (onImported != null && preview.rows.any { it.status == ImportStatus.IMPORTED }) {
                TextButton(onImported, enabled = !state.busy) { Text("Go to Home") }
            }
        },
        dismissButton = { TextButton(cancel, enabled = !state.busy) { Text("Close") } })
}

@Composable
internal fun PasswordDialog(title: String, confirmPassword: Boolean, cancel: () -> Unit,
                            busy: Boolean = false, error: String? = null, submit: (String) -> Unit) {
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = { if (!busy) cancel() }, title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (confirmPassword) Text("Use at least 8 characters. There is no password reset.")
                OutlinedTextField(password, { if (it.length <= 256) password = it }, label = { Text("Password") },
                    singleLine = true, visualTransformation = PasswordVisualTransformation(), enabled = !busy)
                if (confirmPassword) OutlinedTextField(repeat, { if (it.length <= 256) repeat = it },
                    label = { Text("Confirm password") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                if (busy) LinearProgressIndicator()
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton({ val value = password; password = ""; repeat = ""; submit(value) },
                enabled = !busy && if (confirmPassword) password.isNotBlank() && password.length >= 8 && password == repeat else password.isNotEmpty()) {
                Text("Continue")
            }
        }, dismissButton = { TextButton(cancel, enabled = !busy) { Text("Cancel") } })
}
