package com.auth.thekami.ui.lock

import android.os.SystemClock
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.repeatOnLifecycle
import com.auth.thekami.R
import com.auth.thekami.lock.BiometricAuthenticator
import com.auth.thekami.lock.ProtectedPasswordVerifier
import com.auth.thekami.settings.*
import com.auth.thekami.ui.components.LocalTouch
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.*

@HiltViewModel
internal class PinViewModel @Inject constructor(private val repository: AppSettingsRepository,
    private val verifier: ProtectedPasswordVerifier) : ViewModel() {
    suspend fun deadline(expected: String) = repository.pinDeadline(expected)

    suspend fun verify(expected: String, pin: String?): Long {
        if (pin != null) {
            val wait = repository.reservePinAttempt(expected)
            if (wait > 0) return wait
            if (!withContext(Dispatchers.Default) { verifier.matchesPin(pin, expected) }) return -1
        }
        repository.pinVerified(expected, biometric = pin == null)
        return 0
    }
}

@Composable
internal fun PinDialog(cancel: () -> Unit, content: @Composable () -> Unit) {
    Dialog(cancel, properties = DialogProperties(usePlatformDefaultWidth = false, securePolicy = SecureFlagPolicy.SecureOn)) {
        Surface(Modifier.fillMaxSize()) { content() }
    }
}

@Composable
internal fun CreatePin(cancel: () -> Unit, save: (String) -> Unit) {
    val feedback = LocalTouch.current
    var length by remember { mutableIntStateOf(6) }
    var first by remember { mutableStateOf<String?>(null) }
    var mismatch by remember { mutableStateOf(false) }
    LifecycleStartEffect(Unit) { onStopOrDispose { first = null; mismatch = false } }
    PinDialog(cancel) {
        key(first != null, length) {
            PinPad(stringResource(if (first == null) R.string.create_pin else R.string.confirm_pin), length,
                if (mismatch) stringResource(R.string.pin_mismatch) else null, false, false, null, cancel,
                action = if (first == null) stringResource(R.string.pin_length, 10 - length) else stringResource(R.string.pin_restart),
                onAction = { if (first == null) length = 10 - length else first = null; mismatch = false }) { pin ->
                when {
                    first == null -> { first = pin; mismatch = false }
                    first == pin -> save(pin)
                    else -> { first = null; mismatch = true; feedback.rejected() }
                }
            }
        }
    }
}

@Composable
internal fun PinGate(settings: AppSettings, cancel: (() -> Unit)? = null,
                     vm: PinViewModel = hiltViewModel(), verified: () -> Unit) {
    val activity = LocalContext.current as? FragmentActivity
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val feedback = LocalTouch.current
    val currentVerified by rememberUpdatedState(verified)
    val interrupted = stringResource(R.string.pin_interrupted)
    var help by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var success by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var remaining by remember(settings.passwordVerifier) { mutableLongStateOf(0L) }
    val context = LocalContext.current
    LaunchedEffect(settings.passwordVerifier, lifecycle, busy, attempt) {
        if (busy) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            try {
                val until = vm.deadline(requireNotNull(settings.passwordVerifier))
                while (true) {
                    val now = SystemClock.elapsedRealtime()
                    remaining = PinRetry.secondsLeft(until, now)
                    if (remaining == 0L) break
                    error = null
                    delay((until - now - 1) % 1000 + 1)
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { error = context.getString(R.string.transfer_unlock_failed) }
        }
    }
    val biometric = remember(activity, settings.pinBiometric) {
        settings.pinBiometric && activity != null && LockMethod.BIOMETRIC in BiometricAuthenticator.available(activity)
    }
    fun check(pin: String?) {
        if (busy || success || (pin == null && !biometric) || (pin != null && remaining > 0)) return
        busy = true
        error = null
        scope.launch {
            try {
                val result = vm.verify(requireNotNull(settings.passwordVerifier), pin)
                when {
                    result < 0 -> {
                        error = context.getString(R.string.pin_wrong)
                        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) feedback.rejected()
                    }
                    result > 0 -> remaining = PinRetry.secondsLeft(result, SystemClock.elapsedRealtime())
                    lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) -> {
                        success = true
                        delay(150)
                        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                            if (cancel != null) feedback.success() // MainActivity handles the app unlock.
                            currentVerified()
                        }
                        else error = interrupted
                    }
                    else -> error = interrupted
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { error = context.getString(R.string.transfer_unlock_failed) }
            finally { attempt++; busy = false; success = false }
        }
    }
    fun prompt() {
        if (activity == null || !biometric || busy) return
        help = false
        BiometricAuthenticator.prompt(activity, LockMethod.BIOMETRIC) { ok, message ->
            scope.launch { if (ok) check(null) else error = message }
        }
    }
    PinPad(stringResource(if (cancel == null) R.string.app_locked else R.string.enter_pin), settings.pinLength,
        error, busy, success, if (biometric) ::prompt else null, cancel,
        stringResource(R.string.forgot_pin), { help = true }, remaining, attempt, ::check)
    if (help) AlertDialog(onDismissRequest = { help = false }, title = { Text(stringResource(R.string.pin_help)) },
        text = { Text(stringResource(if (biometric) R.string.pin_bio_help else R.string.pin_backup_help)) },
        confirmButton = { TextButton({ help = false }) { Text(stringResource(android.R.string.ok)) } },
        dismissButton = { if (biometric) TextButton(::prompt) { Text(stringResource(R.string.pin_bio)) } })
}

