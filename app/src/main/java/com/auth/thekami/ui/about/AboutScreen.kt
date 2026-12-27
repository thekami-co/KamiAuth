package com.auth.thekami.ui.about

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.auth.thekami.R
import com.auth.thekami.ui.components.*
import com.auth.thekami.updates.openPublicPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AboutScreen(onNavigateUp: () -> Unit) {
    val context = LocalContext.current
    var credits by rememberSaveable { mutableStateOf(false) }

    VaultPage(stringResource(R.string.title_about), onNavigateUp) {
        IndexRow(R.string.github_title, { context.openPublicPage(ProjectUrl) }) {
            Icon(painterResource(R.drawable.ic_brand_github), null)
        }
        IndexRow(R.string.privacy_policy, { context.openPublicPage(PrivacyPolicyUrl) }) {
            Icon(painterResource(R.drawable.ic_vault_shield), null)
        }
        IndexRow(R.string.terms_of_service, { context.openPublicPage(TermsUrl) }) {
            Icon(painterResource(R.drawable.ic_support_external_link), null)
        }
        PreferenceCard {
            PreferenceLink(stringResource(R.string.credit_title), stringResource(R.string.credit_hint)) { credits = true }
        }
    }
    if (credits) {
        val text by produceState("", context) {
            value = withContext(Dispatchers.IO) {
                try { context.assets.open("third_party_notices.txt").bufferedReader().use { it.readText() } }
                catch (_: java.io.IOException) { context.getString(R.string.credits_error) }
            }
        }
        AlertDialog({ credits = false }, title = { Text(stringResource(R.string.credit_title)) }, text = { Text(text, Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton({ credits = false }) { Text(stringResource(R.string.done_action)) } })
    }
}
