package com.auth.thekami.ui.otplist

import android.content.ClipData
import android.content.ClipboardManager
import android.os.PersistableBundle
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AccountCard(entry: OtpAuthUri, viewModel: OtpListViewModel, appearance: AccountAppearance,
                         showUsername: Boolean, copyHaptics: Boolean = false,
                         onCopied: () -> Unit = {}, onActions: (() -> Unit)? = null) {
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
    val view = LocalView.current
    val copyLabel = stringResource(R.string.copy_current_code)
    val copy: () -> Unit = {
        // A tap at the boundary copies the code displayed on the card, not a hidden next code.
        if (current != null) {
            val clip = ClipData.newPlainText(context.getString(R.string.current_code), current)
            clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
            context.getSystemService(ClipboardManager::class.java)?.let {
                it.setPrimaryClip(clip)
                if (copyHaptics) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                Toast.makeText(context, R.string.code_copied, Toast.LENGTH_SHORT).show()
                onCopied()
            }
        }
    }
    val (verticalPadding, minimumHeight) = when (appearance.density) {
        AccountDensity.COMPACT -> 12.dp to 100.dp
        AccountDensity.COMFORTABLE -> 17.dp to 122.dp
        AccountDensity.SPACIOUS -> 23.dp to 140.dp
    }
    val shape = MaterialTheme.shapes.large
    Surface(Modifier.fillMaxWidth().clip(shape).combinedClickable(
        enabled = current != null || onActions != null, onClickLabel = copyLabel,
        onLongClickLabel = "Account actions", onLongClick = onActions, onClick = copy
    ), shape = shape, color = MaterialTheme.colorScheme.surfaceContainer) {
        Box {
            if (window != null) CycleEdge(window.nextTimestamp, entry.period, now)
            Row(Modifier.fillMaxWidth().heightIn(min = minimumHeight)
                .padding(horizontal = 16.dp, vertical = verticalPadding), horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val title = if (appearance.identity == AccountIdentity.LOGO && showUsername) entry.accountName else entry.issuer ?: entry.accountName
                    Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val alternate = if (title == entry.accountName) entry.issuer else entry.accountName
                    if (showUsername && alternate != null && alternate != title) Text(alternate, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    if (current == null) Text(stringResource(R.string.code_unavailable)) else Text(
                        if (appearance.showCurrent) grouped(current) else "•".repeat(current.length),
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.primary)
                }
                if (appearance.identity != AccountIdentity.NAME || next != null) {
                    Column(Modifier.widthIn(max = 104.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (appearance.identity != AccountIdentity.NAME) IssuerIcon(entry.issuer)
                        if (next != null) {
                            Text("Next", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(grouped(next), style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CycleEdge(next: Long, period: Long, tick: Long) {
    val progress = remember { Animatable(0f) }
    val color = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    LaunchedEffect(next, period, tick) {
        val millis = System.currentTimeMillis()
        val untilTick = 1000L - Math.floorMod(millis, 1000L)
        fun fraction(time: Long): Float {
            val remaining = (next - Math.floorDiv(time, 1000L)).toDouble() - Math.floorMod(time, 1000L) / 1000.0
            return (remaining / period).toFloat().coerceIn(0f, 1f)
        }
        progress.snapTo(fraction(millis))
        progress.animateTo(fraction(millis + untilTick), tween(untilTick.toInt(), easing = LinearEasing))
    }
    Canvas(Modifier.fillMaxWidth().height(2.dp)) { drawRect(color, size = Size(size.width * progress.value, size.height)) }
}

private fun grouped(code: String) = code.chunked((code.length + 1) / 2).joinToString(" ")
