package com.auth.thekami.ui.otplist

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.platform.LocalContext
import com.auth.thekami.ui.components.LocalTouch
import com.auth.thekami.ui.components.scrollFeedback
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
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.sp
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
    val homeQuery by viewModel.query.collectAsStateWithLifecycle()
    var trash by rememberSaveable { mutableStateOf(false) }
    var trashQuery by remember { mutableStateOf("") }
    val query = if (trash) trashQuery else homeQuery
    var search by rememberSaveable { mutableStateOf(settings.focusSearch) }
    val touch = LocalTouch.current
    val activity = LocalContext.current as? android.app.Activity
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
    var selected by remember { mutableStateOf(emptySet<String>()) }
    val selecting = selected.isNotEmpty()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val error by viewModel.message.collectAsStateWithLifecycle()
    LaunchedEffect(accounts, selecting) {
        if (selecting) selected = selected.intersect(accounts.mapTo(hashSetOf()) { it.id })
    }
    fun toggle(id: String) {
        if (busy) return
        touch.tick()
        selected = if (id in selected) selected - id else selected + id
    }
    val keyboard = LocalSoftwareKeyboardController.current
    val closeSearch = {
        keyboard?.hide()
        viewModel.query.value = ""
        trashQuery = ""
        search = false
    }
    BackHandler(selecting || menu || search || trash) {
        when {
            selecting -> if (!busy) selected = emptySet()
            menu -> menu = false
            search -> closeSearch()
            else -> trash = false
        }
    }
    val header: @Composable () -> Unit = {
        Box {
            Column {
                if (selecting) SelectionHeader(selected.size, accounts.size, busy,
                    { selected = accounts.mapTo(hashSetOf()) { it.id } }, { selected = emptySet() })
                else {
                    HomeToolbar(search, query, { if (trash) trashQuery = it.take(256) else viewModel.query.value = it.take(256) },
                        closeSearch, { touch.tick(); search = true }, { touch.tick(); closeSearch(); onSettings() },
                        if (trash) null else ({ touch.tick(); keyboard?.hide(); sorting = true }))
                    AnimatedVisibility(!search, enter = expandVertically(tween(200)) + fadeIn(tween(150)),
                        exit = shrinkVertically(tween(180)) + fadeOut(tween(100))) {
                        HomeTabs(trash) { touch.tick(); trash = it }
                    }
                }
            }
            MenuShade(menu) { menu = false }
        }
    }
    if (trash) {
        AccountManagementScreen(true, { trash = false }, {}, header = header, query = trashQuery)
        return
    }
    Scaffold(Modifier.scrollFeedback(), contentWindowInsets = WindowInsets.safeDrawing, topBar = header,
        bottomBar = {
            if (selecting) SelectionDock(accounts.filter { it.id in selected }, busy, error,
                onOpen = { id, action -> selected = emptySet(); onAccountAction(id, action) },
                onApply = { operation -> viewModel.applySelection(selected, operation) { selected = emptySet(); touch.success() } })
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
                    AccountDensity.COMPACT -> 8.dp
                    AccountDensity.COMFORTABLE -> 16.dp
                    AccountDensity.SPACIOUS -> 20.dp
                }
                LazyVerticalGrid(columns = GridCells.Fixed(columns), state = grid,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp,
                        bottom = bottomInset + if (search || selecting) 20.dp else 100.dp),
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
                            pinned = account.pinned, selected = account.id in selected,
                            onSelect = if (selecting) ({ toggle(account.id) }) else null,
                            onCopied = {
                                viewModel.copied(account.id)
                                if (settings.minimizeOnCopy) activity?.moveTaskToBack(true)
                            }, onActions = { keyboard?.hide(); toggle(account.id) })
                    }
                    if (settings.showGestureHint && !selecting && !search && accounts.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                        Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.card_gestures), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            IconButton(viewModel::dismissGestureHint) {
                                Icon(Icons.Default.Close, stringResource(R.string.dismiss_card_hint), Modifier.size(18.dp))
                            }
                        }
                    }
                    if (reminder && !selecting && !search && accounts.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                        TextButton(onBackup) { Text(stringResource(R.string.backup_reminder)) }
                    }
                }
            }
            if (!search && !selecting) {
                MenuShade(menu) { menu = false }
                AddAccountMenu(
                    expanded = menu,
                    onToggle = { touch.tick(); menu = !menu },
                    onScan = { touch.tick(); menu = false; onScan() },
                    onGallery = { touch.tick(); menu = false; onGallery() },
                    onManual = { touch.tick(); menu = false; onManual() },
                    maxMenuHeight = (maxHeight - bottomInset - 96.dp).coerceAtLeast(48.dp),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(horizontal = 16.dp).padding(bottom = bottomInset + 16.dp),
                )
            }
        }
    }
    if (sorting) AccountSortSheet(settings.sort, { sorting = false }, { sorting = false; closeSearch(); onReorder() })
}

@Composable
private fun BoxScope.MenuShade(visible: Boolean, close: () -> Unit) {
    AnimatedVisibility(visible, Modifier.matchParentSize(), enter = fadeIn(tween(200)), exit = fadeOut(tween(150))) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = .58f)).clickable(
            interactionSource = null, indication = null, onClickLabel = stringResource(R.string.close_add_menu), onClick = close))
    }
}

