package com.auth.thekami.ui.about

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.auth.thekami.R
import com.auth.thekami.ui.components.PreferenceDivider
import com.auth.thekami.ui.components.PreferenceGroup
import com.auth.thekami.ui.components.PreferenceLink
import com.auth.thekami.ui.components.VaultPage

@Composable
internal fun SupportScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    fun open(url: String) {
        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (_: ActivityNotFoundException) { Toast.makeText(context, "No app can open this link", Toast.LENGTH_SHORT).show() }
    }
    fun email(address: String) {
        try { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", address, null))) }
        catch (_: ActivityNotFoundException) { Toast.makeText(context, "No email app available", Toast.LENGTH_SHORT).show() }
    }
    fun openSupportPage(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.support_browser_unavailable, Toast.LENGTH_SHORT).show()
        }
    }
    VaultPage("Support", onBack) {
        PreferenceGroup("Project help") {
            PreferenceLink("Issues and suggestions", "Search or open an issue on GitHub", icon = { Icon(Icons.Default.Info, null) }) {
                open("$ProjectUrl/issues")
            }
            PreferenceDivider()
            PreferenceLink("GitHub repository", "Project source and documentation") { open(ProjectUrl) }
            PreferenceDivider()
            PreferenceLink("Discord community", "Join TheKami’s community") { open(DiscordUrl) }
        }
        PreferenceGroup("Email TheKami", "Never share OTP codes, setup keys, or vault exports when asking for help.") {
            PreferenceLink("Android support", "android@thekami.tech") { email("android@thekami.tech") }
            PreferenceDivider()
            PreferenceLink("General inquiries", "info@thekami.tech") { email("info@thekami.tech") }
        }
        PreferenceGroup("Support development") {
            PreferenceLink(
                stringResource(R.string.support_this_app),
                stringResource(R.string.support_this_app_description),
                icon = { Icon(painterResource(R.drawable.ic_support_handshake), contentDescription = null) },
            ) { openSupportPage(SupportKoriUrl) }
            PreferenceDivider()
            PreferenceLink(
                stringResource(R.string.more_ways_to_support),
                stringResource(R.string.more_ways_to_support_description),
                icon = { Icon(painterResource(R.drawable.ic_support_external_link), contentDescription = null) },
            ) { openSupportPage(SupportGuideUrl) }
        }
    }
}
