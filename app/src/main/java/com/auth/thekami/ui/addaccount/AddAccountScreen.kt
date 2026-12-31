package com.auth.thekami.ui.addaccount

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.auth.thekami.R
import com.auth.thekami.icons.LogoDomains
import com.auth.thekami.fileio.FileExportImportViewModel
import com.auth.thekami.fileio.ImportPreviewDialog
import com.auth.thekami.fileio.TransferFeedback
import com.auth.thekami.ui.components.PageGutter
import com.auth.thekami.ui.components.PreferenceChoice
import com.auth.thekami.ui.components.SectionHeading
import com.auth.thekami.ui.components.VaultScaffold
import kotlinx.coroutines.launch
import tech.thekami.kamiauth.otp.OtpAlgorithm
import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.otp.OtpType
import tech.thekami.kamiauth.storage.domain.model.AccountDetails

private const val TAB_SCAN = 0
private const val TAB_MANUAL = 1

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAccountScreen(
    onAccountAdded: () -> Unit,
    onNavigateUp: () -> Unit,
    onImported: (() -> Unit)? = null,
    manual: Boolean = false,
    openGallery: Boolean = false,
    viewModel: AddAccountViewModel = hiltViewModel(),
    transfer: FileExportImportViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by rememberSaveable { mutableIntStateOf(if (manual) TAB_MANUAL else TAB_SCAN) }
    val transferState by transfer.state.collectAsStateWithLifecycle()
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraActive by remember { mutableStateOf(false) }
    var galleryPending by rememberSaveable { mutableStateOf(openGallery) }
    val draft: AccountDraft = androidx.lifecycle.viewmodel.compose.viewModel()
    val feedback = com.auth.thekami.ui.components.LocalTouch.current
    val prefill = draft.prefill
    fun acceptQr(raw: String) {
        val currentTransfer = transfer.state.value
        if (draft.prefill != null || selectedTab != TAB_SCAN || currentTransfer.busy || currentTransfer.preview != null) return
        if (currentTransfer.progress != null) {
            transfer.scan(raw)
            return
        }
        val parsed = if (raw.startsWith("otpauth://", ignoreCase = true))
            tech.thekami.kamiauth.otp.OtpAuthUriParser().parseIncoming(raw) else null
        if (parsed is tech.thekami.kamiauth.otp.OtpResult.Success) {
            cameraActive = false
            draft.prefill = parsed.value
        } else transfer.scan(raw)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted; cameraActive = granted }

    LaunchedEffect(uiState.accountAdded) {
        if (uiState.accountAdded) { feedback.success(); draft.discard(); onAccountAdded() }
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    if (manual || prefill != null || selectedTab == TAB_MANUAL) {
        val close = {
            draft.discard()
            if (manual) onNavigateUp() else selectedTab = TAB_SCAN
        }
        var dirty by remember(prefill) { mutableStateOf(false) }
        val requestExit = rememberFormExit(dirty || prefill != null, uiState.busy, close)
        com.auth.thekami.ui.components.VaultPage(stringResource(R.string.add_account), requestExit,
            snackbar = { SnackbarHost(snackbarHostState) }) {
            key(prefill) {
                ManualEntryTabContent(initial = prefill, busy = uiState.busy,
                    onDirtyChange = { dirty = it }, onSubmit = viewModel::addManualAccount)
            }
        }
        return
    }
    VaultScaffold(stringResource(R.string.add_account), onNavigateUp, snackbar = { SnackbarHost(snackbarHostState) }) {
        Column(modifier = Modifier.fillMaxSize()) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == TAB_SCAN,
                    onClick = { selectedTab = TAB_SCAN },
                    text = { Text(stringResource(R.string.scan_qr)) }
                )
                Tab(
                    selected = selectedTab == TAB_MANUAL,
                    enabled = !transferState.busy && transferState.progress == null,
                    onClick = { cameraActive = false; selectedTab = TAB_MANUAL },
                    text = { Text(stringResource(R.string.enter_manually)) }
                )
            }

            Column {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    TransferFeedback(transferState)
                    if (transferState.progress != null) OutlinedButton(transfer::reset, enabled = !transferState.busy) {
                        Text(stringResource(R.string.reset_qr_transfer))
                    }
                }
                ScanTabContent(
                    hasCameraPermission = hasCameraPermission,
                    cameraActive = cameraActive && transferState.preview == null,
                    onRequestCamera = {
                        hasCameraPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                        if (hasCameraPermission) cameraActive = true else permissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    onQrCodeDetected = ::acceptQr,
                    onMultiple = transfer::scanImage,
                    openGallery = galleryPending,
                    onGalleryOpened = { galleryPending = false },
                    enabled = transferState.preview == null && !transferState.busy,
                    onGalleryStart = { cameraActive = false },
                    onImageError = { snackbarHostState.showSnackbar(context.getString(it)) }
                )
            }
        }
    }
    ImportPreviewDialog(transferState, {
        cameraActive = false
        transfer.reset()
    }, transfer::confirm, onImported, transfer)
}

