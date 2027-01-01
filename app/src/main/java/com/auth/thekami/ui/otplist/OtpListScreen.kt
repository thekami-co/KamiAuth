package com.auth.thekami.ui.otplist

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.ui.platform.LocalContext
import com.auth.thekami.ui.components.LocalTouch
import com.auth.thekami.ui.components.scrollFeedback
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.shape.CircleShape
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
                  onTrash: () -> Unit, onReorder: () -> Unit,
                  menuSwipe: Modifier,
                  viewModel: OtpListViewModel = hiltViewModel()) {
    val result by viewModel.displayed.collectAsStateWithLifecycle()
    val vault = result.vault
    val accounts = result.accounts
    val query by viewModel.query.collectAsStateWithLifecycle()
    var search by rememberSaveable { mutableStateOf(settings.focusSearch) }
    val touch = LocalTouch.current
    val activity = LocalContext.current as? android.app.Activity
    var menu by remember { mutableStateOf(false) }
    var sorting by rememberSaveable { mutableStateOf(false) }
    val grid = rememberLazyGridState()
    var actionsHidden by remember { mutableStateOf(false) }
    val scrollThreshold = with(LocalDensity.current) { 28.dp.toPx() }
    val controls = remember(grid, scrollThreshold) {
        object : NestedScrollConnection {
            private var travel = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (consumed.y * travel < 0f) travel = 0f
                travel += consumed.y
                when {
                    !grid.canScrollBackward || travel >= scrollThreshold -> actionsHidden = false
                    travel <= -scrollThreshold -> actionsHidden = true
                }
                return Offset.Zero
            }
        }
    }
    var previousSort by rememberSaveable { mutableStateOf(settings.sort) }
    LaunchedEffect(settings.sort, result.sort, vault.loading) {
        if (!vault.loading && result.sort == settings.sort && previousSort != settings.sort) {
            previousSort = settings.sort
            grid.scrollToItem(0)
        }
    }
    val selected by viewModel.selection.collectAsStateWithLifecycle()
    val selecting = selected.isNotEmpty()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val error by viewModel.message.collectAsStateWithLifecycle()
    LaunchedEffect(accounts, selecting, vault.loading, vault.error) {
        if (selecting && !vault.loading) {
            val visible = accounts.mapTo(hashSetOf()) { it.id }
            viewModel.selection.value = viewModel.selection.value.intersect(visible)
        }
    }
    fun toggle(id: String) {
        if (viewModel.busy.value || viewModel.query.value != result.query) return
        touch.tick()
        val ids = viewModel.selection.value
        viewModel.selection.value = if (id in ids) ids - id else ids + id
    }
    val keyboard = LocalSoftwareKeyboardController.current
    fun updateQuery(value: String) {
        val next = value.take(256)
        if (next == viewModel.query.value) return
        viewModel.query.value = next
        grid.requestScrollToItem(0)
        actionsHidden = false
    }
    val closeSearch = {
        keyboard?.hide()
        updateQuery("")
        search = false
    }
    BackHandler(selecting || menu || search) {
        when {
            selecting -> if (!busy) viewModel.selection.value = emptySet()
            menu -> menu = false
            else -> closeSearch()
        }
    }
    val header: @Composable () -> Unit = {
        Box {
            if (selecting) SelectionHeader(selected.size, accounts.size, busy,
                { viewModel.selection.value = accounts.mapTo(hashSetOf()) { it.id } }, { viewModel.selection.value = emptySet() })
            else HomeToolbar(search, query, ::updateQuery,
                closeSearch, { touch.tick(); search = true }, { closeSearch(); onSettings() },
                { touch.tick(); keyboard?.hide(); sorting = true })
            MenuShade(menu) { menu = false }
        }
    }
    val gesturesEnabled = !search && !selecting && !sorting && !menu
    val swipe = if (gesturesEnabled) menuSwipe else Modifier
    Scaffold(swipe.scrollFeedback(), contentWindowInsets = WindowInsets.safeDrawing, topBar = header,
        bottomBar = {
            if (selecting) SelectionDock(accounts.filter { it.id in selected }, busy, error,
                onOpen = { id, action -> viewModel.selection.value = emptySet(); onAccountAction(id, action) },
                onApply = { operation -> viewModel.applySelection(selected, operation) { viewModel.selection.value = emptySet(); touch.success() } })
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
                LazyVerticalGrid(columns = GridCells.Fixed(columns), state = grid, modifier = Modifier.nestedScroll(controls),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp,
                        bottom = bottomInset + if (search || selecting) 20.dp else 100.dp),
                    horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap)) {
                    val showStatus = if (vault.loading) accounts.isEmpty() else vault.error != null || vault.unreadable > 0
                    if (showStatus) item(span = { GridItemSpan(maxLineSpan) }) {
                        when {
                            vault.loading -> com.auth.thekami.ui.components.LoadingHint(R.string.loading_vault)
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
                                Icon(painterResource(if (noMatches) R.drawable.ic_search else R.drawable.ic_lock_keyhole), null,
                                    Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(stringResource(if (noMatches) R.string.no_matches else R.string.empty_vault),
                                    style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                                Text(stringResource(when {
                                    !noMatches -> R.string.empty_vault_hint
                                    settings.showUsername -> R.string.try_another_search
                                    else -> R.string.search_private_hint
                                }),
                                    style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (!search) FilledTonalButton(onBackup, Modifier.padding(top = 8.dp)) {
                                    Text(stringResource(R.string.import_accounts))
                                }
                            }
                        }
                    }
                    items(accounts, key = { it.id }) { account ->
                        AccountCard(account.id, account.otpAuthUri, viewModel, settings.accountAppearance, settings.showUsername,
                            logoDomain = account.details.logoDomain, copyHaptics = settings.copyHaptics,
                            pinned = account.pinned, selected = account.id in selected,
                            distinguish = vault.loading || account.otpAuthUri.issuer.orEmpty().trim().lowercase() in result.repeated,
                            onSelect = if (selecting) ({ toggle(account.id) }) else null,
                            onCopied = {
                                viewModel.copied(account.id)
                                if (settings.minimizeOnCopy) activity?.moveTaskToBack(true)
                            }, onActions = if (vault.loading) null else ({ keyboard?.hide(); toggle(account.id) }))
                    }
                    if (settings.showGestureHint && !vault.loading && !selecting && !search && accounts.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                        Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.card_gestures), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            IconButton(viewModel::dismissGestureHint) {
                                Icon(painterResource(R.drawable.ic_x), stringResource(R.string.dismiss_card_hint), Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            val actionsVisible = !search && !selecting && (menu || !actionsHidden || !grid.canScrollBackward)
            val fabPadding = Modifier.padding(horizontal = 16.dp).padding(bottom = bottomInset + 16.dp)
            FloatingControl(actionsVisible && settings.showTrashButton && !menu,
                Modifier.align(Alignment.BottomStart).then(fabPadding)) {
                FloatingActionButton({ touch.tick(); onTrash() }, containerColor = MaterialTheme.colorScheme.onSurface,
                    contentColor = MaterialTheme.colorScheme.surface, shape = CircleShape) {
                    Icon(painterResource(R.drawable.ic_trash_line), stringResource(R.string.backup_trash), Modifier.size(24.dp))
                }
            }
            MenuShade(menu) { menu = false }
            FloatingControl(actionsVisible, Modifier.align(Alignment.BottomEnd).then(fabPadding)) {
                AddAccountMenu(
                    expanded = menu,
                    onToggle = { touch.tick(); menu = !menu },
                    onScan = { touch.tick(); menu = false; onScan() },
                    onGallery = { touch.tick(); menu = false; onGallery() },
                    onManual = { touch.tick(); menu = false; onManual() },
                    maxMenuHeight = (maxHeight - bottomInset - 96.dp).coerceAtLeast(48.dp),
                )
            }
        }
    }
    if (sorting) AccountSortSheet(settings.sort, { sorting = false }, { sorting = false; closeSearch(); onReorder() })
}

@Composable
private fun FloatingControl(visible: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    AnimatedVisibility(visible, modifier,
        enter = scaleIn(tween(360, easing = FastOutSlowInEasing)) + fadeIn(tween(260)),
        exit = scaleOut(tween(390, easing = FastOutSlowInEasing)) + fadeOut(tween(250, delayMillis = 125))) { content() }
}

@Composable
private fun BoxScope.MenuShade(visible: Boolean, close: () -> Unit) {
    AnimatedVisibility(visible, Modifier.matchParentSize(), enter = fadeIn(tween(200)), exit = fadeOut(tween(150))) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = .58f)).clickable(
            interactionSource = null, indication = null, onClickLabel = stringResource(R.string.close_add_menu), onClick = close))
    }
}

