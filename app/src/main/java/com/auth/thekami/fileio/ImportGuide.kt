package com.auth.thekami.fileio

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.auth.thekami.R
import com.auth.thekami.ui.components.*

private enum class Source(val title: String, val instructions: Int) {
    TEXT("OTP links (.txt)", R.string.guide_text),
    ENTE("Ente Auth", R.string.guide_ente),
    TWO_FAS("2FAS Authenticator", R.string.guide_twofas),
    AEGIS("Aegis Authenticator", R.string.guide_aegis),
    ANDOTP("andOTP", R.string.guide_andotp),
    BITWARDEN("Bitwarden", R.string.guide_bitwarden),
    GOOGLE("Google Authenticator", R.string.guide_google),
    PROTON("Proton Authenticator", R.string.guide_proton),
    FREEOTP("FreeOTP+", R.string.guide_freeotp),
    KAMI("KamiAuth", R.string.guide_kami)
}

@Composable
internal fun ImportGuide(onDismiss: () -> Unit, file: () -> Unit, encryptedAndOtp: () -> Unit, qr: (() -> Unit)?) {
    var selected by rememberSaveable { mutableStateOf<Source?>(null) }
    val current = selected
    VaultSheet(current?.title ?: stringResource(R.string.import_by_app),
        { if (current != null) selected = null else onDismiss() }) {
        if (current == null) {
            Source.entries.filter { it != Source.GOOGLE || qr != null }.forEach { source ->
                PreferenceLink(source.title) { selected = source }
            }
        } else {
            Text(stringResource(current.instructions), Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (current == Source.GOOGLE && qr != null) {
                Button(qr, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.qr_sources)) }
            } else {
                Button(file, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.choose_file)) }
                if (current == Source.ANDOTP) OutlinedButton(encryptedAndOtp, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(stringResource(R.string.encrypted_andotp))
                }
            }
        }
    }
}