@Composable
private fun ScanTabContent(
    hasCameraPermission: Boolean,
    cameraActive: Boolean,
    onRequestCamera: () -> Unit,
    onQrCodeDetected: (String) -> Unit,
    onMultiple: (List<String>) -> Unit,
    enabled: Boolean,
    openGallery: Boolean,
    onGalleryOpened: () -> Unit,
    onGalleryStart: () -> Unit,
    onImageError: suspend (Int) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var decoding by remember { mutableStateOf(false) }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                decoding = true
                val decoded = try { GalleryQrDecoder.decode(context, uri) } finally { decoding = false }
                when {
                    decoded.isNullOrEmpty() -> onImageError(R.string.gallery_qr_error)
                    decoded.size == 1 -> onQrCodeDetected(decoded.single())
                    else -> onMultiple(decoded)
                }
            }
        }
    }
    fun chooseImage() {
        onGalleryStart()
        try { galleryLauncher.launch("image/*") }
        catch (_: ActivityNotFoundException) { coroutineScope.launch { onImageError(R.string.no_gallery_app) } }
        catch (_: SecurityException) { coroutineScope.launch { onImageError(R.string.gallery_qr_error) } }
    }
    LaunchedEffect(openGallery) {
        if (openGallery) {
            onGalleryOpened()
            chooseImage()
        }
    }

    Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (decoding) {
                androidx.compose.material3.CircularProgressIndicator(Modifier.align(Alignment.Center))
            } else if (hasCameraPermission && cameraActive) {
                // Keep CameraX bound between frames. Ignore detections while processing the previous one.
                QrScannerView(modifier = Modifier.fillMaxSize(), enabled = enabled, onQrCodeDetected = onQrCodeDetected)
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize().verticalScroll(rememberScrollState())
                        .padding(PageGutter),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    SectionHeading(stringResource(R.string.scan_qr), stringResource(R.string.scan_account_hint))
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = onRequestCamera, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text(stringResource(if (hasCameraPermission) R.string.start_camera else R.string.enable_camera))
                    }
                }
            }
        }
        OutlinedButton(
            onClick = ::chooseImage, enabled = enabled && !decoding,
            modifier = Modifier.padding(horizontal = PageGutter, vertical = 12.dp).fillMaxWidth().heightIn(min = 52.dp)
        ) {
            Text(stringResource(R.string.choose_gallery))
        }
    }
}

/** Both system Back and the toolbar use the same exit decision. Never save draft keys in a Bundle. */
@Composable
internal fun rememberFormExit(dirty: Boolean, busy: Boolean, close: () -> Unit): () -> Unit {
    var confirm by remember { mutableStateOf(false) }
    val request: () -> Unit = {
        if (!busy) {
            if (dirty) confirm = true else close()
        }
    }
    BackHandler(onBack = request)
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.discard_changes)) },
        confirmButton = { TextButton({ confirm = false; close() }, enabled = !busy) {
            Text(stringResource(R.string.discard_action), color = MaterialTheme.colorScheme.error)
        } },
        dismissButton = { TextButton({ confirm = false }) { Text(stringResource(R.string.keep_editing)) } },
    )
    return request
}

