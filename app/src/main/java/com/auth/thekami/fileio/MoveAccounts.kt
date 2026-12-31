package com.auth.thekami.fileio

import android.app.Activity
import android.app.KeyguardManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.auth.thekami.R
import com.auth.thekami.lock.BiometricAuthenticator
import com.auth.thekami.settings.LockMethod
import com.auth.thekami.ui.components.*
import com.auth.thekami.ui.otplist.accountLabel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import tech.thekami.kamiauth.storage.domain.model.OtpAccount

internal enum class TransferAction { BACKUP, MOVE, QR, STANDARD }

@Composable
internal fun TransferUnlock(vm: FileExportImportViewModel, cancel: () -> Unit, proceed: () -> Unit) {
    val settings by vm.settings.settings.collectAsStateWithLifecycle(null)
    val method = settings?.lockMethod ?: return
    val activity = LocalContext.current as? FragmentActivity
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val credential = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) proceed() else cancel()
    }
    if (method == LockMethod.PIN) {
        com.auth.thekami.ui.lock.PinDialog(cancel) {
            com.auth.thekami.ui.lock.PinGate(requireNotNull(settings), cancel, verified = proceed)
        }
    } else if (method == LockMethod.PASSWORD) {
        val failed = stringResource(R.string.transfer_unlock_failed)
        PasswordDialog(stringResource(R.string.confirm_app_password), false, cancel, busy, error) { value ->
            busy = true
            scope.launch {
                try { if (vm.verifyAppPassword(value)) proceed() else error = failed }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { error = failed }
                finally { busy = false }
            }
        }
    } else LaunchedEffect(method) {
        when {
            method == LockMethod.NONE -> proceed()
            activity == null -> cancel()
            method == LockMethod.DEVICE && Build.VERSION.SDK_INT < 30 -> {
                @Suppress("DEPRECATION")
                val intent = activity.getSystemService(KeyguardManager::class.java)
                    ?.createConfirmDeviceCredentialIntent(activity.getString(R.string.backup_export), null)
                if (intent == null) cancel() else try { credential.launch(intent) }
                catch (_: android.content.ActivityNotFoundException) { cancel() }
            }
            else -> BiometricAuthenticator.prompt(activity, method) { success, _ ->
                scope.launch { if (success) proceed() else cancel() }
            }
        }
    }
}

@Composable
internal fun MoveAccounts(vm: FileExportImportViewModel, qrOnly: Boolean, close: () -> Unit,
                          send: (TransferTarget, List<OtpAccount>, String?) -> Unit) {
    var destination by remember { mutableStateOf(if (qrOnly) TransferTarget.OTHER else vm.draft.target) }
    fun select(target: TransferTarget?) {
        vm.draft.choose(target)
        destination = target
    }
    var accounts by remember { mutableStateOf<List<OtpAccount>?>(null) }
    var failure by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    val settings by vm.settings.settings.collectAsStateWithLifecycle(null)
    val failed = stringResource(R.string.export_check_failed)
    LaunchedEffect(vm) {
        try { accounts = vm.exportAccounts() }
        catch (e: CancellationException) { throw e }
        catch (e: ImportFailure) { failure = e.message ?: failed }
        catch (_: Exception) { failure = failed }
    }
    val canReturn = destination != null && !qrOnly
    VaultSheetFrame(destination?.title ?: stringResource(R.string.where_to_move), close,
        onStepBack = if (canReturn) ({ select(null) }) else null) {
        AnimatedContent(destination, modifier = Modifier.fillMaxWidth().weight(1f, fill = false), label = "Transfer destination") { target ->
            val rows = accounts
            when {
                failure != null -> Text(failure.orEmpty(), Modifier.padding(PageGutter), color = MaterialTheme.colorScheme.error)
                target == null -> Column(Modifier.padding(horizontal = PageGutter)) {
                    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                        shape = MaterialTheme.shapes.extraLarge, placeholder = { Text(stringResource(R.string.find_authenticator)) },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) })
                    val matches = TransferTarget.entries.filter { it.title.contains(query.trim(), ignoreCase = true) }
                    LazyColumn(contentPadding = PaddingValues(vertical = PageGutter)) {
                        if (matches.isEmpty()) item { Text(stringResource(R.string.no_authenticator_match)) }
                        items(matches, key = { it.name }) { app ->
                            PreferenceLink(app.title, stringResource(when {
                                app.qr -> R.string.standard_qr
                                app.protectedFile -> R.string.protected_transfer
                                else -> R.string.unprotected_transfer
                            }), icon = { Icon(painterResource(when {
                                app.qr -> R.drawable.ic_quick_scan
                                app.protectedFile -> R.drawable.ic_lock_keyhole
                                else -> R.drawable.ic_send_line
                            }), null) }) { select(app) }
                        }
                    }
                }
                rows == null -> LinearProgressIndicator(Modifier.padding(PageGutter))
                else -> TransferSelection(target, rows, settings?.showUsername == true, vm,
                    if (qrOnly) null else ({ select(null) }), send)
            }
        }
    }
}

