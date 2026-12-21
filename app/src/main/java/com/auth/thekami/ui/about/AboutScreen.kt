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
    fun project() { if (!open(ProjectUrl)) Toast.makeText(context, "No browser available", Toast.LENGTH_SHORT).show() }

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
        SectionHeading("Project and privacy")
        ActionRow("Privacy information", "How the local vault and exports handle your data", Icons.Default.Lock) { dialog = "Privacy information" }
        ActionRow("Third-party licenses and credits", "Open-source acknowledgements", Icons.Default.Info) { dialog = "Third-party licenses and credits" }
        ActionRow("GitHub project", "Source code, releases and community feedback", Icons.Default.Info, action = ::project)
        if (playInstall) ActionRow("Rate on Google Play", "Opens the Play Store listing", null) {
            if (!open("market://details?id=${context.packageName}", "com.android.vending")) project()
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
