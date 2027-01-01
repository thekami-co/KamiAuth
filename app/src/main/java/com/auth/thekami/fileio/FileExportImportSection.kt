package com.auth.thekami.fileio

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import kotlinx.coroutines.launch
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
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

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun BackupScreen(onBack: () -> Unit, onImported: (() -> Unit)? = null, lastBackup: Long = 0L,
                 onDuplicates: (() -> Unit)? = null, onTrash: (() -> Unit)? = null, onQrImport: (() -> Unit)? = null,
                 target: String? = null, recovery: Boolean = false, openImmediately: Boolean = false,
                 viewModel: FileExportImportViewModel = hiltViewModel(),
                 qrViewModel: ExportViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val qr by qrViewModel.uiState.collectAsStateWithLifecycle()
    var action by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<TransferAction?>(null) }
    var authorized by remember { mutableStateOf(false) }
    var pasteUri by remember { mutableStateOf(false) }
    var qrOptions by remember { mutableStateOf(false) }
    fun start(next: TransferAction) {
        if (next != TransferAction.MOVE) viewModel.draft.clear()
        authorized = false
        action = next
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { viewModel.open(it) } }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json"), viewModel::finishBackupPicker)
    val transfer = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*"), viewModel::finishTransfer)
    val filename by viewModel.filename.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val ready = !state.busy && state.backupFile == null && state.confirmParts == 0 && !qr.isLoading && filename == null
    val safeBack = { if (ready) onBack() }
    BackHandler(!ready) { }
    fun launchPicker(action: () -> Unit) {
        try { action() }
        catch (_: android.content.ActivityNotFoundException) { viewModel.pickerUnavailable() }
        catch (_: SecurityException) { viewModel.pickerUnavailable() }
    }
    LaunchedEffect(filename, state.busy, lifecycle) {
        val name = filename ?: return@LaunchedEffect
        if (!state.busy) lifecycle.withResumed {
            viewModel.transferPickerLaunched()
            try { transfer.launch(name) }
            catch (_: android.content.ActivityNotFoundException) { viewModel.finishTransfer(null); viewModel.pickerUnavailable() }
            catch (_: SecurityException) { viewModel.finishTransfer(null); viewModel.pickerUnavailable() }
        }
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
    var initialPicker by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(openImmediately) }
    LaunchedEffect(lifecycle) {
        if (initialPicker) lifecycle.withResumed { initialPicker = false; chooseFile() }
    }
    val feedbackAnchor = remember { BringIntoViewRequester() }
    LaunchedEffect(state.message, qr.errorMessage, state.busy) {
        if (!state.busy && (state.message != null || qr.errorMessage != null)) {
            withFrameNanos { }
            feedbackAnchor.bringIntoView()
        }
    }
    val title = when {
        setup -> R.string.setup_import
        recovery -> R.string.recovery_title
        else -> R.string.title_data_backup
    }
    VaultPage(stringResource(title), safeBack) {
        if (recovery) Text(stringResource(R.string.welcome_backup_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.bringIntoViewRequester(feedbackAnchor).semantics { liveRegion = LiveRegionMode.Polite }) {
            TransferFeedback(state)
            qr.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
        }
        if (state.progress != null) OutlinedButton(viewModel::reset, enabled = ready) {
            Text(stringResource(R.string.reset_qr_transfer))
        }
        if (qr.isLoading) LoadingHint(R.string.loading_qr)

        if (!setup) PreferenceGroup(stringResource(R.string.backup_title)) {
            PreferenceAnchor("create", target) {
                PreferenceLink(stringResource(R.string.backup_create), backupStatus, ready,
                    icon = { Icon(painterResource(R.drawable.ic_lock_keyhole), null) }) { start(TransferAction.BACKUP) }
            }
        }
        PreferenceGroup(stringResource(R.string.transfer_group)) {
            PreferenceAnchor(if (target == "restore") "restore" else "import", target) {
                PreferenceLink(stringResource(R.string.backup_import), stringResource(R.string.import_hint), ready,
                    icon = { Icon(painterResource(R.drawable.ic_nav_storage), null) }, onOpen = ::chooseFile)
            }
            if (!setup) {
                PreferenceDivider()
                PreferenceAnchor("export", target) {
                    PreferenceLink(stringResource(R.string.backup_export), stringResource(R.string.export_hint), ready,
                        icon = { Icon(painterResource(R.drawable.ic_send_line), null) }) { start(TransferAction.MOVE) }
                }
            }
            if (!setup || onQrImport != null) {
                PreferenceDivider()
                PreferenceLink(stringResource(if (setup) R.string.scan_qr else R.string.qr_transfer),
                    stringResource(if (setup) R.string.qr_sources else R.string.qr_transfer_hint), ready,
                    icon = { Icon(painterResource(R.drawable.ic_quick_scan), null) }) {
                    if (setup) onQrImport?.invoke() else qrOptions = true
                }
            }
            PreferenceDivider()
            PreferenceLink(stringResource(R.string.enter_link), stringResource(R.string.review_link), ready,
                icon = { Icon(painterResource(R.drawable.ic_manual_keys), null) }) { pasteUri = true }
        }
        if (onDuplicates != null || onTrash != null) PreferenceGroup(stringResource(R.string.manage_group)) {
            if (onDuplicates != null) PreferenceLink(stringResource(R.string.backup_duplicates), stringResource(R.string.duplicates_summary), ready, onOpen = onDuplicates)
            if (onDuplicates != null && onTrash != null) PreferenceDivider()
            if (onTrash != null) PreferenceLink(stringResource(R.string.backup_trash), stringResource(R.string.trash_summary), ready, onOpen = onTrash)
        }
    }
    if (qrOptions) VaultSheet(stringResource(R.string.qr_transfer), { qrOptions = false }) {
        if (onQrImport != null) PreferenceLink(stringResource(R.string.scan_qr), stringResource(R.string.qr_sources)) {
            qrOptions = false; onQrImport()
        }
        PreferenceLink(stringResource(R.string.send_kami), stringResource(R.string.send_kami_hint)) {
            qrOptions = false; start(TransferAction.QR)
        }
        PreferenceLink(stringResource(R.string.send_other), stringResource(R.string.standard_qr_help)) {
            qrOptions = false; start(TransferAction.STANDARD)
        }
    }
    if (pasteUri) PasteOtpDialog(onDismiss = { pasteUri = false }, onSubmit = {
        pasteUri = false
        viewModel.scan(it)
    })
    if (state.unknownBinary) AlertDialog(onDismissRequest = viewModel::reset,
        title = { Text(stringResource(R.string.unknown_backup)) },
        text = { Text(stringResource(R.string.unknown_backup_hint)) },
        confirmButton = { TextButton(viewModel::confirmAndOtp, enabled = !state.busy) { Text(stringResource(R.string.encrypted_andotp)) } },
        dismissButton = { TextButton(viewModel::reset) { Text(stringResource(R.string.cancel_account_action)) } })
    val close = { action = null; authorized = false; viewModel.draft.clear() }
    action?.let { next ->
        if (!authorized) com.auth.thekami.ui.lock.ConfirmIdentity(close) { authorized = true }
        else when (next) {
            TransferAction.BACKUP -> PasswordDialog(stringResource(R.string.protect_backup), true, close,
                hint = stringResource(R.string.backup_security)) { password ->
                close(); viewModel.prepareBackup(password)
            }
            TransferAction.QR -> VaultSheet(stringResource(R.string.send_kami), close) {
                Text(stringResource(R.string.transfer_warning))
                Button({ close(); qrViewModel.generateExportQr() }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.continue_action)) }
            }
            else -> MoveAccounts(viewModel, next == TransferAction.STANDARD, close) { target, accounts, password ->
                if (target.qr) {
                    close()
                    qrViewModel.generateExportQr(accounts)
                } else {
                    // Keep the selection through cancellation or process death in the system picker.
                    action = null
                    authorized = false
                    viewModel.prepareTransfer(target, accounts, password)
                }
            }
        }
    }
    state.savedFor?.let { TransferComplete(TransferTarget.valueOf(it), viewModel::reset) }
    state.passwordFormat?.let { format -> PasswordDialog(stringResource(R.string.backup_password_for, format), false, viewModel::reset,
        state.busy, state.message, submit = viewModel::decrypt) }
    ImportPreviewDialog(state, viewModel::reset, viewModel::confirm, onImported, viewModel)
    qr.qrBatches?.let { ExportDialog(it, qr.currentBatchIndex, qrViewModel::nextBatch, qrViewModel::previousBatch, qrViewModel::dismiss, qr.standard) }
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
    if (state.busy && state.passwordFormat == null) LoadingHint(R.string.loading_transfer)
    state.progress?.let { Text(it) }
    state.message?.let { Text(it, color = if (state.error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) }
}

