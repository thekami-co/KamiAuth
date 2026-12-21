package com.auth.thekami.ui.addaccount

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.animation.AnimatedVisibility
import com.auth.thekami.ui.components.SectionHeading
import com.auth.thekami.ui.components.PageGutter
import com.auth.thekami.ui.components.PageWidth
import tech.thekami.kamiauth.otp.Base32
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.auth.thekami.fileio.FileExportImportViewModel
import com.auth.thekami.fileio.ImportPreviewDialog
import com.auth.thekami.fileio.TransferFeedback
import androidx.compose.ui.text.input.PasswordVisualTransformation
import kotlinx.coroutines.launch
import tech.thekami.kamiauth.otp.OtpAlgorithm
import tech.thekami.kamiauth.otp.OtpType
import tech.thekami.kamiauth.otp.OtpAuthUri

private const val TAB_SCAN = 0
private const val TAB_MANUAL = 1

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAccountScreen(
    onAccountAdded: () -> Unit,
    onNavigateUp: () -> Unit,
    onImported: (() -> Unit)? = null,
    manual: Boolean = false,
    viewModel: AddAccountViewModel = hiltViewModel(),
    transfer: FileExportImportViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by remember { mutableIntStateOf(if (manual) TAB_MANUAL else TAB_SCAN) }
    val transferState by transfer.state.collectAsStateWithLifecycle()
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraActive by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted; cameraActive = granted }

    LaunchedEffect(uiState.accountAdded) {
        if (uiState.accountAdded) onAccountAdded()
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add Account") },
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.widthIn(max = PageWidth).fillMaxWidth()) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == TAB_SCAN,
                    onClick = { selectedTab = TAB_SCAN },
                    text = { Text("Scan QR") }
                )
                Tab(
                    selected = selectedTab == TAB_MANUAL,
                    onClick = { selectedTab = TAB_MANUAL },
                    text = { Text("Manual Entry") }
                )
            }

            when (selectedTab) {
                TAB_SCAN -> Column {
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        TransferFeedback(transferState)
                        if (transferState.progress != null) OutlinedButton(transfer::reset) { Text("Reset transfer") }
                    }
                    ScanTabContent(
                    hasCameraPermission = hasCameraPermission,
                    cameraActive = cameraActive,
                    onRequestCamera = {
                        hasCameraPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                        if (hasCameraPermission) cameraActive = true else permissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    onQrCodeDetected = transfer::scan,
                    enabled = transferState.preview == null,
                    onImageError = { coroutineScopeForScanError(snackbarHostState) }
                    )
                }
                else -> ManualEntryTabContent(onSubmit = viewModel::addManualAccount, busy = uiState.busy)
            }
        }
    }
    }
    ImportPreviewDialog(transferState, {
        cameraActive = false
        transfer.reset()
    }, transfer::confirm, onImported)
}

private suspend fun coroutineScopeForScanError(host: SnackbarHostState) { host.showSnackbar("No readable QR code in this image") }

@Composable
private fun ScanTabContent(
    hasCameraPermission: Boolean,
    cameraActive: Boolean,
    onRequestCamera: () -> Unit,
    onQrCodeDetected: (String) -> Unit,
    enabled: Boolean,
    onImageError: suspend () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val decoded = GalleryQrDecoder.decode(context, uri)
                if (decoded != null) {
                    onQrCodeDetected(decoded)
                } else onImageError()
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
        if (hasCameraPermission && cameraActive) {
            if (enabled) QrScannerView(modifier = Modifier.fillMaxSize(), onQrCodeDetected = onQrCodeDetected)
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(PageGutter),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                SectionHeading("Scan an account", "Point the camera at a setup code or Google transfer QR. For a KamiAuth transfer, hold both devices steady until all frames arrive.")
                if (!hasCameraPermission) Text("Camera access is optional. You can also choose a QR image.")
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = onRequestCamera) {
                    Text(if (hasCameraPermission) "Start camera" else "Enable camera")
                }
            }
        }

        }
        OutlinedButton(
            onClick = { galleryLauncher.launch("image/*") },
            modifier = Modifier.padding(horizontal = PageGutter, vertical = 12.dp).fillMaxWidth()
        ) {
            Text("Choose from Gallery")
        }
    }
}

