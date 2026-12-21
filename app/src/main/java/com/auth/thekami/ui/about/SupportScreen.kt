package com.auth.thekami.ui.about

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.auth.thekami.ui.components.ActionRow
import com.auth.thekami.ui.components.SectionHeading
import com.auth.thekami.ui.components.VaultPage

internal const val ProjectUrl = "https://github.com/thekami-co/KamiAuth"

@Composable
internal fun SupportScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    fun open(url: String) {
        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (_: ActivityNotFoundException) { Toast.makeText(context, "No browser available", Toast.LENGTH_SHORT).show() }
    }
    VaultPage("Support", onBack) {
        SectionHeading("Project help", "Never include OTP codes, setup keys, or vault exports in a public issue.")
        ActionRow("Issues and suggestions", "Search or open an issue on GitHub", Icons.Default.Info) { open("$ProjectUrl/issues") }
        ActionRow("GitHub repository", "View the project and its documentation", null) { open(ProjectUrl) }
    }
}