@Composable
private fun TransferSelection(target: TransferTarget, rows: List<OtpAccount>, showNames: Boolean, vm: FileExportImportViewModel,
                              change: (() -> Unit)?, send: (TransferTarget, List<OtpAccount>, String?) -> Unit) {
    val problems = remember(target, rows) { rows.associate { it.id to target.limitation(it.otpAuthUri) } }
    val compatible = remember(problems) { problems.filterValues { it == null }.keys }
    var selected by remember(target, compatible) { mutableStateOf(vm.draft.selected(compatible)) }
    LaunchedEffect(target, compatible) {
        if (vm.draft.target == target || target == TransferTarget.OTHER && change == null) vm.draft.save(selected)
    }
    fun updateSelection(ids: Set<String>) { selected = ids; vm.draft.save(ids) }
    var warning by remember { mutableStateOf(false) }
    var protect by remember { mutableStateOf(false) }
    val feedback = LocalTouch.current
    fun submit(password: String?) = send(target, rows.filter { it.id in selected }, password)
    Column(Modifier.padding(horizontal = PageGutter), verticalArrangement = Arrangement.spacedBy(SectionSpacing)) {
        LazyColumn(Modifier.weight(1f, fill = false)) {
            item {
                if (change != null) TextButton(change) { Text(stringResource(R.string.change_destination)) }
                Text(stringResource(R.string.transfer_supported, compatible.size, rows.size), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(when {
                    target.qr -> R.string.standard_qr_help
                    target.protectedFile -> R.string.protected_transfer_help
                    else -> R.string.export_warning
                }), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (compatible.size < rows.size) Text(stringResource(R.string.transfer_excluded, rows.size - compatible.size),
                    color = MaterialTheme.colorScheme.error)
                val large = compatible.size > MaxImportEntries
                if (large) Text(stringResource(R.string.transfer_limit), style = MaterialTheme.typography.bodyMedium)
                TextButton({ updateSelection(if (large || selected == compatible) emptySet() else compatible) },
                    enabled = if (large) selected.isNotEmpty() else compatible.isNotEmpty()) {
                    Text(stringResource(if (large || selected == compatible) R.string.transfer_clear else R.string.transfer_all))
                }
            }
            items(rows, key = { it.id }) { row ->
                val problem = problems[row.id]
                val checked = row.id in selected
                val enabled = problem == null && (checked || selected.size < MaxImportEntries)
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(checked, enabled = enabled,
                    role = Role.Checkbox) { value ->
                    if (value && selected.size >= MaxImportEntries) return@toggleable
                    feedback.tick()
                    updateSelection(if (value) selected + row.id else selected - row.id)
                }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked, null, enabled = enabled)
                    Column(Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp)) {
                        val otp = row.otpAuthUri
                        Text(accountLabel(otp.issuer, otp.accountName, showNames, stringResource(R.string.hidden_account_label, row.id.take(6))))
                        if (showNames && !otp.issuer.isNullOrBlank()) Text(otp.accountName, style = MaterialTheme.typography.bodySmall)
                        else if (!showNames && !otp.issuer.isNullOrBlank()) Text(stringResource(R.string.hidden_account_label, row.id.take(6)),
                            style = MaterialTheme.typography.bodySmall)
                        if (problem != null) Text(problem, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        AnimatedVisibility(selected.size == MaxImportEntries && compatible.size > MaxImportEntries) { Text(stringResource(R.string.transfer_limit)) }
        Button({ if (target.protectedFile) protect = true else if (target.qr) submit(null) else warning = true },
            Modifier.fillMaxWidth().padding(bottom = PageGutter).heightIn(min = 52.dp), enabled = selected.size in 1..MaxImportEntries) {
            Text(stringResource(if (target.qr) R.string.show_codes_count else R.string.transfer_count, selected.size))
        }
    }
    if (protect) PasswordDialog(stringResource(R.string.protect_backup), true, { protect = false }) { submit(it) }
    if (warning) AlertDialog(onDismissRequest = { warning = false }, title = { Text(stringResource(R.string.export_question)) },
        text = { Text(stringResource(R.string.export_warning)) },
        confirmButton = { TextButton({ submit(null) }) { Text(stringResource(R.string.export_plaintext)) } },
        dismissButton = { TextButton({ warning = false }) { Text(stringResource(R.string.cancel_account_action)) } })
}

@Composable
internal fun TransferComplete(target: TransferTarget, close: () -> Unit) {
    VaultSheet(stringResource(R.string.transfer_saved), close) {
        Text(stringResource(when (target) {
            TransferTarget.AEGIS -> R.string.next_aegis
            TransferTarget.ENTE -> R.string.next_ente
            TransferTarget.ANDOTP -> R.string.next_andotp
            else -> R.string.next_import_aegis
        }, target.title))
        Text(stringResource(if (target.protectedFile) R.string.check_protected else R.string.check_plain),
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(close, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.done_action)) }
    }
}