@Composable
private fun HomeTabs(trash: Boolean, select: (Boolean) -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
        .horizontalScroll(rememberScrollState()).selectableGroup().padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(false, true).forEach { deleted ->
            val active = deleted == trash
            val fill = if (active) accent else MaterialTheme.colorScheme.surfaceContainerHigh
            val ink = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            Row(Modifier.clip(CircleShape).background(fill).selectable(active, role = Role.Tab) { select(deleted) }
                .heightIn(min = 48.dp).padding(horizontal = 18.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (deleted) Icon(painterResource(R.drawable.ic_trash_line), null, Modifier.size(18.dp), tint = ink)
                Text(stringResource(if (deleted) R.string.backup_trash else R.string.all_accounts_tab), color = ink,
                    style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun AddAccountMenu(expanded: Boolean, onToggle: () -> Unit, onScan: () -> Unit,
                           onGallery: () -> Unit, onManual: () -> Unit, maxMenuHeight: Dp, modifier: Modifier = Modifier) {
    val motion = updateTransition(expanded, label = "Quick add")
    val progress by motion.animateFloat(transitionSpec = { tween(if (targetState) 260 else 180) },
        label = "Menu expansion") { if (it) 1f else 0f }
    Column(modifier, horizontalAlignment = Alignment.End) {
        if (expanded || motion.currentState || motion.isRunning) {
            Column(Modifier.padding(end = 4.dp, bottom = 12.dp).heightIn(max = maxMenuHeight).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AddOption(R.string.import_gallery_action, R.drawable.ic_gallery, expanded, { progress }, .24f, onGallery)
                AddOption(R.string.manual_action, R.drawable.ic_manual_keys, expanded, { progress }, .12f, onManual)
                AddOption(R.string.scan_qr_code, R.drawable.ic_quick_scan, expanded, { progress }, 0f, onScan)
            }
        }
        FloatingActionButton(onToggle, containerColor = MaterialTheme.colorScheme.onSurface,
            contentColor = MaterialTheme.colorScheme.surface, shape = CircleShape) {
            Icon(Icons.Default.Add, if (expanded) stringResource(R.string.close_add_menu) else stringResource(R.string.add_account),
                Modifier.size(28.dp).graphicsLayer { rotationZ = 45f * progress })
        }
    }
}

@Composable
private fun AddOption(label: Int, icon: Int, enabled: Boolean, progress: () -> Float, delay: Float, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.graphicsLayer {
        val fraction = ((progress() - delay) / (1f - delay)).coerceIn(0f, 1f)
        alpha = fraction
        translationY = (1f - fraction) * 28.dp.toPx()
        scaleX = .94f + .06f * fraction
        scaleY = scaleX
    }.clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.weight(1f, fill = false).background(colors.onSurface, RoundedCornerShape(8.dp))
            .padding(12.dp), style = MaterialTheme.typography.bodyMedium, color = colors.surface)
        Spacer(Modifier.width(8.dp))
        Icon(painterResource(icon), null, Modifier.size(48.dp).background(colors.onSurface, RoundedCornerShape(16.dp))
            .padding(12.dp), tint = colors.surface)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeToolbar(search: Boolean, query: String, update: (String) -> Unit, closeSearch: () -> Unit,
                        startSearch: () -> Unit, openSettings: () -> Unit, sort: (() -> Unit)?) {
    Crossfade(search, animationSpec = tween(160), label = "Vault toolbar") { searching ->
        if (!searching) CenterAlignedTopAppBar(
            title = { Text(stringResource(R.string.app_name), Modifier.semantics { heading() },
                fontWeight = FontWeight.Bold, fontSize = 24.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
            navigationIcon = { IconButton(openSettings) { Icon(Icons.Default.Menu, stringResource(R.string.settings_title)) } },
            actions = {
                if (sort != null) IconButton(sort) { Icon(painterResource(R.drawable.ic_sort_accounts), stringResource(R.string.sort_accounts)) }
                IconButton(startSearch) { Icon(Icons.Default.Search, stringResource(R.string.search_accounts)) }
            },
            windowInsets = VaultTopBarInsets, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        ) else {
            val focus = remember { FocusRequester() }
            val keyboard = LocalSoftwareKeyboardController.current
            TopAppBar(title = {
                TextField(query, update, Modifier.fillMaxWidth().focusRequester(focus), singleLine = true,
                    placeholder = { Text(stringResource(R.string.search_inline), maxLines = 1) },
                    colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                        unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent))
            }, navigationIcon = { IconButton(openSettings) { Icon(Icons.Default.Menu, stringResource(R.string.settings_title)) } },
                actions = {
                    if (sort != null) IconButton(sort) { Icon(painterResource(R.drawable.ic_sort_accounts), stringResource(R.string.sort_accounts)) }
                    IconButton(closeSearch) { Icon(Icons.Default.Close, stringResource(R.string.close_search)) }
                }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                windowInsets = VaultTopBarInsets)
            LaunchedEffect(search) { if (search) { focus.requestFocus(); keyboard?.show() } }
        }
    }
}
