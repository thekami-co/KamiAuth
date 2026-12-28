package com.auth.thekami.ui.about

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.auth.thekami.R
import com.auth.thekami.ui.components.*
import com.auth.thekami.updates.openPublicPage

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutScreen(onNavigateUp: () -> Unit, onCredits: () -> Unit) {
    val context = LocalContext.current
    val touch = LocalTouch.current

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
        IndexRow(R.string.credit_title, onCredits) {
            Icon(painterResource(R.drawable.ic_support_handshake), null)
        }
        FlowRow(Modifier.fillMaxWidth().padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, androidx.compose.ui.Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TheKamiSocialLinks.forEach { link ->
                FilledTonalIconButton(onClick = { touch.tick(); context.openPublicPage(link.url) },
                    modifier = Modifier.size(48.dp)) {
                    Icon(painterResource(link.icon), link.label, Modifier.size(22.dp))
                }
            }
        }
    }
}