@Composable
internal fun ManualEntryTabContent(
    initial: OtpAuthUri? = null,
    busy: Boolean = false,
    onSubmit: (
        issuer: String,
        accountName: String,
        secret: String,
        type: OtpType,
        algorithm: OtpAlgorithm,
        digits: Int,
        period: Long,
        counter: Long
    ) -> Unit
) {
    var issuer by remember { mutableStateOf(initial?.issuer.orEmpty()) }
    var accountName by remember { mutableStateOf(initial?.accountName.orEmpty()) }
    var secret by remember { mutableStateOf(initial?.secret.orEmpty()) }
    var type by remember { mutableStateOf(initial?.type ?: OtpType.TOTP) }
    var algorithm by remember { mutableStateOf(initial?.algorithm ?: OtpAlgorithm.SHA1) }
    var digits by remember { mutableIntStateOf(initial?.digits ?: 6) }
    var period by remember { mutableStateOf(initial?.period?.toString() ?: "30") }
    var counter by remember { mutableStateOf(initial?.counter?.toString() ?: "0") }
    val validParameter = if (type == OtpType.TOTP) period.toLongOrNull()?.let { it in 1L..86400L } == true else counter.toLongOrNull() != null
    val validSecret = remember(secret) { Base32.isValidSecret(secret) }
    var advanced by remember { mutableStateOf(initial != null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding().verticalScroll(rememberScrollState())
            .padding(PageGutter)
    ) {
        SectionHeading("Account identity", "Use the service name and the username you sign in with.")
        OutlinedTextField(
            value = issuer,
            onValueChange = { issuer = it.take(512) },
            label = { Text("Issuer (optional)") },
            singleLine = true,
            isError = ':' in issuer,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = accountName,
            onValueChange = { accountName = it.take(512) },
            label = { Text("Account name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = secret,
            onValueChange = { secret = it.take(512) },
            label = { Text("Secret key (Base32)") },
            isError = secret.isNotEmpty() && !validSecret,
            supportingText = { Text(if (secret.isNotEmpty() && !validSecret) "Check the Base32 setup key" else "Use the setup key provided by the service") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(20.dp))
        SectionHeading("Code type", if (type == OtpType.TOTP) "Changes with time" else "Advances when you request the next code")
        Spacer(modifier = Modifier.height(8.dp))
        Row {
            FilterChip(
                selected = type == OtpType.TOTP,
                onClick = { type = OtpType.TOTP },
                label = { Text("TOTP") }
            )
            Spacer(modifier = Modifier.padding(start = 8.dp))
            FilterChip(
                selected = type == OtpType.HOTP,
                onClick = { type = OtpType.HOTP },
                label = { Text("HOTP") }
            )
        }

        Spacer(modifier = Modifier.height(20.dp))
        OutlinedButton({ advanced = !advanced }, Modifier.fillMaxWidth()) {
            Text(if (advanced) "Hide algorithm and digits" else "$algorithm · $digits digits · Change")
        }
        AnimatedVisibility(advanced) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AlgorithmDropdown(selected = algorithm, onSelect = { algorithm = it })
                DigitsDropdown(selected = digits, onSelect = { digits = it })
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        if (type == OtpType.TOTP) {
            OutlinedTextField(
                value = period,
                onValueChange = { period = it.filter(Char::isDigit) },
                label = { Text("Period (seconds)") },
                isError = !validParameter,
                supportingText = { Text("1 to 86400 seconds") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            OutlinedTextField(
                value = counter,
                onValueChange = { counter = it.filter(Char::isDigit) },
                label = { Text("Initial counter") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = {
                onSubmit(
                    issuer,
                    accountName,
                    secret,
                    type,
                    algorithm,
                    digits,
                    period.toLongOrNull() ?: 30L,
                    counter.toLongOrNull() ?: 0L
                )
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy && accountName.isNotBlank() && ':' !in issuer && (issuer.isNotBlank() || ':' !in accountName) && validSecret && validParameter
        ) {
            Text(if (busy) "Saving…" else if (initial == null) "Add Account" else "Save changes")
        }
    }
}

@Composable
private fun AlgorithmDropdown(selected: OtpAlgorithm, onSelect: (OtpAlgorithm) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = selected.name,
            onValueChange = {},
            readOnly = true,
            label = { Text("Algorithm") },
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable { expanded = true }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            OtpAlgorithm.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.name) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun DigitsDropdown(selected: Int, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val options = (6..10).toList()
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = selected.toString(),
            onValueChange = {},
            readOnly = true,
            label = { Text("Digits") },
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable { expanded = true }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.toString()) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    }
                )
            }
        }
    }
}
