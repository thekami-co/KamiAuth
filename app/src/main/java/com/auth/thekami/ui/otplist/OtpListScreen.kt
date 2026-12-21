package com.auth.thekami.ui.otplist

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.auth.thekami.R
import com.auth.thekami.settings.*
import com.auth.thekami.ui.components.PageGutter
import com.auth.thekami.ui.components.SectionHeading
import com.auth.thekami.ui.components.VaultSheet
import com.auth.thekami.ui.components.ActionRow
import tech.thekami.kamiauth.storage.domain.model.OtpAccount
import kotlinx.coroutines.launch

private val TwoColumnWidth = 680.dp
private val VaultMaximumWidth = 1040.dp

@Composable
internal fun OtpListScreen(settings: AppSettings, onSettings: () -> Unit, onAppearance: () -> Unit,
                  onManual: () -> Unit, onScan: () -> Unit, onGallery: () -> Unit,
                  onDetails: (String, AccountAction) -> Unit, onBackup: () -> Unit,
                  reminder: Boolean, onSecurity: () -> Unit, onSupport: () -> Unit, onAbout: () -> Unit,
                  viewModel: OtpListViewModel = hiltViewModel()) {
    val vault by viewModel.vault.collectAsStateWithLifecycle()
    val accounts by viewModel.displayed.collectAsStateWithLifecycle()
    val issuerCounts = remember(vault.accounts) { vault.accounts.groupingBy { it.otpAuthUri.issuer?.lowercase(java.util.Locale.ROOT) }.eachCount() }
    val query by viewModel.query.collectAsStateWithLifecycle()
    var search by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val closeSearch = {
        keyboard?.hide()
        viewModel.query.value = ""
        search = false
    }
    BackHandler(menu || search) { if (menu) menu = false else closeSearch() }
    ModalNavigationDrawer(drawerState = drawer, gesturesEnabled = !search && !menu, drawerContent = {
        VaultDrawer(drawer, { action -> scope.launch { drawer.close(); action() } }, onSettings, onBackup,
            onSecurity, onAppearance, onSupport, onAbout)
    }) {
        Scaffold(topBar = {
            HomeToolbar(search, query, { viewModel.query.value = it.take(256) }, closeSearch,
                { scope.launch { drawer.open() } }, { menu = false; search = true })
        }) { insets ->
            Box(Modifier.fillMaxSize().padding(insets).imePadding()) {
                BoxWithConstraints(Modifier.align(Alignment.TopCenter).widthIn(max = VaultMaximumWidth).fillMaxSize()) {
                    val fontScale = LocalDensity.current.fontScale
                    val columns = if (maxWidth >= TwoColumnWidth * fontScale.coerceAtLeast(1f)) 2 else 1
                    val gap = if (settings.accountAppearance.density == AccountDensity.COMPACT) 8.dp else 12.dp
                    LazyVerticalGrid(columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(start = PageGutter, end = PageGutter, top = 8.dp, bottom = 100.dp),
                        horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap)) {
                        if (vault.loading || vault.error != null || vault.unreadable > 0) item(span = { GridItemSpan(maxLineSpan) }) {
                            when {
                                vault.loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                                vault.error != null -> Text(vault.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                                vault.unreadable > 0 -> Text(stringResource(R.string.unreadable_accounts, vault.unreadable), color = MaterialTheme.colorScheme.error)
                            }
                        }
                        if (!vault.loading && vault.error == null && accounts.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Column {
                                    SectionHeading(stringResource(if (search && query.isNotBlank()) R.string.no_matches else R.string.empty_vault),
                                        stringResource(if (search && query.isNotBlank()) R.string.try_another_search else R.string.empty_vault_hint))
                                    if (!search) FilledTonalButton(onBackup) { Text(stringResource(R.string.import_accounts)) }
                                }
                            }
                        }
                        items(accounts, key = { it.id }) { account ->
                            val duplicateIssuer = (issuerCounts[account.otpAuthUri.issuer?.lowercase(java.util.Locale.ROOT)] ?: 0) > 1
                            AccountCard(account.otpAuthUri, viewModel, settings.accountAppearance, settings.showUsername || duplicateIssuer,
                                copyHaptics = settings.copyHaptics,
                                onCopied = { viewModel.copied(account.id) }, onActions = { selectedId = account.id })
                        }
                        if (reminder && !search && accounts.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                            TextButton(onBackup) { Text(stringResource(R.string.backup_reminder)) }
                        }
                    }
                }
                if (!search) {
                    FloatingActionButton({ menu = true }, Modifier.align(Alignment.BottomEnd).padding(16.dp)) {
                        Icon(Icons.Default.Add, stringResource(R.string.add_account))
                    }
                }
            }
        }
    }
    if (menu) VaultSheet("Add an account", { menu = false }) {
        ActionRow("Scan QR code", "Use the camera to read a setup or transfer code", iconContent = { Icon(painterResource(R.drawable.ic_quick_scan), null) }) { menu = false; onScan() }
        ActionRow("Import QR from gallery", "Choose an image containing a QR code", iconContent = { Icon(painterResource(R.drawable.ic_gallery), null) }) { menu = false; onGallery() }
        ActionRow("Enter manually", "Use the setup key from your service", Icons.Default.Edit) { menu = false; onManual() }
    }
    val selected = vault.accounts.find { it.id == selectedId }
    if (selected != null) AccountActions(selected, { selectedId = null }) { action ->
        selectedId = null
        onDetails(selected.id, action)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeToolbar(search: Boolean, query: String, update: (String) -> Unit, closeSearch: () -> Unit,
                        openDrawer: () -> Unit, startSearch: () -> Unit) {
    AnimatedContent(search, label = "Vault toolbar") { searching ->
        if (!searching) CenterAlignedTopAppBar(
            title = { Text(stringResource(R.string.app_name)) },
            navigationIcon = { IconButton(openDrawer) { Icon(Icons.Default.Menu, stringResource(R.string.open_navigation)) } },
            actions = { IconButton(startSearch) { Icon(Icons.Default.Search, stringResource(R.string.search_accounts)) } }
        ) else {
            val focus = remember { FocusRequester() }
            val keyboard = LocalSoftwareKeyboardController.current
            TopAppBar(title = {
                TextField(query, update, Modifier.fillMaxWidth().focusRequester(focus), singleLine = true,
                    placeholder = { Text(stringResource(R.string.search_accounts)) },
                    colors = TextFieldDefaults.colors(focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                        unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent))
            }, navigationIcon = { IconButton(closeSearch) { Icon(Icons.Default.Close, stringResource(R.string.close_search)) } },
                actions = { if (query.isNotEmpty()) IconButton({ update("") }) { Icon(Icons.Default.Clear, stringResource(R.string.clear_search)) } })
            LaunchedEffect(Unit) { focus.requestFocus(); keyboard?.show() }
        }
    }
}

@Composable
private fun AccountActions(account: OtpAccount, dismiss: () -> Unit, open: (AccountAction) -> Unit) {
    VaultSheet(account.otpAuthUri.issuer ?: account.otpAuthUri.accountName, dismiss) {
        if (account.otpAuthUri.issuer != null) Text(account.otpAuthUri.accountName, style = MaterialTheme.typography.bodyMedium)
        ActionRow("Edit account", "Change the label or setup details", Icons.Default.Edit) { open(AccountAction.EDIT) }
        ActionRow("Share", "Share a setup link with a trusted recipient", Icons.Default.Share) { open(AccountAction.SHARE) }
        ActionRow("Show QR code", "Transfer this account in person", iconContent = { Icon(painterResource(R.drawable.ic_quick_scan), null) }) { open(AccountAction.QR) }
        ActionRow("Delete", "Move this account to Trash", Icons.Default.Delete) { open(AccountAction.DELETE) }
        ActionRow("Account details", "View settings, order, or advance a HOTP counter", Icons.Default.Info) { open(AccountAction.DETAILS) }
        TextButton(dismiss, Modifier.align(Alignment.End)) { Text("Cancel") }
    }
}
