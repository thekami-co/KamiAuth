package com.auth.thekami.fileio

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.auth.thekami.ui.export.ExportDialog
import com.auth.thekami.ui.export.ExportViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(onBack: () -> Unit, viewModel: FileExportImportViewModel = hiltViewModel(),
                 qrViewModel: ExportViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val qr by qrViewModel.uiState.collectAsStateWithLifecycle()
    var createPassword by remember { mutableStateOf(false) }
    var plaintextWarning by remember { mutableStateOf(false) }
    var pendingPassword by remember { mutableStateOf<String?>(null) }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(viewModel::open) }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val password = pendingPassword
        pendingPassword = null
        if (uri != null && password != null) viewModel.export(uri, password)
    }
    val plain = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.export(uri, null)
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Backup and transfer") }, navigationIcon = { TextButton(onBack) { Text("Back") } }) }) { insets ->
        Column(Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Encrypted backup", style = MaterialTheme.typography.titleLarge)
            Text("Save a password-protected .kami file to a document provider you choose. KamiAuth never uploads it. Keep the password separately: there’s no password reset.")
            Button({ createPassword = true }, enabled = !state.busy) { Text("Create encrypted backup") }
            OutlinedButton({ open.launch(arrayOf("*/*")) }, enabled = !state.busy) { Text("Import or restore from file") }
            Text("Supported: .kami, KamiAuth JSON, OTP URI text, plaintext Aegis, and 2FAS v4.")
            HorizontalDivider()
            Text("Device-to-device", style = MaterialTheme.typography.titleLarge)
            Text("Scan the animated QR sequence using a compatible KamiAuth installation. Only display it in private.")
            OutlinedButton(qrViewModel::generateExportQr, enabled = !qr.isLoading && !state.busy) { Text("Show animated transfer QR") }
            qr.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            TextButton({ plaintextWarning = true }, enabled = !state.busy) { Text("Advanced: plaintext JSON export") }
            TransferFeedback(state)
        }
    }
    if (createPassword) PasswordDialog("Protect your backup", true, { createPassword = false }) {
        createPassword = false
        pendingPassword = it
        create.launch("KamiAuth.kami")
    }
    if (plaintextWarning) AlertDialog(onDismissRequest = { plaintextWarning = false },
        title = { Text("Export without encryption?") },
        text = { Text("This file exposes every OTP seed. Do not store it in cloud storage. Use an encrypted .kami backup for normal recovery.") },
        confirmButton = { TextButton({ plaintextWarning = false; plain.launch("KamiAuth.json") }) { Text("Export plaintext") } },
        dismissButton = { TextButton({ plaintextWarning = false }) { Text("Cancel") } })
    state.passwordFormat?.let { format -> PasswordDialog("$format backup password", false, viewModel::reset,
        state.busy, state.message, viewModel::decrypt) }
    ImportPreviewDialog(state, viewModel::reset, viewModel::confirm)
    qr.qrBatches?.let { ExportDialog(it, qr.currentBatchIndex, qrViewModel::nextBatch, qrViewModel::previousBatch, qrViewModel::dismiss) }
}

@Composable
internal fun TransferFeedback(state: TransferState) {
    if (state.busy) LinearProgressIndicator()
    state.progress?.let { Text(it) }
    state.message?.let { Text(it, color = if (state.error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) }
}

@Composable
internal fun ImportPreviewDialog(state: TransferState, cancel: () -> Unit, confirm: () -> Unit) {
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
