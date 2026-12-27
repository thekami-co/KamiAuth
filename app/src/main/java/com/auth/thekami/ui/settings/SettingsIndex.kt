package com.auth.thekami.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auth.thekami.R
import com.auth.thekami.ui.components.*
import com.auth.thekami.ui.about.ProjectUrl
import com.auth.thekami.ui.about.HowToUseUrl
import com.auth.thekami.updates.*

@Composable
internal fun SettingsLayout(page: SettingsPage, back: () -> Unit, search: () -> Unit,
                            content: @Composable ColumnScope.() -> Unit) {
    if (page != SettingsPage.INDEX) {
        VaultPage(stringResource(page.title), back, content = content)
        return
    }
    val scroll = rememberScrollState()
    val threshold = with(LocalDensity.current) { 44.dp.roundToPx() }
    val collapsed by remember(scroll, threshold) { derivedStateOf { scroll.value >= threshold } }
    val title = stringResource(R.string.settings_title)
    val searchAction: @Composable () -> Unit = {
        FilledIconButton(search, shape = RoundedCornerShape(12.dp),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface)) {
            Icon(Icons.Default.Search, stringResource(R.string.search_settings), Modifier.size(20.dp))
        }
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = PageWidth).fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(back) { Icon(Icons.Default.Close, stringResource(R.string.close_account_action)) }
                Box(Modifier.weight(1f).padding(start = 6.dp)) {
                    androidx.compose.animation.AnimatedVisibility(collapsed) {
                        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (collapsed) searchAction()
            }
            Column(Modifier.fillMaxWidth().weight(1f).scrollFeedback().verticalScroll(scroll).padding(horizontal = PageGutter)) {
                Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(title, Modifier.semantics { heading() }, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 32.sp)
                        Text(stringResource(R.string.vault_local), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!collapsed) searchAction()
                }
                content()
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
internal fun SettingsIndex(data: () -> Unit, open: (SettingsPage) -> Unit, about: () -> Unit) {
    val play = LocalUpdates.current.play
    IndexRow(R.string.title_data_backup, data) { Icon(painterResource(R.drawable.ic_nav_storage), null) }
    IndexRow(R.string.title_security, { open(SettingsPage.SECURITY) }) { Icon(painterResource(R.drawable.ic_vault_shield), null) }
    IndexRow(R.string.theme_label, { open(SettingsPage.APPEARANCE) }) { Icon(painterResource(R.drawable.ic_vault_moon), null) }
    IndexRow(R.string.general_title, { open(SettingsPage.GENERAL) }) { Icon(Icons.Default.Settings, null) }
    IndexRow(R.string.app_updates, { open(SettingsPage.UPDATES) }) { Icon(Icons.Default.Refresh, null) }
    IndexRow(R.string.support_group, { open(SettingsPage.HELP) }) { Icon(painterResource(R.drawable.ic_nav_help), null) }
    IndexRow(R.string.about_label, about) { Icon(Icons.Default.Info, null) }
    val context = LocalContext.current
    if (play) {
        IndexRow(R.string.more_apps, { context.openPublicPage(PlayDeveloperPage, play = true) }) {
            Icon(painterResource(R.drawable.ic_apps_grid), null)
        }
    }
    val version = remember(context) { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
    Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.settings_version, version), color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall)
    }
    if (play) CommunityCard(R.string.rating_title, R.string.rate_app, { context.openPublicPage(PlayListing, true) }) {
        Icon(Icons.Default.Star, null)
    }
    CommunityCard(R.string.star_title, R.string.star_on_github, { context.openPublicPage(ProjectUrl) }) {
        Icon(painterResource(R.drawable.ic_brand_github), null, Modifier.size(24.dp))
    }
}

@Composable
private fun CommunityCard(title: Int, subtitle: Int, action: () -> Unit, icon: @Composable () -> Unit) {
    val touch = LocalTouch.current
    Surface(onClick = { touch.tick(); action() }, shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(shape = androidx.compose.foundation.shape.CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) { icon() }
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun SupportIndex(faq: () -> Unit) {
    val context = LocalContext.current
    IndexRow(R.string.how_to_use, { context.openPublicPage(HowToUseUrl) }) {
        Icon(painterResource(R.drawable.ic_support_external_link), null)
    }
    IndexRow(R.string.faq_title, faq) { Icon(painterResource(R.drawable.ic_nav_help), null) }
    IndexRow(R.string.suggest_feature, { context.openPublicPage("$ProjectUrl/issues/new?title=Feature%20request%3A%20") }) {
        Icon(painterResource(R.drawable.ic_suggestion), null)
    }
    IndexRow(R.string.report_a_bug, { context.openPublicPage("$ProjectUrl/issues/new?title=Bug%3A%20") }) {
        Icon(painterResource(R.drawable.ic_bug_report), null)
    }
    Text(stringResource(R.string.support_safety), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun IndexRow(label: Int, action: () -> Unit, icon: @Composable () -> Unit) {
    val touch = LocalTouch.current
    Surface(onClick = { touch.tick(); action() }, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) {
                Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) { icon() }
                Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(20.dp))
            }
        }
    }
}

@Composable
internal fun OfflineGuide() {
    SectionHeading(stringResource(R.string.help_cards), stringResource(R.string.card_gestures))
    SectionHeading(stringResource(R.string.reorder_accounts), stringResource(R.string.help_order))
    SectionHeading(stringResource(R.string.help_time), stringResource(R.string.help_time_body))
    SectionHeading(stringResource(R.string.title_data_backup), stringResource(R.string.help_backup))
    SectionHeading(stringResource(R.string.backup_trash), stringResource(R.string.trash_retention))
    Text(stringResource(R.string.support_safety), color = MaterialTheme.colorScheme.error)
}
