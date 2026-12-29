package com.auth.thekami.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import com.auth.thekami.navigation.LocalMenuOpen
import com.auth.thekami.navigation.SearchBarWidth
import com.auth.thekami.navigation.SearchBarHeight
import com.auth.thekami.navigation.SearchBarGap
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.auth.thekami.R
import com.auth.thekami.ui.about.HowToUseUrl
import com.auth.thekami.ui.about.ProjectUrl
import com.auth.thekami.ui.about.SupportGuideUrl
import com.auth.thekami.ui.about.SupportKoriUrl
import com.auth.thekami.ui.components.*
import com.auth.thekami.updates.*

@Composable
internal fun SettingsSearchButton(modifier: Modifier, search: () -> Unit) {
    val open = LocalMenuOpen.current
    val intro = remember { Animatable(if (open) 1f else 0f) }
    LaunchedEffect(open) {
        if (open) intro.animateTo(1f, tween(640, easing = LinearEasing))
    }
    val appear = FastOutSlowInEasing.transform((intro.value / .36f).coerceIn(0f, 1f))
    val expand = FastOutSlowInEasing.transform(((intro.value - .4f) / .6f).coerceIn(0f, 1f))
    Surface(onClick = search, enabled = expand == 1f, shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer, shadowElevation = 6.dp,
        modifier = modifier.navigationBarsPadding().padding(bottom = SearchBarGap)
            .width(SearchBarHeight + (SearchBarWidth - SearchBarHeight) * expand).height(SearchBarHeight)
            .graphicsLayer { alpha = appear; scaleX = appear; scaleY = appear }) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_search), stringResource(R.string.search_settings), Modifier.size(24.dp))
            if (expand > 0f) Text(stringResource(R.string.type_here), Modifier.padding(start = 12.dp)
                .graphicsLayer { alpha = expand }, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun SettingsIndex(data: () -> Unit, open: (SettingsPage) -> Unit, about: () -> Unit) {
    val play = LocalUpdates.current.play
    IndexRow(R.string.title_data_backup, data) { Icon(painterResource(R.drawable.ic_nav_storage), null) }
    IndexRow(R.string.title_security, { open(SettingsPage.SECURITY) }) { Icon(painterResource(R.drawable.ic_vault_shield), null) }
    IndexRow(R.string.theme_label, { open(SettingsPage.APPEARANCE) }) { Icon(painterResource(R.drawable.ic_vault_moon), null) }
    IndexRow(R.string.general_title, { open(SettingsPage.GENERAL) }) { Icon(painterResource(R.drawable.ic_sliders_horizontal), null) }
    IndexRow(R.string.app_updates, { open(SettingsPage.UPDATES) }) { Icon(painterResource(R.drawable.ic_refresh_cw), null) }
    IndexRow(R.string.support_group, { open(SettingsPage.HELP) }) { Icon(painterResource(R.drawable.ic_nav_help), null) }
    IndexRow(R.string.about_label, about) { Icon(painterResource(R.drawable.ic_info), null) }
    val context = LocalContext.current
    if (play) {
        IndexRow(R.string.more_apps, { context.openPublicPage(PlayDeveloperPage, play = true) }) {
            Icon(painterResource(R.drawable.ic_play_store), null)
        }
    }
    val version = remember(context) { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
    Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.settings_version, version), color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall)
    }
    if (play) CommunityCard(R.string.rating_title, R.string.rate_app, { context.openPublicPage(PlayListing, true) }) {
        Icon(painterResource(R.drawable.ic_star), null)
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
    PreferenceGroup(stringResource(R.string.contribute_title)) {
        PreferenceLink(stringResource(R.string.support_this_app), stringResource(R.string.support_this_app_description),
            icon = { Icon(painterResource(R.drawable.ic_support_heart), null) }) {
            context.openPublicPage(SupportKoriUrl)
        }
        PreferenceDivider()
        PreferenceLink(stringResource(R.string.more_ways_to_support), stringResource(R.string.more_ways_to_support_description),
            icon = { Icon(painterResource(R.drawable.ic_support_external_link), null) }) {
            context.openPublicPage(SupportGuideUrl)
        }
    }
}

@Composable
internal fun OfflineGuide() {
    PreferenceCard {
        PreferenceRow(stringResource(R.string.help_cards), stringResource(R.string.card_gestures))
        PreferenceDivider()
        PreferenceRow(stringResource(R.string.reorder_accounts), stringResource(R.string.help_order))
        PreferenceDivider()
        PreferenceRow(stringResource(R.string.help_time), stringResource(R.string.help_time_body))
    }
    PreferenceCard {
        PreferenceRow(stringResource(R.string.title_data_backup), stringResource(R.string.help_backup))
        PreferenceDivider()
        PreferenceRow(stringResource(R.string.backup_trash), stringResource(R.string.trash_retention))
    }
    Text(stringResource(R.string.support_safety), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