@Composable
private fun PinPad(title: String, length: Int, error: String?, busy: Boolean, success: Boolean,
                   biometric: (() -> Unit)?, cancel: (() -> Unit)?, action: String, onAction: () -> Unit,
                   remaining: Long = 0L, attempt: Int = 0, submit: (String) -> Unit) {
    // A fast retry can finish between frames without ever drawing the busy state.
    var digits by remember(attempt) { mutableStateOf("") }
    val shake = remember { Animatable(0f) }
    LifecycleStartEffect(attempt) { onStopOrDispose { digits = "" } }
    val showError = error != null && digits.isEmpty() && remaining == 0L
    LaunchedEffect(attempt, showError, busy) {
        shake.snapTo(0f)
        if (!busy && showError) {
            shake.animateTo(0f, keyframes { durationMillis = 210; -5f at 40; 4f at 92; -2f at 150 })
        }
    }
    val feedback = LocalTouch.current
    fun input(key: PinKeyAction) {
        if (busy || success || remaining > 0 || digits.length >= length) return
        val next = key.applyTo(digits)
        if (next == digits) return
        feedback.keyPress()
        digits = next
        if (digits.length == length) submit(digits)
    }
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
        val split = maxWidth >= 540.dp && maxHeight < 540.dp
        val compact = maxHeight < 590.dp
        val gap = if (compact) 6.dp else 12.dp
        val available = if (split) maxHeight - 24.dp else maxHeight - (if (compact) 238.dp else 286.dp)
        val keyHeight = ((available - gap * 3) / 4).coerceIn(48.dp, 76.dp)
        val header: @Composable () -> Unit = {
            LockBadge(success, compact, biometric, enabled = !busy && !success)
            Spacer(Modifier.height(if (compact) 8.dp else 16.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() })
            val status = stringResource(R.string.pin_progress, digits.length, length)
            Row(Modifier.height(if (compact) 36.dp else 48.dp).graphicsLayer { translationX = shake.value.dp.toPx() }
                .semantics { stateDescription = status }, horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                repeat(length) { i -> PinDot(i < digits.length, showError) }
            }
            val message = when {
                remaining > 0 -> stringResource(R.string.pin_wait, remaining)
                showError -> error.orEmpty()
                else -> stringResource(R.string.pin_hint, length)
            }
            Text(message, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, minLines = 2,
                color = if (showError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { if (showError) liveRegion = LiveRegionMode.Polite })
        }
        val actions: @Composable () -> Unit = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (cancel != null) TextButton(cancel, enabled = !busy) { Text(stringResource(R.string.cancel_account_action)) }
                TextButton({ digits = ""; onAction() }, enabled = !busy) { Text(action) }
            }
        }
        val pad: @Composable () -> Unit = {
            Column(Modifier.widthIn(max = 320.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
                repeat(4) { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        repeat(3) { col ->
                            val key = PinKeyAction.entries[row * 3 + col]
                            val cell = Modifier.weight(1f).heightIn(min = keyHeight)
                            val bioKey = key == PinKeyAction.BIOMETRIC
                            if (bioKey && biometric == null) Spacer(cell)
                            else PinKey(key, cell, enabled = !busy && !success && (bioKey ||
                                remaining == 0L && digits.length < length && (key != PinKeyAction.DELETE || digits.isNotEmpty())),
                                waiting = remaining > 0 && !bioKey,
                                clear = { digits = ""; feedback.keyPress() },
                                click = { if (bioKey) biometric?.invoke() else input(key) })
                        }
                    }
                }
            }
        }
        if (split) {
            Row(Modifier.widthIn(max = 680.dp).fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    header(); actions()
                }
                Box(Modifier.weight(1f).verticalScroll(rememberScrollState())) { pad() }
            }
        } else {
            Column(Modifier.widthIn(max = 368.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                header()
                Spacer(Modifier.height(if (compact) 4.dp else 16.dp))
                pad()
                Spacer(Modifier.height(if (compact) 4.dp else 14.dp))
                actions()
            }
        }
    }
}

