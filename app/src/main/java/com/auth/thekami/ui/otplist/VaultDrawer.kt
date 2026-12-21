package com.auth.thekami.ui.otplist

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.auth.thekami.R

@Composable
internal fun VaultDrawer(drawerState: DrawerState, onNavigate: (() -> Unit) -> Unit,
                         settings: () -> Unit, backup: () -> Unit, security: () -> Unit,
                         appearance: () -> Unit, support: () -> Unit, about: () -> Unit) {
    val context = LocalContext.current
    val version = remember(context) { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
    ModalDrawerSheet(drawerState, Modifier.widthIn(max = 320.dp)) {
        Column(Modifier.fillMaxHeight().padding(horizontal = 12.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.app_name), Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
                    style = MaterialTheme.typography.headlineSmall)
                DrawerLink("Home", { onNavigate {} }, selected = true) { Icon(Icons.Default.Home, null) }
                DrawerLink(stringResource(R.string.settings_title), { onNavigate(settings) }) { Icon(Icons.Default.Settings, null) }
                DrawerLink("Data & Backup", { onNavigate(backup) }) { Icon(painterResource(R.drawable.ic_nav_storage), null) }
                DrawerLink("Security", { onNavigate(security) }) { Icon(Icons.Default.Lock, null) }
                DrawerLink(stringResource(R.string.appearance_title), { onNavigate(appearance) }) { Icon(painterResource(R.drawable.ic_nav_palette), null) }
                DrawerLink("Support", { onNavigate(support) }) { Icon(painterResource(R.drawable.ic_nav_help), null) }
                DrawerLink("About KamiAuth", { onNavigate(about) }) { Icon(Icons.Default.Info, null) }
            }
            HorizontalDivider()
            Text(stringResource(R.string.made_by_version, version), Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DrawerLink(title: String, open: () -> Unit, selected: Boolean = false, icon: @Composable () -> Unit) {
    NavigationDrawerItem(label = { Text(title) }, selected = selected, onClick = open, icon = icon)
}
