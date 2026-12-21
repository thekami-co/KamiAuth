package com.auth.thekami.ui.otplist

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.auth.thekami.R
import com.auth.thekami.settings.*
import com.auth.thekami.ui.components.PageGutter
import com.auth.thekami.ui.components.SectionHeading
import kotlinx.coroutines.launch

private val TwoColumnWidth = 680.dp
private val VaultMaximumWidth = 1040.dp

@Composable
fun OtpListScreen(settings: AppSettings, onSettings: () -> Unit, onAppearance: () -> Unit,
                  onManual: () -> Unit, onScan: () -> Unit, onDetails: (String) -> Unit, onBackup: () -> Unit,
                  reminder: Boolean, viewModel: OtpListViewModel = hiltViewModel()) {
    val vault by viewModel.vault.collectAsStateWithLifecycle()
    val accounts by viewModel.displayed.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    var search by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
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
        VaultDrawer(drawer, { action -> scope.launch { drawer.close(); action() } }, onSettings, onBackup, onAppearance)
    }) {
        Scaffold(topBar = {
            HomeToolbar(search, query, { viewModel.query.value = it.take(256) }, closeSearch,
                { scope.launch { drawer.open() } }, { menu = false; search = true })
        }) { insets ->
            Box(Modifier.fillMaxSize().padding(insets).imePadding()) {
                BoxWithConstraints(Modifier.align(Alignment.TopCenter).widthIn(max = VaultMaximumWidth).fillMaxSize()) {
                    val columns = if (maxWidth >= TwoColumnWidth) 2 else 1
                    val gap = if (settings.accountAppearance.density == AccountDensity.COMPACT) 8.dp else 12.dp
                    LazyVerticalGrid(columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(start = PageGutter, end = PageGutter, top = 8.dp, bottom = 100.dp),
                        horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap)) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            when {
                                vault.loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                                vault.error != null -> Text(vault.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                                vault.unreadable > 0 -> Text(stringResource(R.string.unreadable_accounts, vault.unreadable), color = MaterialTheme.colorScheme.error)
                                !search -> SectionHeading(stringResource(R.string.your_accounts),
                                    settings.preferredName.takeIf { it.isNotBlank() }?.let { stringResource(R.string.vault_greeting, it) })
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
                            AccountCard(account.otpAuthUri, viewModel, settings.accountAppearance, settings.showUsername) { onDetails(account.id) }
                        }
                        if (reminder && !search && accounts.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                            TextButton(onBackup) { Text(stringResource(R.string.backup_reminder)) }
                        }
                    }
                }
                if (!search) {
                    if (menu) Box(Modifier.matchParentSize().clickable(onClickLabel = stringResource(R.string.close_add_menu)) { menu = false })
                    AddMenu(menu, { menu = !menu }, { menu = false; onManual() }, { menu = false; onScan() },
                        { menu = false; onBackup() }, Modifier.align(Alignment.BottomEnd).padding(16.dp))
                }
            }
        }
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
private fun AddMenu(expanded: Boolean, toggle: () -> Unit, manual: () -> Unit, scan: () -> Unit,
                    importFile: () -> Unit, modifier: Modifier) {
    val rotation by animateFloatAsState(if (expanded) 45f else 0f, label = "Add account")
    Column(modifier, horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AnimatedVisibility(expanded) {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(manual) { Text(stringResource(R.string.enter_manually)) }
                FilledTonalButton(scan) { Text(stringResource(R.string.scan_qr)) }
                FilledTonalButton(importFile) { Text(stringResource(R.string.import_accounts)) }
            }
        }
        FloatingActionButton(toggle) {
            Icon(Icons.Default.Add, stringResource(if (expanded) R.string.close_add_menu else R.string.add_account), Modifier.rotate(rotation))
        }
    }
}
