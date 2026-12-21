package com.auth.thekami.ui.about

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.Image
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
import androidx.compose.ui.unit.dp
import com.auth.thekami.R
import com.auth.thekami.ui.components.*

@Suppress("DEPRECATION")
@Composable
fun AboutScreen(onNavigateUp: () -> Unit) {
    val context = LocalContext.current
    var dialog by remember { mutableStateOf<String?>(null) }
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
        if (!open(url)) Toast.makeText(context, "No app can open this link", Toast.LENGTH_SHORT).show()
    }

    VaultPage("About KamiAuth", onNavigateUp) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer) {
                    Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(58.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text("KamiAuth", style = MaterialTheme.typography.headlineSmall)
                    Text("Version ${info.versionName.orEmpty()} · Build $versionCode", style = MaterialTheme.typography.bodyMedium)
                    Text("Made by TheKami", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        PreferenceGroup("Project and privacy") {
            PreferenceLink("Privacy information", "How the vault and exports handle data", icon = { Icon(Icons.Default.Lock, null) }) { dialog = "Privacy information" }
            PreferenceDivider()
            PreferenceLink("Third-party licenses and credits", "Open-source acknowledgements") { dialog = "Third-party licenses and credits" }
            PreferenceDivider()
            PreferenceLink("KamiAuth on GitHub", "Source code, releases and issues", icon = { Icon(Icons.Default.Info, null) }) { openExternal(ProjectUrl) }
            if (playInstall) {
                PreferenceDivider()
                PreferenceLink("Rate on Google Play", "Open the Play Store listing") {
                    if (!open("market://details?id=${context.packageName}", "com.android.vending")) openExternal(ProjectUrl)
                }
            }
        }
        PreferenceGroup("Find TheKami online", "Links open outside KamiAuth.") {
            TheKamiSocialLinks.forEachIndexed { index, link ->
                if (index > 0) PreferenceDivider()
                PreferenceLink(link.label, link.handle) { openExternal(link.url) }
            }
        }
    }
    dialog?.let { title ->
        val text = if (title == "Privacy information")
            "KamiAuth does not require an account or a server. Setup keys are encrypted on this device and codes are generated locally. If you export accounts, the file goes to the document provider you choose, which may sync it. Plaintext exports and setup QR codes grant access to your OTP seeds; share them only deliberately."
        else remember(context) { context.assets.open("third_party_notices.txt").bufferedReader().use { it.readText() } }
        AlertDialog({ dialog = null }, title = { Text(title) }, text = { Text(text, Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton({ dialog = null }) { Text("Done") } })
    }
}