@Composable
private fun PinDot(filled: Boolean, error: Boolean) {
    val amount by animateFloatAsState(if (filled) 1f else 0f, tween(100), label = "PIN fill")
    val colors = MaterialTheme.colorScheme
    Canvas(Modifier.size(14.dp)) {
        val ink = if (error) colors.error else colors.primary
        drawCircle(if (error) ink else colors.outline, radius = 5.dp.toPx(),
            style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
        if (amount > 0f) drawCircle(ink, radius = 6.5.dp.toPx() * amount)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PinKey(key: PinKeyAction, modifier: Modifier, enabled: Boolean, waiting: Boolean, clear: () -> Unit, click: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .95f else 1f, tween(if (pressed) 65 else 120), label = "PIN press")
    val colors = MaterialTheme.colorScheme
    val background = when (key) {
        PinKeyAction.BIOMETRIC -> colors.primaryContainer
        PinKeyAction.DELETE -> colors.surfaceContainerLow
        else -> colors.surfaceContainerHigh
    }
    Box(modifier.graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (waiting) .48f else 1f }
        .clip(CircleShape).background(background).combinedClickable(interactionSource = source,
            indication = LocalIndication.current, role = Role.Button, enabled = enabled,
            onLongClick = if (key == PinKeyAction.DELETE) clear else null, onClick = click), contentAlignment = Alignment.Center) {
        when (key) {
            PinKeyAction.BIOMETRIC -> Icon(painterResource(R.drawable.ic_pin_bio), stringResource(R.string.pin_bio), Modifier.size(30.dp), tint = colors.onPrimaryContainer)
            PinKeyAction.DELETE -> Icon(painterResource(R.drawable.ic_pin_delete), stringResource(R.string.pin_delete), Modifier.size(26.dp))
            else -> Text(key.digit, style = MaterialTheme.typography.headlineMedium)
        }
    }
}

@Composable
internal fun LockBadge(success: Boolean = false, compact: Boolean = false, biometric: (() -> Unit)? = null, enabled: Boolean = true) {
    val open by animateFloatAsState(if (success) 1f else 0f, tween(130), label = "Open lock")
    val colors = MaterialTheme.colorScheme
    val label = stringResource(R.string.pin_bio)
    val action = if (biometric == null) Modifier else Modifier.semantics { contentDescription = label }
        .clickable(enabled = enabled, role = Role.Button, onClick = biometric)
    Box(Modifier.size(if (compact) 48.dp else 64.dp).clip(CircleShape).background(colors.primaryContainer).then(action),
        contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize(.5f)) {
            val unit = size.width / 24f
            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(1.8f * unit, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            translateLock(unit, open, colors.onPrimaryContainer, stroke)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.translateLock(u: Float, open: Float,
    color: androidx.compose.ui.graphics.Color, stroke: androidx.compose.ui.graphics.drawscope.Stroke) {
    val shackle = androidx.compose.ui.graphics.Path().apply {
        moveTo(7*u, (11 - 5*open)*u)
        lineTo(7*u, (7 - 2*open)*u)
        cubicTo(7*u, -2*u*open, 17*u, -2*u*open, 17*u, (7 - 2*open)*u)
        lineTo(17*u, 11*u)
    }
    drawPath(shackle, color, style = stroke)
    drawRoundRect(color, androidx.compose.ui.geometry.Offset(4*u, 11*u), androidx.compose.ui.geometry.Size(16*u, 11*u),
        androidx.compose.ui.geometry.CornerRadius(3*u), style = stroke)
    drawCircle(color, 1.6f*u, androidx.compose.ui.geometry.Offset(12*u, 16.5f*u))
}
