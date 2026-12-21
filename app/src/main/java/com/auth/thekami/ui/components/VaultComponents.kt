package com.auth.thekami.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.auth.thekami.R
import java.util.Locale

internal val PageGutter = 20.dp
internal val PageWidth = 620.dp
internal val SectionSpacing = 12.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VaultSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = PageGutter, end = PageGutter, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SectionHeading(title)
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VaultBar(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(title = { Text(title, Modifier.semantics { heading() }) }, navigationIcon = {
        if (onBack != null) IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
    }, actions = actions)
}

/** Shared scrollable layout for settings and informational pages. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VaultPage(title: String, onBack: () -> Unit, modifier: Modifier = Modifier,
                       actions: @Composable RowScope.() -> Unit = {},
                       snackbar: @Composable () -> Unit = {},
                       content: @Composable ColumnScope.() -> Unit) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(modifier.nestedScroll(scrollBehavior.nestedScrollConnection), snackbarHost = snackbar, topBar = {
        TopAppBar(title = { Text(title, Modifier.semantics { heading() }, maxLines = 1, overflow = TextOverflow.Ellipsis) }, navigationIcon = {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        }, actions = actions, scrollBehavior = scrollBehavior)
    }) { insets ->
        Box(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = PageWidth).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(start = PageGutter, end = PageGutter, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(SectionSpacing), content = content)
        }
    }
}

@Composable
internal fun SectionHeading(title: String, subtitle: String? = null) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun ActionRow(title: String, summary: String, icon: ImageVector?, enabled: Boolean = true, action: () -> Unit) {
    val leading: (@Composable () -> Unit)? = if (icon == null) null else {
        { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) }
    }
    ActionRow(title, summary, enabled = enabled, iconContent = leading, action = action)
}

@Composable
internal fun ActionRow(title: String, summary: String, enabled: Boolean = true, iconContent: (@Composable () -> Unit)?, action: () -> Unit) {
    Surface(onClick = action, enabled = enabled, modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
        ListItem(headlineContent = { Text(title) }, supportingContent = { Text(summary) },
            leadingContent = iconContent,
            trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) })
    }
}

@Composable
internal fun IssuerIcon(issuer: String?, modifier: Modifier = Modifier) {
    val brand = when (issuer?.trim()?.lowercase(Locale.ROOT)) {
        "github", "github.com" -> R.drawable.ic_brand_github
        "google", "google.com", "accounts.google.com" -> R.drawable.ic_brand_google
        "instagram", "instagram.com" -> R.drawable.ic_brand_instagram
        "microsoft", "microsoft.com", "microsoft account" -> R.drawable.ic_brand_microsoft
        else -> null
    }
    if (brand != null) {
        val tint = when (brand) {
            R.drawable.ic_brand_google, R.drawable.ic_brand_microsoft -> Color.Unspecified
            else -> MaterialTheme.colorScheme.onSurface
        }
        Icon(painterResource(brand), contentDescription = null, modifier = modifier.size(32.dp), tint = tint)
    } else {
        Icon(Icons.Default.Lock, contentDescription = null, modifier = modifier.size(28.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