@Composable
internal fun ImportPreviewDialog(state: TransferState, cancel: () -> Unit, confirm: () -> Unit,
                                 onImported: (() -> Unit)? = null, vm: FileExportImportViewModel) {
    val preview = state.preview ?: return
    val config by vm.settings.settings.collectAsStateWithLifecycle(null)
    val finish = onImported?.takeIf { preview.completed && preview.rows.any { it.status == ImportStatus.IMPORTED } }
    val counts = remember(preview) { preview.rows.groupingBy { it.status }.eachCount() }
    val pending = counts[ImportStatus.READY] ?: 0
    val unresolved = preview.rows.indexOfFirst { it.status == ImportStatus.REVIEW }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val canSave = !preview.completed && pending > 0
    val dismiss = finish ?: cancel
    VaultSheetFrame(if (preview.completed) stringResource(R.string.import_results) else stringResource(R.string.review_total, preview.rows.size),
        { if (!state.busy) dismiss() }, allowDismiss = !state.busy) {
        LazyColumn(Modifier.weight(1f, fill = false), state = list, contentPadding = PaddingValues(horizontal = PageGutter)) {
            item {
                Text(preview.format, style = MaterialTheme.typography.titleMedium)
                counts.forEach { (status, count) ->
                    val color = when (status) {
                        ImportStatus.READY, ImportStatus.IMPORTED -> MaterialTheme.colorScheme.primary
                        ImportStatus.DUPLICATE -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> MaterialTheme.colorScheme.error
                    }
                    Text("$count · ${status.label}", color = color, modifier = Modifier.padding(vertical = 3.dp))
                }
                HorizontalDivider(Modifier.padding(vertical = SectionSpacing))
            }
            itemsIndexed(preview.rows) { index, item ->
                Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    val label = if (config?.showUsername == true) item.row.label ?: item.row.source
                        else listOfNotNull(item.row.account?.issuer, item.row.source).joinToString(" · ")
                    Text(label, style = MaterialTheme.typography.bodyLarge)
                    if (!preview.completed && (item.choiceGroup != null || item.mergeId != null)) {
                        val details = item.row.details
                        Text(stringResource(R.string.review_source_details, item.row.source, details.notes.length, details.tags.size),
                            style = MaterialTheme.typography.bodySmall)
                    }
                    Text(listOfNotNull(item.status.label, item.detail).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!preview.completed && item.choiceGroup != null) {
                        val chosen = item.status == ImportStatus.READY
                        if (!chosen) TextButton({ vm.chooseRow(index, true) }, enabled = !state.busy) {
                            Text(stringResource(R.string.review_use_entry))
                        }
                        if (item.status != ImportStatus.SKIPPED) TextButton({ vm.chooseRow(index, false) }, enabled = !state.busy) {
                            Text(stringResource(R.string.review_skip))
                        }
                    }
                    if (!preview.completed && item.mergeId != null) {
                        val merge = item.status == ImportStatus.READY
                        TextButton({ vm.chooseRow(index, !merge) }, enabled = !state.busy) {
                            Text(stringResource(if (merge) R.string.keep_existing else R.string.merge_details))
                        }
                    }
                }
            }
        }
        Column(Modifier.padding(PageGutter)) {
            TransferFeedback(state)
            Button({
                if (!preview.completed && unresolved >= 0) scope.launch { list.scrollToItem(unresolved + 1) }
                else if (canSave) confirm() else dismiss()
            }, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = !state.busy) {
                Text(when {
                    !preview.completed && unresolved >= 0 -> stringResource(R.string.review_next)
                    canSave -> stringResource(R.string.review_import_count, pending)
                    finish != null -> stringResource(R.string.go_home)
                    else -> stringResource(R.string.done_action)
                })
            }
        }
    }
}

