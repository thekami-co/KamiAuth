package com.auth.thekami.ui.otplist

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.os.PersistableBundle
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.lerp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected as isSelected
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.auth.thekami.R
import com.auth.thekami.icons.AccountIcon
import com.auth.thekami.settings.AccountAppearance
import com.auth.thekami.settings.AccountDensity
import com.auth.thekami.settings.AccountIdentity
import com.auth.thekami.ui.components.IssuerBrand
import tech.thekami.kamiauth.otp.*

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun AccountCard(id: String, entry: OtpAuthUri, viewModel: OtpListViewModel, appearance: AccountAppearance,
                         showUsername: Boolean, logoDomain: String, copyHaptics: Boolean = false,
                         onCopied: () -> Unit = {}, onActions: (() -> Unit)? = null,
                         pinned: Boolean = false, selected: Boolean = false, distinguish: Boolean = false, onSelect: (() -> Unit)? = null) {
    val now = if (entry.type == OtpType.TOTP) {
        viewModel.seconds.collectAsStateWithLifecycle(initialValue = System.currentTimeMillis() / 1000).value
    } else 0L
    val window = if (entry.type == OtpType.TOTP) OtpWindow.at(now, entry.period) else null
    val current = remember(entry, window?.index) {
        (viewModel.codes.generate(entry, now) as? OtpResult.Success)?.value?.value
    }
    val next = remember(entry, window?.index, appearance.showNext, appearance.showCurrent) {
        if (appearance.showCurrent && appearance.showNext && window != null) {
            (viewModel.codes.generate(entry, window.nextTimestamp) as? OtpResult.Success)?.value?.value
        } else null
    }
    val context = LocalContext.current
    val view = LocalView.current
    val copy: () -> Unit = copyCode@{
        // A tap can land after rollover but before the next rendered clock tick.
        val code = (viewModel.codes.generate(entry) as? OtpResult.Success)?.value?.value
        if (code == null) {
            Toast.makeText(context, R.string.code_unavailable, Toast.LENGTH_SHORT).show()
            return@copyCode
        }
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        if (clipboard != null) {
            val clip = ClipData.newPlainText(context.getString(R.string.current_code), code)
            clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
            try {
                clipboard.setPrimaryClip(clip)
            } catch (_: SecurityException) {
                Toast.makeText(context, R.string.clipboard_unavailable, Toast.LENGTH_SHORT).show()
                return@copyCode
            }
            if (copyHaptics) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            // Android 13+ already confirms the copy in the system clipboard overlay.
            if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, R.string.code_copied, Toast.LENGTH_SHORT).show()
            onCopied()
        } else Toast.makeText(context, R.string.clipboard_unavailable, Toast.LENGTH_SHORT).show()
    }
    val issuer = entry.issuer?.trim()?.takeIf { it.isNotEmpty() }
    val title = accountLabel(issuer, entry.accountName, showUsername, stringResource(R.string.hidden_account_label, id.take(6)), distinguish)
    val username = entry.accountName.takeIf { showUsername && issuer != null && it.isNotBlank() && it != title }
    val minimumHeight = when (appearance.density) {
        AccountDensity.COMPACT -> 106.dp
        AccountDensity.COMFORTABLE -> 144.dp
        AccountDensity.SPACIOUS -> 164.dp
    }
    val compact = appearance.density == AccountDensity.COMPACT
    val colors = MaterialTheme.colorScheme
    // Animate only the interaction. A theme change must update text and fill together.
    val selection by animateFloatAsState(if (selected) 1f else 0f, tween(180), label = "Account selection")
    val shape = RoundedCornerShape((8 + 10 * selection).dp)
    val fill = lerp(colors.surfaceContainer, colors.secondaryContainer, selection)
    Surface(Modifier.fillMaxWidth().clip(shape).semantics { if (onSelect != null) isSelected = selected }.combinedClickable(
        enabled = current != null || onActions != null, onClickLabel = stringResource(if (onSelect == null) R.string.copy_current_code else R.string.toggle_selection),
        onLongClickLabel = stringResource(R.string.account_actions), onLongClick = onActions, onClick = onSelect ?: copy
    ), shape = shape, color = fill, border = if (selected) BorderStroke(2.dp, colors.primary) else null) {
        Box {
            if (window != null) CycleEdge(window.secondsRemaining, entry.period, window.index)
            Column(Modifier.fillMaxWidth().heightIn(min = minimumHeight).padding(horizontal = 16.dp,
                vertical = if (compact) 10.dp else 18.dp), verticalArrangement = Arrangement.Center) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    if (onSelect != null || pinned) {
                        if (selected) Icon(painterResource(R.drawable.ic_circle_check), null, Modifier.size(22.dp), tint = colors.primary)
                        else if (onSelect != null) Box(Modifier.size(22.dp).border(1.5.dp, colors.outline, CircleShape))
                        else Icon(painterResource(R.drawable.ic_account_pin), stringResource(R.string.pinned), Modifier.size(20.dp), tint = colors.primary)
                        Spacer(Modifier.width(8.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(title, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (username != null) Text(username, style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (appearance.identity != AccountIdentity.NAME) {
                        Spacer(Modifier.width(12.dp))
                        val size = if (appearance.identity == AccountIdentity.LOGO) 26.dp else 21.dp
                        AccountIcon(id, issuer, entry.accountName, size, logoDomain) {
                            IssuerMark(issuer, entry.accountName, title, size)
                        }
                    }
                }
                Spacer(Modifier.height(if (compact) 4.dp else 8.dp))
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val digits = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum",
                        textDirection = TextDirection.Ltr, letterSpacing = .6.sp)
                    if (current == null) Text(stringResource(R.string.code_unavailable)) else Text(
                        if (appearance.showCurrent) grouped(current) else grouped("•".repeat(current.length)),
                        Modifier.align(Alignment.Bottom), style = digits, fontWeight = FontWeight.Medium)
                    if (next != null) Column(Modifier.align(Alignment.Bottom).padding(start = 12.dp),
                        horizontalAlignment = Alignment.End) {
                        Text(stringResource(R.string.next_otp_label), style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant)
                        Text(grouped(next), style = digits.copy(fontSize = 18.sp, lineHeight = 25.sp), color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun IssuerMark(issuer: String?, name: String, title: String, size: Dp) {
    val brand = remember(issuer, name) { IssuerBrand.match(issuer, name) }
    val colors = MaterialTheme.colorScheme
    if (brand != null) {
        Icon(painterResource(brand.drawable), null, Modifier.size(size),
            tint = if (brand.useOriginalColor) Color.Unspecified else colors.onSurface)
    } else {
        val initial = remember(title) {
            val letter = title.codePoints().filter { Character.isLetter(it) }.findFirst()
            if (letter.isPresent) String(Character.toChars(Character.toUpperCase(letter.asInt))) else "?"
        }
        Box(Modifier.size(size).background(colors.secondaryContainer, CircleShape).clearAndSetSemantics { },
            contentAlignment = Alignment.Center) {
            Text(initial, style = MaterialTheme.typography.labelMedium, color = colors.onSecondaryContainer, maxLines = 1)
        }
    }
}

@Composable
private fun CycleEdge(seconds: Long, period: Long, windowIndex: Long) {
    val description = pluralStringResource(R.plurals.otp_seconds_left, seconds.toInt(), seconds)
    val progress = remember(period) { Animatable(seconds.toFloat() / period) }
    val colors = MaterialTheme.colorScheme
    val expiry by animateFloatAsState(if (seconds <= 5) 1f else 0f, tween(160), label = "Expiry")
    LaunchedEffect(seconds, period, windowIndex) {
        val left = 1000L - Math.floorMod(System.currentTimeMillis(), 1000L)
        val end = (seconds - 1).toFloat() / period
        progress.snapTo(end + left / 1000f / period)
        progress.animateTo(end, tween(left.toInt(), easing = LinearEasing))
    }
    Canvas(Modifier.fillMaxWidth().height(3.dp).clearAndSetSemantics { contentDescription = description }) {
        drawRect(lerp(colors.primary, colors.error, expiry), size = Size(size.width * progress.value, size.height))
    }
}

private fun grouped(code: String) = code.chunked((code.length + 1) / 2).joinToString(" ")