@Composable
internal fun ManualEntryTabContent(
    initial: OtpAuthUri? = null,
    busy: Boolean = false,
    onDirtyChange: (Boolean) -> Unit,
    editing: Boolean = false,
    details: AccountDetails = AccountDetails(),
    accountControls: (@Composable (Boolean) -> Unit)? = null,
    onSubmit: (
        issuer: String,
        accountName: String,
        secret: String,
        type: OtpType,
        algorithm: OtpAlgorithm,
        digits: Int,
        period: Long,
        counter: Long,
        details: AccountDetails
    ) -> Unit
) {
    val draft: AccountDraft = androidx.lifecycle.viewmodel.compose.viewModel()
    val fields = remember(draft) { draft.fields ?: AccountDraft.Fields(initial, details).also { draft.fields = it } }
    val issuer = fields.issuer
    val accountName = fields.accountName
    val secret = fields.secret
    val type = fields.type
    val algorithm = fields.algorithm
    val digits = fields.digits
    val period = fields.period
    val savedCounter = initial?.counter?.toString() ?: "0"
    val counter = fields.counterDraft ?: savedCounter
    val issuerOptional = initial != null && initial.issuer.isNullOrBlank()
    val advanced = fields.advanced
    var reveal by remember { mutableStateOf(false) }
    var verifyKey by remember { mutableStateOf(false) }
    if (editing) {
        androidx.lifecycle.compose.LifecycleStartEffect(Unit) {
            onStopOrDispose { reveal = false }
        }
        if (verifyKey) com.auth.thekami.ui.lock.ConfirmIdentity({ verifyKey = false }) {
            verifyKey = false
            reveal = true
        }
    }
    val notes = fields.notes
    val tags = fields.tags

    val originalTags = remember(details.tags) { details.tags.joinToString(", ") }
    val dirty = issuer != initial?.issuer.orEmpty() || accountName != initial?.accountName.orEmpty() ||
        secret != initial?.secret.orEmpty() || type != (initial?.type ?: OtpType.TOTP) ||
        algorithm != (initial?.algorithm ?: OtpAlgorithm.SHA1) || digits != (initial?.digits ?: 6) ||
        period != (initial?.period ?: 30L).toString() || counter != savedCounter ||
        notes != details.notes || tags != originalTags || fields.logoDomain != details.logoDomain
    SideEffect { onDirtyChange(dirty) }

    val serviceError = when {
        !issuerOptional && issuer.isBlank() -> R.string.service_required
        issuer.length > 512 -> R.string.account_label_limit
        ':' in issuer || issuer.any(Char::isISOControl) -> R.string.invalid_service
        else -> null
    }
    val nameError = when {
        issuerOptional && issuer.isBlank() && accountName.isBlank() -> R.string.account_required
        accountName.length > 512 -> R.string.account_label_limit
        accountName.any(Char::isISOControl) -> R.string.invalid_account
        issuer.isBlank() && ':' in accountName -> R.string.account_colon
        else -> null
    }
    val keyError = remember(secret) { AccountInput.keyError(secret) }
    val noteError = if (notes.length > 2048) R.string.notes_limit else null
    val parsedTags = remember(tags) { AccountInput.parseTags(tags) }
    val tagError = if (parsedTags == null) R.string.tags_limit else null
    val timed = type == OtpType.TOTP
    val parameter = AccountInput.parameter(if (timed) period else counter, timed)
    val parameterError = if (parameter != null) null else if (timed) R.string.invalid_period else R.string.invalid_counter
    val domain = remember(fields.logoDomain) {
        if (fields.logoDomain.isBlank()) "" else LogoDomains.normalize(fields.logoDomain)
    }
    val domainError = if (domain == null) R.string.invalid_logo_domain else null
    val moreError = domainError ?: noteError ?: tagError ?: parameterError
    val firstError = serviceError ?: nameError ?: keyError ?: moreError
    var attempted by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FormField(issuer, { fields.issuer = it }, if (issuerOptional) R.string.service_optional else R.string.service,
            serviceError.takeIf { attempted || issuer.isNotEmpty() }, !busy)
        FormField(accountName, { fields.accountName = it }, if (issuerOptional && issuer.isBlank()) R.string.account_required_label else R.string.account_label,
            nameError.takeIf { attempted || accountName.isNotEmpty() }, !busy)
        val shownKeyError = keyError.takeIf { attempted || secret.isNotEmpty() }
        val protected = editing && !reveal
        OutlinedTextField(if (protected) "••••••••" else secret, { if (!protected) fields.secret = it }, Modifier.fillMaxWidth(),
            readOnly = protected, enabled = !busy,
            label = { Text(stringResource(R.string.setup_key)) }, singleLine = true,
            isError = shownKeyError != null, supportingText = fieldError(shownKeyError),
            visualTransformation = if (reveal) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = { TextButton({ if (protected) verifyKey = true else reveal = !reveal }, enabled = !busy) {
                Text(stringResource(if (reveal) R.string.hide_key else R.string.show_key))
            } }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))

        TextButton({ fields.advanced = !advanced }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(if (advanced) R.string.less_options else R.string.more_options))
        }
        AnimatedVisibility(advanced) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FormField(fields.logoDomain, { fields.logoDomain = it }, R.string.logo_domain,
                    domainError.takeIf { attempted }, !busy, KeyboardType.Uri)
                OutlinedTextField(notes, { fields.notes = it }, Modifier.fillMaxWidth(), enabled = !busy,
                    label = { Text(stringResource(R.string.private_notes)) }, minLines = 2, maxLines = 4,
                    isError = noteError != null, supportingText = fieldError(noteError))
                FormField(tags, { fields.tags = it }, R.string.account_tags, tagError, !busy)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OtpType.entries.forEach { option ->
                        FilterChip(selected = type == option, enabled = !busy, onClick = { fields.type = option },
                            label = { Text(option.name) })
                    }
                }
                PreferenceChoice(stringResource(R.string.otp_algorithm), algorithm, OtpAlgorithm.entries,
                    { it.name }, !busy) { fields.algorithm = it }
                PreferenceChoice(stringResource(R.string.otp_digits), digits, (6..10).toList(),
                    { it.toString() }, !busy) { fields.digits = it }
                FormField(if (timed) period else counter, { value ->
                    if (timed) fields.period = value else fields.counterDraft = value.takeUnless { it == savedCounter }
                }, if (timed) R.string.otp_period else R.string.otp_counter, parameterError, !busy, KeyboardType.Number)
            }
        }
        if (!advanced && moreError != null) {
            Text(stringResource(R.string.more_error, stringResource(moreError)), color = MaterialTheme.colorScheme.error)
        }
        if (attempted && firstError != null && (firstError != moreError || advanced)) {
            Text(stringResource(firstError), color = MaterialTheme.colorScheme.error)
        }
        Button(onClick = {
            attempted = true
            if (firstError != null || parameter == null || parsedTags == null || domain == null) {
                if (moreError != null) fields.advanced = true
            } else {
                onSubmit(issuer, accountName.ifBlank { issuer.trim() }, secret, type, algorithm, digits,
                    if (timed) parameter else 30L, if (timed) 0L else parameter,
                    AccountDetails(notes, parsedTags, domain))
            }
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !busy) {
            Text(stringResource(when {
                busy -> R.string.saving_account
                editing -> R.string.save_account
                else -> R.string.add_account
            }))
        }
        if (accountControls != null) {
            val canAdvance = initial != null && type == OtpType.HOTP && initial.type == type &&
                secret == initial.secret && algorithm == initial.algorithm && digits == initial.digits && counter == savedCounter
            accountControls(canAdvance)
        }
    }
}

private fun fieldError(message: Int?): (@Composable () -> Unit)? =
    if (message == null) null else { { Text(stringResource(message)) } }

@Composable
private fun FormField(value: String, change: (String) -> Unit, label: Int, error: Int?, enabled: Boolean,
                      keyboard: KeyboardType = KeyboardType.Text) {
    OutlinedTextField(value, change, Modifier.fillMaxWidth(), enabled = enabled, singleLine = true,
        label = { Text(stringResource(label)) }, isError = error != null, supportingText = fieldError(error),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard))
}
