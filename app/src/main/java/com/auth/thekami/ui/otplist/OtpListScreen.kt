package com.auth.thekami.ui.otplist

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.auth.thekami.R
import com.auth.thekami.settings.*
import androidx.compose.ui.text.style.TextAlign
import com.auth.thekami.ui.components.VaultTopBarInsets
import com.auth.thekami.ui.components.VaultSheet
import tech.thekami.kamiauth.storage.domain.model.OtpAccount

private val TwoColumnWidth = 680.dp
private val VaultMaximumWidth = 1040.dp

@Composable
internal fun OtpListScreen(settings: AppSettings, onSettings: () -> Unit,
                  onManual: () -> Unit, onScan: () -> Unit, onGallery: () -> Unit,
                  onAccountAction: (String, AccountAction) -> Unit, onBackup: () -> Unit,
                  reminder: Boolean, onReorder: () -> Unit,
                  viewModel: OtpListViewModel = hiltViewModel()) {
    val result by viewModel.displayed.collectAsStateWithLifecycle()
    val vault = result.vault
    val accounts = result.accounts
    val issuerCounts = result.issuerCounts
    val query by viewModel.query.collectAsStateWithLifecycle()
    var search by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var sorting by rememberSaveable { mutableStateOf(false) }
    val grid = rememberLazyGridState()
    var previousSort by rememberSaveable { mutableStateOf(settings.sort) }
    LaunchedEffect(settings.sort, result.sort, vault.loading) {
        if (!vault.loading && result.sort == settings.sort && previousSort != settings.sort) {
            previousSort = settings.sort
            grid.scrollToItem(0)
        }
    }
    var selectedId by remember { mutableStateOf<String?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current
    val closeSearch = {
        keyboard?.hide()
        viewModel.query.value = ""
        search = false
    }
    BackHandler(menu || search) { if (menu) menu = false else closeSearch() }
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing, topBar = {
        HomeToolbar(search, query, { viewModel.query.value = it.take(256) }, closeSearch,
            { menu = false; search = true }, { menu = false; onSettings() },
            if (vault.accounts.size > 1) ({ menu = false; sorting = true }) else null)
    }) { insets ->
        val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
        val bottomInset = insets.calculateBottomPadding()
        // Keep the controls clear of navigation and IME; the grid can scroll behind the bar.
        BoxWithConstraints(Modifier.fillMaxSize().padding(
            start = insets.calculateStartPadding(direction), top = insets.calculateTopPadding(),
            end = insets.calculateEndPadding(direction),
        ).consumeWindowInsets(insets)) {
            BoxWithConstraints(Modifier.align(Alignment.TopCenter).widthIn(max = VaultMaximumWidth).fillMaxSize()) {
                val fontScale = LocalDensity.current.fontScale
                val columns = if (maxWidth >= TwoColumnWidth * fontScale.coerceAtLeast(1f)) 2 else 1
                val gap = when (settings.accountAppearance.density) {
                    AccountDensity.COMPACT -> 6.dp
                    AccountDensity.COMFORTABLE -> 10.dp
                    AccountDensity.SPACIOUS -> 14.dp
                }
                LazyVerticalGrid(columns = GridCells.Fixed(columns), state = grid,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp,
                        bottom = bottomInset + if (search) 20.dp else 100.dp),
                    horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap)) {
                    if (vault.loading || vault.error != null || vault.unreadable > 0) item(span = { GridItemSpan(maxLineSpan) }) {
                        when {
                            vault.loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                            vault.error != null -> Text(vault.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                            vault.unreadable > 0 -> Text(stringResource(R.string.unreadable_accounts, vault.unreadable), color = MaterialTheme.colorScheme.error)
                        }
                    }
                    if (!vault.loading && vault.error == null && accounts.isEmpty() && query == result.query &&
                        (vault.unreadable == 0 || vault.accounts.isNotEmpty())) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            val noMatches = search && query.isNotBlank()
                            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 40.dp),
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(if (noMatches) Icons.Default.Search else Icons.Default.Lock, null,
                                    Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(stringResource(if (noMatches) R.string.no_matches else R.string.empty_vault),
                                    style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                                Text(stringResource(if (noMatches) R.string.try_another_search else R.string.empty_vault_hint),
                                    style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (!search) FilledTonalButton(onBackup, Modifier.padding(top = 8.dp)) {
                                    Text(stringResource(R.string.import_accounts))
                                }
                            }
                        }
                    }
                    items(accounts, key = { it.id }) { account ->
                        val duplicateIssuer = (issuerCounts[account.otpAuthUri.issuer?.lowercase(java.util.Locale.ROOT)] ?: 0) > 1
                        AccountCard(account.id, account.otpAuthUri, viewModel, settings.accountAppearance, settings.showUsername || duplicateIssuer,
                            copyHaptics = settings.copyHaptics,
                            onCopied = { viewModel.copied(account.id) }, onActions = { selectedId = account.id })
                    }
                    if (settings.showGestureHint && !search && accounts.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                        Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.card_gestures), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            IconButton(viewModel::dismissGestureHint) {
                                Icon(Icons.Default.Close, stringResource(R.string.dismiss_card_hint), Modifier.size(18.dp))
                            }
                        }
                    }
                    if (reminder && !search && accounts.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                        TextButton(onBackup) { Text(stringResource(R.string.backup_reminder)) }
                    }
                }
            }
            if (!search) {
                AnimatedVisibility(menu, Modifier.matchParentSize(), enter = fadeIn(tween(200)), exit = fadeOut(tween(150))) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = .22f)).clickable(
                        interactionSource = null,
                        indication = null,
                        onClickLabel = stringResource(R.string.close_add_menu),
                        onClick = { menu = false },
                    ))
                }
                AddAccountMenu(
                    expanded = menu,
                    onToggle = { menu = !menu },
                    onScan = { menu = false; onScan() },
                    onGallery = { menu = false; onGallery() },
                    onManual = { menu = false; onManual() },
                    maxMenuHeight = (maxHeight - bottomInset - 96.dp).coerceAtLeast(48.dp),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(horizontal = 20.dp).padding(bottom = bottomInset + 20.dp),
                )
            }
        }
    }
    if (sorting) AccountSortSheet(settings.sort, { sorting = false }, { sorting = false; onReorder() })
    val selected = vault.accounts.find { it.id == selectedId }
    if (selected != null) AccountActions(selected, { selectedId = null }) { action ->
        selectedId = null
        onAccountAction(selected.id, action)
    }
}

