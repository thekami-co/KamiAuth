package com.auth.thekami.ui.otplist

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.auth.thekami.R

@Composable
internal fun VaultDrawer(drawerState: DrawerState, onNavigate: (() -> Unit) -> Unit, settings: () -> Unit,
                         backup: () -> Unit, appearance: () -> Unit) {
    val context = LocalContext.current
    val version = remember(context) { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
    fun open(url: String) {
        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (_: ActivityNotFoundException) {
            android.widget.Toast.makeText(context, R.string.no_browser, android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    ModalDrawerSheet(drawerState, Modifier.widthIn(max = 320.dp)) {
        BoxWithConstraints(Modifier.fillMaxHeight()) {
            val height = maxHeight
            Column(Modifier.verticalScroll(rememberScrollState()).heightIn(min = height).padding(16.dp)) {
                Text(stringResource(R.string.app_name), Modifier.padding(12.dp), style = MaterialTheme.typography.headlineSmall)
                NavigationDrawerItem({ Text(stringResource(R.string.settings_title)) }, false, { onNavigate(settings) }, icon = { Icon(Icons.Default.Settings, null) })
                NavigationDrawerItem({ Text(stringResource(R.string.backup_title)) }, false, { onNavigate(backup) }, icon = { Icon(Icons.Default.Share, null) })
                NavigationDrawerItem({ Text(stringResource(R.string.appearance_title)) }, false, { onNavigate(appearance) }, icon = { Icon(Icons.Default.Star, null) })
                NavigationDrawerItem({ Text(stringResource(R.string.project_support)) }, false,
                    { open("https://github.com/thekami-co/KamiAuth/issues") }, icon = { Icon(Icons.Default.Info, null) })
                Spacer(Modifier.weight(1f))
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                TextButton({ open("https://github.com/thekami-co/KamiAuth") }) { Text(stringResource(R.string.project_github)) }
                TextButton({ open("https://www.thekami.tech") }) { Text(stringResource(R.string.project_website)) }
                Text(stringResource(R.string.made_by_version, version), Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
