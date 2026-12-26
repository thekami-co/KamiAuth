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
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.otp.OtpResult
import tech.thekami.kamiauth.otp.OtpType
import tech.thekami.kamiauth.otp.OtpWindow

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AccountCard(id: String, entry: OtpAuthUri, viewModel: OtpListViewModel, appearance: AccountAppearance,
                         showUsername: Boolean, copyHaptics: Boolean = false,
                         onCopied: () -> Unit = {}, onActions: (() -> Unit)? = null) {
    val now = if (entry.type == OtpType.TOTP) {
        viewModel.seconds.collectAsStateWithLifecycle(initialValue = System.currentTimeMillis() / 1000).value
    } else 0L
    val window = if (entry.type == OtpType.TOTP) OtpWindow.at(now, entry.period) else null
    val current = remember(entry, window?.index) {
        (viewModel.codes.generate(entry, now) as? OtpResult.Success)?.value?.value
    }
    // Only Home has account actions. Details keeps its existing presentation.
    val showNext = appearance.showNext && window != null &&
        (onActions == null || window.secondsRemaining <= 5L)
    val next = remember(entry, window?.index, showNext) {
        if (showNext && window != null) {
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
    val shape = RoundedCornerShape(20.dp)
    Surface(Modifier.fillMaxWidth().clip(shape).combinedClickable(
        enabled = current != null || onActions != null, onClickLabel = copyLabel,
        onLongClickLabel = stringResource(R.string.account_actions), onLongClick = onActions, onClick = copy
    ), shape = shape, color = MaterialTheme.colorScheme.surfaceContainer) {
        if (onActions != null) {
            HomeCardContent(id, entry, appearance, showUsername, current, next, window)
        } else {
            DetailsCardContent(id, entry, appearance, showUsername, current, next, window, now)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeCardContent(id: String, entry: OtpAuthUri, appearance: AccountAppearance, showUsername: Boolean,
                            current: String?, next: String?, window: OtpWindow?) {
    val issuer = entry.issuer?.trim()?.takeIf(String::isNotEmpty)
    val title = issuer ?: entry.accountName
    val username = entry.accountName.takeIf { showUsername && issuer != null && it.isNotBlank() && it != title }
    val minimumHeight = when (appearance.density) {
        AccountDensity.COMPACT -> 88.dp
        AccountDensity.COMFORTABLE -> 100.dp
        AccountDensity.SPACIOUS -> 120.dp
    }
    val compact = appearance.density == AccountDensity.COMPACT
    val logoSize = if (appearance.identity == AccountIdentity.LOGO) 42.dp else 36.dp
    val codeSize = if (compact || entry.digits > 8) 24.sp else 28.sp
    val density = LocalDensity.current
    val diameter = with(density) {
        (12.sp.toDp() * (entry.period.toString().length * .62f + 1.2f)).coerceAtLeast(36.dp)
    }
    val hasLogo = appearance.identity != AccountIdentity.NAME
    val logo: @Composable () -> Unit = {
        if (hasLogo) {
            Box(Modifier.size(logoSize).clip(RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                AccountIcon(id, issuer, entry.accountName, logoSize) {
                    HomeIssuerMark(issuer, entry.accountName, title, logoSize)
                }
            }
            Spacer(Modifier.width(14.dp))
        }
    }
    val identity: @Composable () -> Unit = {
        Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (username != null) Text(username, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    val timer: @Composable () -> Unit = {
        if (window != null) {
            Spacer(Modifier.width(12.dp))
            HomeCountdown(window.secondsRemaining, entry.period, diameter)
        }
    }
    val codes: @Composable () -> Unit = {
        FlowRow(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val aligned = Modifier.align(Alignment.CenterVertically)
            if (current == null) Text(stringResource(R.string.code_unavailable), aligned) else Text(
                if (appearance.showCurrent) grouped(current) else "•".repeat(current.length),
                modifier = aligned, fontWeight = FontWeight.SemiBold, fontSize = codeSize,
                style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum", letterSpacing = 1.sp),
                color = MaterialTheme.colorScheme.primary)
            if (next != null) Column(aligned) {
                Text(stringResource(R.string.next_otp_label), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(grouped(next), style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"))
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().animateContentSize(tween(180)).heightIn(min = minimumHeight)
        .padding(horizontal = 16.dp, vertical = if (compact) 6.dp else 10.dp), contentAlignment = Alignment.CenterStart) {
        // Keep the code aligned with its service unless the side columns would squeeze the digits.
        val sideSpace = (if (hasLogo) logoSize + 14.dp else 0.dp) + (if (window != null) diameter + 12.dp else 0.dp)
        val stacked = maxWidth - sideSpace < with(density) { codeSize.toDp() * (entry.digits * .65f + .55f) }
        Column {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                logo()
                Column(Modifier.weight(1f)) {
                    identity()
                    if (!stacked) codes()
                }
                timer()
            }
            if (stacked) codes()
        }
    }
}

@Composable
private fun HomeIssuerMark(issuer: String?, accountName: String, title: String, size: Dp) {
    val brand = remember(issuer, accountName) { IssuerBrand.match(issuer, accountName) }
    val colors = MaterialTheme.colorScheme
    if (brand != null) {
        Icon(painterResource(brand.drawable), contentDescription = null, modifier = Modifier.size(size),
            tint = if (brand.useOriginalColor) Color.Unspecified else colors.onSurface)
    } else {
        val initial = remember(title) {
            val letter = title.codePoints().filter { Character.isLetter(it) }.findFirst()
            if (letter.isPresent) String(Character.toChars(Character.toUpperCase(letter.asInt))) else "?"
        }
        val badgeSize = with(LocalDensity.current) { maxOf(size, 14.sp.toDp() * 1.6f) }
        Box(Modifier.size(badgeSize).background(colors.secondaryContainer, CircleShape).clearAndSetSemantics { },
            contentAlignment = Alignment.Center) {
            Text(initial, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold,
                color = colors.onSecondaryContainer, maxLines = 1)
        }
    }
}

@Composable
private fun DetailsCardContent(id: String, entry: OtpAuthUri, appearance: AccountAppearance, showUsername: Boolean,
                               current: String?, next: String?, window: OtpWindow?, now: Long) {
    val (verticalPadding, minimumHeight) = when (appearance.density) {
        AccountDensity.COMPACT -> 12.dp to 100.dp
        AccountDensity.COMFORTABLE -> 17.dp to 122.dp
        AccountDensity.SPACIOUS -> 23.dp to 140.dp
    }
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
                    if (appearance.identity != AccountIdentity.NAME) AccountIcon(id, entry.issuer, entry.accountName, 32.dp) {
                        HomeIssuerMark(entry.issuer, entry.accountName, entry.issuer?.ifBlank { null } ?: entry.accountName, 32.dp)
                    }
                    if (next != null) {
                        Text(stringResource(R.string.next_otp_label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(grouped(next), style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeCountdown(seconds: Long, period: Long, diameter: Dp) {
    val text = seconds.toString()
    val description = pluralStringResource(R.plurals.otp_seconds_left, seconds.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), seconds)
    val progress = remember(period) { Animatable(seconds.toFloat() / period) }
    LaunchedEffect(seconds, period) {
        val left = 1000L - Math.floorMod(System.currentTimeMillis(), 1000L)
        val end = (seconds - 1).toFloat() / period
        progress.snapTo(end + left / 1000f / period)
        progress.animateTo(end, tween(left.toInt(), easing = LinearEasing))
    }
    val colors = MaterialTheme.colorScheme
    val accent by animateColorAsState(if (seconds <= 5) colors.error else colors.primary, tween(200), label = "Expiry")
    Box(Modifier.size(diameter).clearAndSetSemantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = 2.5.dp.toPx()
            val inset = Offset(stroke / 2f, stroke / 2f)
            val bounds = Size(size.width - stroke, size.height - stroke)
            drawCircle(colors.outlineVariant, radius = bounds.minDimension / 2f, style = Stroke(stroke))
            drawArc(accent, startAngle = -90f, sweepAngle = 360f * progress.value, useCenter = false,
                topLeft = inset, size = bounds, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Text(text, style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.SemiBold, maxLines = 1)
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