@Composable
private fun AddAccountMenu(expanded: Boolean, onToggle: () -> Unit, onScan: () -> Unit,
                           onGallery: () -> Unit, onManual: () -> Unit, maxMenuHeight: Dp) {
    val motion = updateTransition(expanded, label = "Quick add")
    val progress by motion.animateFloat(transitionSpec = { tween(if (targetState) 260 else 180) },
        label = "Menu expansion") { if (it) 1f else 0f }
    Column(horizontalAlignment = Alignment.End) {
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
            Icon(painterResource(R.drawable.ic_plus), if (expanded) stringResource(R.string.close_add_menu) else stringResource(R.string.add_account),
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
                        startSearch: () -> Unit, openSettings: () -> Unit, sort: () -> Unit) {
    Crossfade(search, animationSpec = tween(160), label = "Vault toolbar") { searching ->
        if (!searching) CenterAlignedTopAppBar(
            title = { Text(stringResource(R.string.app_name), Modifier.semantics { heading() },
                fontWeight = FontWeight.Bold, fontSize = 24.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
            navigationIcon = { IconButton(openSettings) { Icon(painterResource(R.drawable.ic_panel_left_open), stringResource(R.string.settings_title)) } },
            actions = {
                IconButton(sort) { Icon(painterResource(R.drawable.ic_sort_accounts), stringResource(R.string.sort_accounts)) }
                IconButton(startSearch) { Icon(painterResource(R.drawable.ic_search), stringResource(R.string.search_accounts)) }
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
            }, navigationIcon = { IconButton(openSettings) { Icon(painterResource(R.drawable.ic_panel_left_open), stringResource(R.string.settings_title)) } },
                actions = {
                    IconButton(sort) { Icon(painterResource(R.drawable.ic_sort_accounts), stringResource(R.string.sort_accounts)) }
                    IconButton(closeSearch) { Icon(painterResource(R.drawable.ic_x), stringResource(R.string.close_search)) }
                }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                windowInsets = VaultTopBarInsets)
            androidx.lifecycle.compose.LifecycleResumeEffect(search) {
                if (search) { focus.requestFocus(); keyboard?.show() }
                onPauseOrDispose { keyboard?.hide() }
            }
        }
    }
}
