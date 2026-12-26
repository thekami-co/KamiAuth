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

@Composable
internal fun SupportPreferences() {
    val context = LocalContext.current
    fun open(url: String) {
        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (_: ActivityNotFoundException) { Toast.makeText(context, R.string.no_link_app, Toast.LENGTH_SHORT).show() }
    }
    fun email(address: String) {
        try { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", address, null))) }
        catch (_: ActivityNotFoundException) { Toast.makeText(context, R.string.no_email_app, Toast.LENGTH_SHORT).show() }
    }
    fun openSupportPage(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.support_browser_unavailable, Toast.LENGTH_SHORT).show()
        }
    }
    PreferenceGroup(stringResource(R.string.support_group), stringResource(R.string.support_safety)) {
        PreferenceLink(stringResource(R.string.report_issue), icon = { Icon(Icons.Default.Info, null) }) {
            open("$ProjectUrl/issues")
        }
        PreferenceDivider()
        PreferenceLink(stringResource(R.string.contact_android), "android@thekami.tech") { email("android@thekami.tech") }
        PreferenceDivider()
        PreferenceLink(stringResource(R.string.contact_general), "info@thekami.tech") { email("info@thekami.tech") }
    }
    PreferenceGroup(stringResource(R.string.contribute_title)) {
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
