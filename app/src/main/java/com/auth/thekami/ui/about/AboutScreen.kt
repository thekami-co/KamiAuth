package com.auth.thekami.ui.about

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import com.auth.thekami.ui.components.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private data class AboutLink(val label: String, val url: String)

private val ABOUT_LINKS = listOf(
    AboutLink("Website", "https://www.thekami.tech"),
    AboutLink("Project on GitHub", "https://github.com/thekami-co/KamiAuth"),
    AboutLink("LinkedIn", "https://www.linkedin.com/company/thekami"),
    AboutLink("Discord", "https://www.thekami.tech/discord/")
)


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onNavigateUp: () -> Unit) {
    val context = LocalContext.current
    var notices by remember { mutableStateOf(false) }
    val version = remember(context) { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }

    Scaffold(
        topBar = { VaultBar("About", onNavigateUp) }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = PageWidth).fillMaxSize()
                .verticalScroll(rememberScrollState()).padding(PageGutter)
        ) {
            Text(
                text = "KamiAuth",
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Version $version · TheKami",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SectionHeading("Your privacy", "Codes are generated locally. No login or syncing is required. Files go to the document provider you select. A cloud provider may upload the file.")
            TextButton({ notices = true }) { Text("Open-source notices") }
            SectionHeading("Project links", "These links open outside KamiAuth.")

            ABOUT_LINKS.forEach { link ->
                Text(
                    text = link.label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.url)))
                            } catch (_: android.content.ActivityNotFoundException) {
                                android.widget.Toast.makeText(context, "No browser available", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                        .padding(vertical = 12.dp)
                )
            }

        }
        }
    }
    if (notices) {
        val text = remember { context.assets.open("third_party_notices.txt").bufferedReader().use { it.readText() } }
        AlertDialog(onDismissRequest = { notices = false }, title = { Text("Open-source notices") },
            text = { Text(text, Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton({ notices = false }) { Text("Done") } })
    }
}