@Composable
private fun AddAccountMenu(expanded: Boolean, onToggle: () -> Unit, onScan: () -> Unit,
                           onGallery: () -> Unit, onManual: () -> Unit, maxMenuHeight: Dp, modifier: Modifier = Modifier) {
    val motion = updateTransition(expanded, label = "Quick add")
    val progress by motion.animateFloat(transitionSpec = { tween(if (targetState) 260 else 180) },
        label = "Menu expansion") { if (it) 1f else 0f }
    val pivot = if (LocalLayoutDirection.current == LayoutDirection.Rtl) .12f else .88f
    Column(modifier, horizontalAlignment = Alignment.End) {
        // Animate the panel as one layer, without measuring the list or moving the FAB on each frame.
        if (expanded || motion.currentState || motion.isRunning) {
            Surface(Modifier.padding(bottom = 12.dp).width(244.dp).heightIn(max = maxMenuHeight).graphicsLayer {
                transformOrigin = TransformOrigin(pivot, 1f)
                alpha = progress
                scaleX = .92f + .08f * progress
                scaleY = .78f + .22f * progress
                translationY = 16.dp.toPx() * (1f - progress)
            }, shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 4.dp) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
                    AddOption(stringResource(R.string.scan_qr_code), expanded, { Icon(painterResource(R.drawable.ic_quick_scan), null) }, onScan)
                    AddOption(stringResource(R.string.from_gallery), expanded, { Icon(painterResource(R.drawable.ic_gallery), null) }, onGallery)
                    AddOption(stringResource(R.string.enter_manually), expanded, { Icon(Icons.Default.Edit, null) }, onManual)
                }
            }
        }
        FloatingActionButton(onToggle, containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary, shape = RoundedCornerShape(20.dp)) {
            Icon(Icons.Default.Add, if (expanded) stringResource(R.string.close_add_menu) else stringResource(R.string.add_account),
                Modifier.size(28.dp).graphicsLayer { rotationZ = 45f * progress })
        }
    }
}

@Composable
private fun AddOption(label: String, enabled: Boolean, icon: @Composable () -> Unit, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .heightIn(min = 54.dp).padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) {
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { icon() }
        }
        Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.titleSmall)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeToolbar(search: Boolean, query: String, update: (String) -> Unit, closeSearch: () -> Unit,
                        startSearch: () -> Unit, openSettings: () -> Unit, sort: (() -> Unit)?) {
    AnimatedContent(search, label = "Vault toolbar") { searching ->
        if (!searching) TopAppBar(
            title = { Text(stringResource(R.string.app_name), Modifier.semantics { heading() },
                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
            actions = {
                IconButton(startSearch) { Icon(Icons.Default.Search, stringResource(R.string.search_accounts)) }
                if (sort != null) IconButton(sort) { Icon(painterResource(R.drawable.ic_sort_accounts), stringResource(R.string.sort_accounts)) }
                IconButton(openSettings) { Icon(Icons.Default.Settings, stringResource(R.string.settings_title)) }
            },
            windowInsets = VaultTopBarInsets, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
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
                actions = { if (query.isNotEmpty()) IconButton({ update("") }) { Icon(Icons.Default.Clear, stringResource(R.string.clear_search)) } },
                windowInsets = VaultTopBarInsets)
            LaunchedEffect(Unit) { focus.requestFocus(); keyboard?.show() }
        }
    }
}

@Composable
private fun AccountActions(account: OtpAccount, dismiss: () -> Unit, open: (AccountAction) -> Unit) {
    val entry = account.otpAuthUri
    VaultSheet(entry.issuer?.takeIf { it.isNotBlank() } ?: entry.accountName, dismiss) {
        if (!entry.issuer.isNullOrBlank() && entry.accountName.isNotBlank() && entry.accountName != entry.issuer) {
            Text(entry.accountName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AccountActionRow(R.string.account_menu_edit, { Icon(Icons.Default.Edit, null) }) { open(AccountAction.EDIT) }
        AccountActionRow(R.string.account_menu_qr, { Icon(painterResource(R.drawable.ic_quick_scan), null) }) { open(AccountAction.QR) }
        AccountActionRow(R.string.account_menu_share, { Icon(Icons.Default.Share, null) }) { open(AccountAction.SHARE) }
        AccountActionRow(R.string.account_menu_delete, {
            Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error)
        }) { open(AccountAction.DELETE) }
    }
}

@Composable
private fun AccountActionRow(label: Int, icon: @Composable () -> Unit, open: () -> Unit) {
    ListItem(headlineContent = { Text(stringResource(label), color = if (label == R.string.account_menu_delete)
        MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface) }, leadingContent = icon,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = open))
}
