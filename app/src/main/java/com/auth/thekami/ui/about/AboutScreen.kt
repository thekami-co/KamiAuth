package com.auth.thekami.ui.about

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.unit.dp
import com.auth.thekami.R
import com.auth.thekami.ui.components.*
import com.auth.thekami.ui.onboarding.OnboardingScreen
import com.auth.thekami.ui.settings.IndexRow
import com.auth.thekami.updates.openPublicPage

@Suppress("DEPRECATION")
@Composable
fun AboutScreen(onNavigateUp: () -> Unit) {
    val context = LocalContext.current
    var tour by rememberSaveable { mutableStateOf(false) }
    if (tour) {
        BackHandler { tour = false }
        OnboardingScreen(onImport = {}, onScan = {}, onFinish = { tour = false }, busy = false, error = null, replay = true)
        return
    }
    var dialog by remember { mutableStateOf<Int?>(null) }
    val info = remember(context) { context.packageManager.getPackageInfo(context.packageName, 0) }
    val versionCode = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()

    VaultPage(stringResource(R.string.title_about), onNavigateUp) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer) {
                    Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(58.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
                    Text(stringResource(R.string.version_build, info.versionName.orEmpty(), versionCode), style = MaterialTheme.typography.bodyMedium)
                    Text(stringResource(R.string.made_by), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        IndexRow(R.string.github_title, { context.openPublicPage(ProjectUrl) }) {
            Icon(painterResource(R.drawable.ic_brand_github), null)
        }
        PreferenceGroup(stringResource(R.string.project_group)) {
            PreferenceLink(stringResource(R.string.replay_welcome)) { tour = true }
            PreferenceDivider()
            PreferenceLink(stringResource(R.string.privacy_info), stringResource(R.string.privacy_details), icon = { Icon(Icons.Default.Lock, null) }) { dialog = R.string.privacy_info }
            PreferenceDivider()
            PreferenceLink(stringResource(R.string.credit_title), stringResource(R.string.credit_hint)) { dialog = R.string.credit_title }
        }
    }
    dialog?.let { title ->
        val text = if (title == R.string.privacy_info) stringResource(R.string.privacy_text)
        else produceState("", context) {
            value = withContext(Dispatchers.IO) {
                try { context.assets.open("third_party_notices.txt").bufferedReader().use { it.readText() } }
                catch (_: java.io.IOException) { context.getString(R.string.credits_error) }
            }
        }.value
        AlertDialog({ dialog = null }, title = { Text(stringResource(title)) }, text = { Text(text, Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton({ dialog = null }) { Text(stringResource(R.string.done_action)) } })
    }
}
