package com.auth.thekami.ui.about

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.unit.dp
import com.auth.thekami.R
import com.auth.thekami.ui.components.*

@Suppress("DEPRECATION")
@Composable
fun AboutScreen(onNavigateUp: () -> Unit) {
    val context = LocalContext.current
    var dialog by remember { mutableStateOf<Int?>(null) }
    val info = remember(context) { context.packageManager.getPackageInfo(context.packageName, 0) }
    val versionCode = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
    val playInstall = remember(context) {
        runCatching {
            val manager = context.packageManager
            if (Build.VERSION.SDK_INT >= 30) manager.getInstallSourceInfo(context.packageName).installingPackageName
            else manager.getInstallerPackageName(context.packageName)
        }.getOrNull() == "com.android.vending"
    }
    fun open(uri: String, target: String? = null): Boolean = try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)).apply { if (target != null) setPackage(target) })
        true
    } catch (_: ActivityNotFoundException) { false }
    fun openExternal(url: String) {
        if (!open(url)) Toast.makeText(context, R.string.no_link_app, Toast.LENGTH_SHORT).show()
    }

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
        PreferenceGroup(stringResource(R.string.project_group)) {
            PreferenceLink(stringResource(R.string.privacy_info), stringResource(R.string.privacy_details), icon = { Icon(Icons.Default.Lock, null) }) { dialog = R.string.privacy_info }
            PreferenceDivider()
            PreferenceLink(stringResource(R.string.credit_title), stringResource(R.string.credit_hint)) { dialog = R.string.credit_title }
            PreferenceDivider()
            PreferenceLink(stringResource(R.string.github_title), stringResource(R.string.github_hint), icon = { Icon(Icons.Default.Info, null) }) { openExternal(ProjectUrl) }
            if (playInstall) {
                PreferenceDivider()
                PreferenceLink(stringResource(R.string.rate_app), stringResource(R.string.rate_hint)) {
                    if (!open("market://details?id=${context.packageName}", "com.android.vending")) openExternal(ProjectUrl)
                }
            }
        }
        SupportPreferences()
        PreferenceGroup(stringResource(R.string.social_links)) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.SpaceEvenly) {
                TheKamiSocialLinks.forEach { link ->
                    val icon = when (link.label) {
                        "GitHub" -> R.drawable.ic_brand_github
                        "Discord" -> R.drawable.ic_brand_discord
                        "Instagram" -> R.drawable.ic_brand_instagram
                        "Facebook" -> R.drawable.ic_brand_facebook
                        else -> null
                    }
                    IconButton({ openExternal(link.url) }, Modifier.size(48.dp).semantics {
                        contentDescription = "${link.label}, ${link.handle}"
                    }) {
                        if (icon != null) Icon(painterResource(icon), null, Modifier.size(24.dp))
                        else Text(if (link.label == "YouTube") "YT" else link.label, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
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
