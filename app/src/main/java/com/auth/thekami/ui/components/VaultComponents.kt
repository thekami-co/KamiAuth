package com.auth.thekami.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.auth.thekami.R
import com.auth.thekami.navigation.LocalPageSwipe

internal val PageGutter = 16.dp
internal val PageWidth = 620.dp
internal val SectionSpacing = 8.dp

/** App bars draw their own background under the status bar; only their controls are inset. */
internal val VaultTopBarInsets: WindowInsets
    @Composable get() = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VaultSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    VaultSheetFrame(title, onDismiss) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = PageGutter).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(SectionSpacing), content = content)
    }
}

/** A fixed close control, with scrolling owned by the body (including lazy pickers). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VaultSheetFrame(title: String, onDismiss: () -> Unit, allowDismiss: Boolean = true,
                             onStepBack: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val canClose = androidx.compose.runtime.rememberUpdatedState(allowDismiss)
    val stepBack = androidx.compose.runtime.rememberUpdatedState(onStepBack)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true,
        confirmValueChange = { next ->
            when {
                next != SheetValue.Hidden -> true
                !canClose.value -> false
                stepBack.value != null -> { stepBack.value?.invoke(); false }
                else -> true
            }
        }),
        sheetMaxWidth = PageWidth, dragHandle = null, containerColor = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxWidth().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = PageGutter, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onStepBack != null) IconButton(onStepBack, enabled = allowDismiss) {
                    Icon(painterResource(R.drawable.ic_arrow_left), stringResource(R.string.back_action))
                }
                Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                FilledIconButton(onDismiss, enabled = allowDismiss, colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, contentColor = MaterialTheme.colorScheme.onSurface)) {
                    Icon(painterResource(R.drawable.ic_x), stringResource(R.string.close_account_action), Modifier.size(18.dp))
                }
            }
            content()
        }
    }
}

/** Shared page chrome. Lazy lists and the scanner own their own scrolling. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VaultScaffold(title: String, onBack: () -> Unit, modifier: Modifier = Modifier,
                          close: Boolean = false,
                          actions: @Composable RowScope.() -> Unit = {},
                          snackbar: @Composable () -> Unit = {}, content: @Composable () -> Unit) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val compact = LocalConfiguration.current.screenHeightDp < 480
    val scrolling = if (!compact) modifier.nestedScroll(scrollBehavior.nestedScrollConnection) else modifier
    val swipe = if (close) Modifier else LocalPageSwipe.current(onBack)
    Scaffold(scrolling.then(swipe).scrollFeedback(), contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = snackbar, topBar = {
            val heading: @Composable () -> Unit = {
                Text(title, Modifier.semantics { heading() }, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val navigation: @Composable () -> Unit = {
                IconButton(onBack) {
                    if (close) Icon(painterResource(R.drawable.ic_x), stringResource(R.string.close_account_action))
                    else Icon(painterResource(R.drawable.ic_arrow_left), stringResource(R.string.back_action))
                }
            }
            val colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background,
                scrolledContainerColor = MaterialTheme.colorScheme.background)
            when {
                compact -> TopAppBar(title = heading, navigationIcon = navigation, actions = actions,
                    windowInsets = VaultTopBarInsets, colors = colors)
                else -> MediumTopAppBar(title = heading, navigationIcon = navigation, actions = actions,
                    windowInsets = VaultTopBarInsets, colors = colors, scrollBehavior = scrollBehavior)
            }
    }) { insets ->
        Box(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = PageWidth).fillMaxSize()) { content() }
        }
    }
}

@Composable
internal fun VaultPage(title: String, onBack: () -> Unit, modifier: Modifier = Modifier,
                       close: Boolean = false, actions: @Composable RowScope.() -> Unit = {},
                       snackbar: @Composable () -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    VaultScaffold(title, onBack, modifier, close = close, actions = actions, snackbar = snackbar) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = PageGutter, end = PageGutter, top = SectionSpacing, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(SectionSpacing), content = content)
    }
}

@Composable
internal fun SectionHeading(title: String, subtitle: String? = null) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun IssuerIcon(issuer: String?, modifier: Modifier = Modifier) {
    val brand = IssuerBrand.match(issuer)
    if (brand != null) {
        val tint = if (brand.useOriginalColor) Color.Unspecified else MaterialTheme.colorScheme.onSurface
        Icon(painterResource(brand.drawable), contentDescription = null, modifier = modifier.size(32.dp), tint = tint)
    } else {
        Icon(painterResource(R.drawable.ic_lock_keyhole), contentDescription = null, modifier = modifier.size(28.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
