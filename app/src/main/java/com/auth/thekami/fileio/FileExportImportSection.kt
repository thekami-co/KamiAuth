package com.auth.thekami.fileio

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.withResumed
import com.auth.thekami.R
import com.auth.thekami.ui.components.*
import com.auth.thekami.ui.export.ExportDialog
import com.auth.thekami.ui.export.ExportViewModel
import com.auth.thekami.ui.settings.PreferenceAnchor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(onBack: () -> Unit, onImported: (() -> Unit)? = null, lastBackup: Long = 0L,
                 onDuplicates: (() -> Unit)? = null, onTrash: (() -> Unit)? = null, onQrImport: (() -> Unit)? = null,
                 target: String? = null, recovery: Boolean = false,
                 viewModel: FileExportImportViewModel = hiltViewModel(),
                 qrViewModel: ExportViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val qr by qrViewModel.uiState.collectAsStateWithLifecycle()
    var plaintextWarning by remember { mutableStateOf(false) }
    var exportFormat by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(PlainFormat.KAMI) }
    var backupPassword by remember { mutableStateOf(false) }
    var andOtpChoice by remember { mutableStateOf(false) }
    var pasteUri by remember { mutableStateOf(false) }
    var importOptions by remember { mutableStateOf(false) }
    var fileFormats by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var exportOptions by remember { mutableStateOf(false) }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { viewModel.open(it) } }
    val andOtp = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { viewModel.open(it, false) } }
    val legacy = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { viewModel.open(it, true) } }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        viewModel.finishBackupPicker(uri)
    }
    val plain = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.exportPlain(uri, exportFormat)
    }
    val text = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) viewModel.exportPlain(uri, PlainFormat.LINKS)
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val ready = !state.busy && state.backupFile == null && state.confirmParts == 0 && !qr.isLoading
    val safeBack = { if (ready) onBack() }
    BackHandler(!ready) { }
    fun launchPicker(action: () -> Unit) {
        try { action() }
        catch (_: android.content.ActivityNotFoundException) { viewModel.pickerUnavailable() }
        catch (_: SecurityException) { viewModel.pickerUnavailable() }
    }
    if (state.confirmParts > 1) {
        AlertDialog(onDismissRequest = { viewModel.cancelBackup() },
            title = { Text(stringResource(R.string.backup_parts_title, state.confirmParts)) },
            text = { Text(stringResource(R.string.backup_parts_hint)) },
            confirmButton = { TextButton(viewModel::requestPart, enabled = !state.busy) {
                Text(stringResource(R.string.continue_action))
            } }, dismissButton = { TextButton({ viewModel.cancelBackup() }) {
                Text(stringResource(R.string.cancel_account_action))
            } })
    }
    LaunchedEffect(state.chooseDestination, state.busy, state.backupFile, lifecycle) {
        if (state.chooseDestination && !state.busy) lifecycle.withResumed {
            val file = state.backupFile ?: return@withResumed
            viewModel.pickerLaunched()
            launchPicker { create.launch(file) }
        }
    }
    val context = LocalContext.current
    val backupStatus = if (lastBackup <= 0L) stringResource(R.string.no_backup) else
        stringResource(R.string.last_backup, android.text.format.DateFormat.getMediumDateFormat(context).format(java.util.Date(lastBackup)))
    val setup = onImported != null
    fun chooseFile() = launchPicker { open.launch(arrayOf("*/*")) }
    val title = when {
        setup -> R.string.setup_import
        recovery -> R.string.recovery_title
        else -> R.string.title_data_backup
    }
    VaultPage(stringResource(title), safeBack) {
        if (recovery) Text(stringResource(R.string.welcome_backup_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
        TransferFeedback(state)
        if (state.progress != null) OutlinedButton(viewModel::reset, enabled = ready) {
            Text(stringResource(R.string.reset_qr_transfer))
        }
        if (qr.isLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
        qr.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }

        if (setup) {
            PreferenceGroup(stringResource(R.string.backup_restore)) {
                PreferenceLink(stringResource(R.string.restore_kami), stringResource(R.string.restore_hint), ready,
                    icon = { Icon(painterResource(R.drawable.ic_lock_keyhole), null) }, onOpen = ::chooseFile)
            }
            PreferenceGroup(stringResource(R.string.backup_import)) {
                PreferenceLink(stringResource(R.string.import_by_app), stringResource(R.string.formats_summary), ready) { fileFormats = true }
                PreferenceDivider()
                PreferenceLink(stringResource(R.string.choose_file), stringResource(R.string.import_file_hint), ready, onOpen = ::chooseFile)
                PreferenceDivider()
                PreferenceLink(stringResource(R.string.enter_link), stringResource(R.string.review_link), ready) { pasteUri = true }
            }
            return@VaultPage
        }
        PreferenceGroup(stringResource(R.string.backup_title)) {
            PreferenceAnchor("create", target) {
                PreferenceLink(stringResource(R.string.backup_create), backupStatus, ready) { backupPassword = true }
            }
            PreferenceDivider()
            PreferenceAnchor("restore", target) {
                PreferenceLink(stringResource(R.string.backup_restore), stringResource(R.string.restore_hint), ready, onOpen = ::chooseFile)
            }
        }
        PreferenceGroup(stringResource(R.string.transfer_group)) {
            PreferenceAnchor("import", target) {
                PreferenceLink(stringResource(R.string.backup_import), stringResource(R.string.import_hint), ready) { importOptions = true }
            }
            PreferenceDivider()
            PreferenceAnchor("export", target) {
                PreferenceLink(stringResource(R.string.backup_export), stringResource(R.string.export_hint), ready) { exportOptions = true }
            }
        }
        if (onDuplicates != null || onTrash != null) PreferenceGroup(stringResource(R.string.manage_group)) {
            if (onDuplicates != null) PreferenceLink(stringResource(R.string.backup_duplicates), stringResource(R.string.duplicates_summary), ready, onOpen = onDuplicates)
            if (onDuplicates != null && onTrash != null) PreferenceDivider()
            if (onTrash != null) PreferenceLink(stringResource(R.string.backup_trash), stringResource(R.string.trash_summary), ready, onOpen = onTrash)
        }
    }
    if (importOptions) VaultSheet(stringResource(R.string.backup_import), { importOptions = false }) {
        PreferenceLink(stringResource(R.string.choose_file)) { importOptions = false; chooseFile() }
        if (onQrImport != null) PreferenceLink(stringResource(R.string.scan_qr), stringResource(R.string.qr_sources)) { importOptions = false; onQrImport() }
        PreferenceLink(stringResource(R.string.enter_link), stringResource(R.string.review_link)) { importOptions = false; pasteUri = true }
        PreferenceLink(stringResource(R.string.andotp_file), stringResource(R.string.andotp_format), icon = { Icon(painterResource(R.drawable.ic_lock_keyhole), null) }) { importOptions = false; andOtpChoice = true }
        PreferenceLink(stringResource(R.string.import_by_app), stringResource(R.string.formats_summary)) { importOptions = false; fileFormats = true }
    }
    if (fileFormats) ImportGuide(onDismiss = { fileFormats = false },
        file = { fileFormats = false; chooseFile() },
        encryptedAndOtp = { fileFormats = false; andOtpChoice = true },
        qr = onQrImport?.let { scan -> { fileFormats = false; scan() } })
    if (exportOptions) VaultSheet(stringResource(R.string.backup_export), { exportOptions = false }) {
        Button({ exportOptions = false; backupPassword = true }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
            Text(stringResource(R.string.backup_create))
        }
        Text(stringResource(R.string.export_privacy),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PreferenceLink(stringResource(R.string.qr_transfer), stringResource(R.string.qr_transfer_hint)) { exportOptions = false; qrViewModel.generateExportQr() }
        fun select(format: PlainFormat) {
            exportOptions = false
            exportFormat = format
            plaintextWarning = true
        }
        PreferenceLink(stringResource(R.string.uri_format), stringResource(R.string.uri_hint)) { select(PlainFormat.LINKS) }
        PreferenceLink(stringResource(R.string.aegis_format), stringResource(R.string.aegis_hint)) { select(PlainFormat.AEGIS) }
        PreferenceLink(stringResource(R.string.andotp_plain_format), stringResource(R.string.andotp_plain_hint)) { select(PlainFormat.ANDOTP) }
        PreferenceLink(stringResource(R.string.native_format), stringResource(R.string.native_hint)) { select(PlainFormat.KAMI) }
    }
    if (pasteUri) PasteOtpDialog(onDismiss = { pasteUri = false }, onSubmit = {
        pasteUri = false
        viewModel.scan(it)
    })
    if (andOtpChoice) VaultSheet(stringResource(R.string.encrypted_andotp), { andOtpChoice = false }) {
        Text(stringResource(R.string.andotp_hint), style = MaterialTheme.typography.bodyMedium)
        PreferenceLink(stringResource(R.string.andotp_password), stringResource(R.string.andotp_current)) {
            andOtpChoice = false; launchPicker { andOtp.launch(arrayOf("*/*")) }
        }
        PreferenceLink(stringResource(R.string.andotp_legacy), stringResource(R.string.legacy_hint)) {
            andOtpChoice = false; launchPicker { legacy.launch(arrayOf("*/*")) }
        }
    }
    if (backupPassword) {
        PasswordDialog(stringResource(R.string.protect_backup), true, { backupPassword = false }) { password ->
            backupPassword = false
            viewModel.prepareBackup(password)
        }
    }
    if (plaintextWarning) {
        val aegis = exportFormat == PlainFormat.AEGIS
        var checking by remember(exportFormat) { mutableStateOf(aegis) }
        var report by remember(exportFormat) { mutableStateOf<ImportCompatibility?>(null) }
        LaunchedEffect(exportFormat) {
            if (aegis) {
                try { report = viewModel.compatibility() }
                catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (_: Exception) { report = null }
                finally { checking = false }
            }
        }
        AlertDialog(onDismissRequest = { plaintextWarning = false },
        title = { Text(stringResource(R.string.export_question)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.export_warning))
                if (aegis) {
                    Text(stringResource(R.string.aegis_limits))
                    val counts = report
                    if (checking) LinearProgressIndicator(Modifier.fillMaxWidth())
                    else if (counts != null) {
                        Text(stringResource(R.string.aegis_count, counts.total))
                        if (counts.twoFasExcluded > 0) Text(stringResource(R.string.twofas_excluded, counts.twoFasExcluded),
                            color = MaterialTheme.colorScheme.error)
                        if (counts.bitwardenHotp > 0) Text(stringResource(R.string.bitwarden_hotp, counts.bitwardenHotp),
                            color = MaterialTheme.colorScheme.error)
                    } else Text(stringResource(R.string.export_check_failed), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = { TextButton({
            plaintextWarning = false
            launchPicker { if (exportFormat == PlainFormat.LINKS) text.launch(exportFormat.filename) else plain.launch(exportFormat.filename) }
        }, enabled = !aegis || (!checking && report != null)) { Text(stringResource(R.string.export_plaintext)) } },
        dismissButton = { TextButton({ plaintextWarning = false }) { Text(stringResource(R.string.cancel_account_action)) } })
    }
    state.passwordFormat?.let { format -> PasswordDialog(stringResource(R.string.backup_password_for, format), false, viewModel::reset,
        state.busy, state.message, viewModel::decrypt) }
    ImportPreviewDialog(state, viewModel::reset, viewModel::confirm, onImported)
    qr.qrBatches?.let { ExportDialog(it, qr.currentBatchIndex, qrViewModel::nextBatch, qrViewModel::previousBatch, qrViewModel::dismiss) }
}

@Composable
private fun PasteOtpDialog(onDismiss: () -> Unit, onSubmit: (String) -> Unit) {
    // Never persist pasted setup links in Android saved instance state.
    var uri by remember { mutableStateOf("") }
    val trimmed = uri.trim()
    val tooLong = trimmed.length > 16_384
    AlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(R.string.paste_setup_link)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(uri, { uri = it }, label = { Text(stringResource(R.string.otp_link_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = PasswordVisualTransformation(), singleLine = true, isError = tooLong)
                if (tooLong) Text(stringResource(R.string.setup_link_too_long), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = { TextButton({ onSubmit(trimmed) }, enabled = trimmed.isNotEmpty() && !tooLong) {
            Text(stringResource(R.string.review_account))
        } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel_account_action)) } })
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
    val finish = onImported?.takeIf { preview.completed && preview.rows.any { it.status == ImportStatus.IMPORTED } }
    AlertDialog(onDismissRequest = { if (!state.busy) (finish ?: cancel).invoke() },
        title = { Text(if (preview.completed) stringResource(R.string.import_results) else stringResource(R.string.review_format, preview.format)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val counts = remember(preview) { preview.rows.groupingBy { it.status }.eachCount() }
                LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 360.dp)) {
                    item { Text(counts.entries.joinToString(" · ") { "${it.value} ${it.key.label.lowercase()}" }) }
                    items(preview.rows) { item ->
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
                TextButton(confirm, enabled = !state.busy) { Text(stringResource(R.string.import_accounts)) }
            } else if (finish != null) {
                TextButton(finish, enabled = !state.busy) { Text(stringResource(R.string.go_home)) }
            }
        },
        dismissButton = { if (finish == null) TextButton(cancel, enabled = !state.busy) { Text(stringResource(R.string.close_account_action)) } })
}

@Composable
internal fun PasswordDialog(title: String, confirmPassword: Boolean, cancel: () -> Unit,
                            busy: Boolean = false, error: String? = null, submit: (String) -> Unit) {
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = { if (!busy) cancel() }, title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (confirmPassword) Text(stringResource(R.string.password_requirements))
                OutlinedTextField(password, { password = it }, label = { Text(stringResource(R.string.password_label)) }, isError = password.length > 256,
                    singleLine = true, visualTransformation = PasswordVisualTransformation(), enabled = !busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                if (confirmPassword) OutlinedTextField(repeat, { repeat = it },
                    label = { Text(stringResource(R.string.password_confirmation)) }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                if (password.length > 256 || repeat.length > 256) Text(stringResource(R.string.password_max), color = MaterialTheme.colorScheme.error)
                else if (confirmPassword && repeat.isNotEmpty() && password != repeat) Text(stringResource(R.string.password_mismatch), color = MaterialTheme.colorScheme.error)
                if (busy) LinearProgressIndicator()
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton({ val value = password; password = ""; repeat = ""; submit(value) },
                enabled = !busy && password.length <= 256 && if (confirmPassword) password.isNotBlank() && password.length >= 8 && password == repeat else password.isNotEmpty()) {
                Text(stringResource(R.string.continue_action))
            }
        }, dismissButton = { TextButton(cancel, enabled = !busy) { Text(stringResource(R.string.cancel_account_action)) } })
}
