package com.auth.thekami.ui.otplist

import android.content.ClipData
import android.content.ClipboardManager
import android.os.PersistableBundle
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.auth.thekami.R
import com.auth.thekami.settings.AccountAppearance
import com.auth.thekami.settings.AccountDensity
import com.auth.thekami.settings.AccountIdentity
import com.auth.thekami.ui.components.IssuerIcon
import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.otp.OtpResult
import tech.thekami.kamiauth.otp.OtpType
import tech.thekami.kamiauth.otp.OtpWindow

@Composable
internal fun AccountCard(entry: OtpAuthUri, viewModel: OtpListViewModel, appearance: AccountAppearance,
                         showUsername: Boolean, onDetails: (() -> Unit)? = null) {
    val now = if (entry.type == OtpType.TOTP) {
        viewModel.seconds.collectAsStateWithLifecycle(initialValue = System.currentTimeMillis() / 1000).value
    } else 0L
    val window = if (entry.type == OtpType.TOTP) OtpWindow.at(now, entry.period) else null
    val current = remember(entry, window?.index) {
        (viewModel.codes.generate(entry, now) as? OtpResult.Success)?.value?.value
    }
    val next = remember(entry, window?.index, appearance.showNext) {
        if (appearance.showNext && window != null) {
            (viewModel.codes.generate(entry, window.nextTimestamp) as? OtpResult.Success)?.value?.value
        } else null
    }
    val context = LocalContext.current
    val copyLabel = stringResource(R.string.copy_current_code)
    val copy: () -> Unit = {
        // A tap at the boundary copies the code displayed on the card, not a hidden next code.
        if (current != null) {
            val clip = ClipData.newPlainText(context.getString(R.string.current_code), current)
            clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
            context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
            Toast.makeText(context, R.string.code_copied, Toast.LENGTH_SHORT).show()
        }
    }
    val spacing = if (appearance.density == AccountDensity.COMPACT) 10.dp else 16.dp
    Card(onClick = copy, enabled = current != null,
        modifier = Modifier.fillMaxWidth().semantics { onClick(label = copyLabel, action = null) }) {
        Column(Modifier.fillMaxWidth().padding(spacing), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (appearance.identity != AccountIdentity.NAME) IssuerIcon(entry.issuer)
                Column(Modifier.weight(1f)) {
                    val title = if (appearance.identity == AccountIdentity.LOGO && (showUsername || entry.issuer == null))
                        entry.accountName else entry.issuer ?: entry.accountName
                    Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (showUsername && title != entry.accountName) {
                        Text(entry.accountName, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (onDetails != null) IconButton(onDetails) {
                    Icon(Icons.Default.MoreVert, stringResource(R.string.account_details_for, entry.accountName))
                }
            }
            if (current == null) Text(stringResource(R.string.code_unavailable))
            else {
                Text(if (appearance.showCurrent) grouped(current) else "•".repeat(current.length),
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.primary)
                if (next != null) Text(stringResource(R.string.next_code, grouped(next)),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (window != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LinearProgressIndicator(progress = { window.secondsRemaining.toFloat() / entry.period }, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.code_seconds_left, window.secondsRemaining), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

private fun grouped(code: String) = code.chunked((code.length + 1) / 2).joinToString(" ")
