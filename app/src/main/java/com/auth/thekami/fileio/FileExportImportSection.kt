package com.auth.thekami.fileio

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import com.auth.thekami.ui.components.*
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.auth.thekami.ui.export.ExportDialog
import com.auth.thekami.ui.export.ExportViewModel
import com.auth.thekami.ui.settings.PreferenceAnchor
import com.auth.thekami.R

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
    var importOptions by remember { mutableStateOf(false) }
    var fileFormats by remember { mutableStateOf(false) }
    var exportOptions by remember { mutableStateOf(false) }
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

    val ready = !state.busy && !qr.isLoading
    val context = LocalContext.current
    val backupStatus = remember(lastBackup, context) {
        if (lastBackup <= 0L) "No encrypted backup saved yet" else
            "Last saved ${android.text.format.DateFormat.getMediumDateFormat(context).format(java.util.Date(lastBackup))}"
    }
    VaultPage("Data & Backup", onBack) {
        TransferFeedback(state)
        if (qr.isLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
        qr.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }

        BackupGroup("Backup") {
            PreferenceAnchor("create", target, container = MaterialTheme.colorScheme.surfaceContainer) {
                BackupRow("Create encrypted backup", backupStatus, ready,
                    icon = { Icon(Icons.Default.Lock, null) }) { backupPassword = true }
            }
            BackupDivider()
            PreferenceAnchor("restore", target, container = MaterialTheme.colorScheme.surfaceContainer) {
                BackupRow("Restore backup", "Review a .kami backup without replacing existing accounts", ready) { open.launch(arrayOf("*/*")) }
            }
        }
        BackupGroup("Import accounts") {
            PreferenceAnchor("import", target, container = MaterialTheme.colorScheme.surfaceContainer) {
                BackupRow("Import from a file", "Review accounts before saving", ready) { open.launch(arrayOf("*/*")) }
            }
            if (onQrImport != null) {
                BackupDivider()
                BackupRow("Import from QR", "Scan with the camera or select an image", ready,
                    icon = { Icon(painterResource(R.drawable.ic_quick_scan), null) }, action = onQrImport)
            }
            BackupDivider()
            BackupRow("More import options", "Setup links, encrypted andOTP and supported formats", ready) { importOptions = true }
        }
        BackupGroup("Export accounts") {
            PreferenceAnchor("export", target, container = MaterialTheme.colorScheme.surfaceContainer) {
                BackupRow("Export to a plaintext file", "OTP setup links (.txt) or KamiAuth JSON", ready) { exportOptions = true }
                BackupDivider()
                BackupRow("Transfer by QR", "Show setup QR codes to another KamiAuth device", ready,
                    icon = { Icon(painterResource(R.drawable.ic_quick_scan), null) }, action = qrViewModel::generateExportQr)
            }
        }
        if (onDuplicates != null || onTrash != null) BackupGroup("Manage accounts") {
            if (onDuplicates != null) BackupRow("Duplicate accounts", "Review matching setup entries", ready, action = onDuplicates)
            if (onDuplicates != null && onTrash != null) BackupDivider()
            if (onTrash != null) BackupRow("Recently deleted", "Restore accounts from Trash", ready,
                icon = { Icon(Icons.Default.Delete, null) }, action = onTrash)
        }
    }
    if (importOptions) VaultSheet("More import options", { importOptions = false }) {
        ActionRow("Enter an OTP setup link", "Review an otpauth:// link", null) { importOptions = false; pasteUri = true }
        ActionRow("Open encrypted andOTP file", "Choose the current or legacy binary format", Icons.Default.Lock) { importOptions = false; andOtpChoice = true }
        ActionRow("Supported file formats", "See which authenticator exports you can import", null) { importOptions = false; fileFormats = true }
    }
    if (fileFormats) AlertDialog(onDismissRequest = { fileFormats = false }, title = { Text("Supported file formats") },
        text = { Text("Ente Auth TXT, printable HTML and encrypted JSON v1; Aegis, 2FAS v4, Proton v1, andOTP and FreeOTP+; Bitwarden JSON or CSV; and standard OTP URI lists. Encrypted Ente backups may require more memory than this device can provide.", Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton({ fileFormats = false }) { Text("Done") } })
    if (exportOptions) VaultSheet("Export plaintext", { exportOptions = false }) {
        Text("Both formats contain reusable secrets. Use an encrypted backup if you’re saving a copy for yourself.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ActionRow("OTP URI text", "Standard setup links (.txt)", null) { exportOptions = false; exportText = true; plaintextWarning = true }
        ActionRow("KamiAuth JSON", "Structured account export (.json)", null) { exportOptions = false; exportText = false; plaintextWarning = true }
    }
    if (pasteUri) PasteOtpDialog(onDismiss = { pasteUri = false }, onSubmit = {
        pasteUri = false
        viewModel.scan(it)
    })
    if (andOtpChoice) VaultSheet("Encrypted andOTP", { andOtpChoice = false }) {
        Text("These files have no format marker. Choose the version used by the exporter.", style = MaterialTheme.typography.bodyMedium)
        ActionRow("Password-protected backup", "Current andOTP binary format", null) {
            andOtpChoice = false; andOtp.launch(arrayOf("*/*"))
        }
        ActionRow("Legacy encrypted backup", "For older andOTP exports only", null) {
            andOtpChoice = false; legacy.launch(arrayOf("*/*"))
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
private fun BackupGroup(title: String, content: @Composable () -> Unit) = PreferenceGroup(title) { content() }

@Composable
private fun BackupRow(title: String, summary: String, enabled: Boolean,
                      icon: (@Composable () -> Unit)? = null, action: () -> Unit) = PreferenceLink(title, summary, enabled, icon, action)

@Composable
private fun BackupDivider() = PreferenceDivider()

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
                    singleLine = true, visualTransformation = PasswordVisualTransformation(), enabled = !busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                if (confirmPassword) OutlinedTextField(repeat, { if (it.length <= 256) repeat = it },
                    label = { Text("Confirm password") }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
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