@Composable
internal fun PasswordDialog(title: String, confirmPassword: Boolean, cancel: () -> Unit,
                            busy: Boolean = false, error: String? = null, hint: String? = null, submit: (String) -> Unit) {
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = { if (!busy) cancel() }, title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hint != null) Text(hint)
                if (confirmPassword) Text(stringResource(R.string.password_requirements))
                OutlinedTextField(password, { password = it }, label = { Text(stringResource(R.string.password_label)) }, isError = password.length > 256,
                    singleLine = true, visualTransformation = PasswordVisualTransformation(), enabled = !busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                if (confirmPassword) OutlinedTextField(repeat, { repeat = it },
                    label = { Text(stringResource(R.string.password_confirmation)) }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                if (password.length > 256 || repeat.length > 256) Text(stringResource(R.string.password_max), color = MaterialTheme.colorScheme.error)
                else if (confirmPassword && repeat.isNotEmpty() && password != repeat) Text(stringResource(R.string.password_mismatch), color = MaterialTheme.colorScheme.error)
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton({ val value = password; password = ""; repeat = ""; submit(value) },
                enabled = !busy && password.length <= 256 && if (confirmPassword) password.isNotBlank() && password.length >= 8 && password == repeat else password.isNotEmpty()) {
                if (busy) BusyIcon() else Text(stringResource(R.string.continue_action))
            }
        }, dismissButton = { TextButton(cancel, enabled = !busy) { Text(stringResource(R.string.cancel_account_action)) } })
}
