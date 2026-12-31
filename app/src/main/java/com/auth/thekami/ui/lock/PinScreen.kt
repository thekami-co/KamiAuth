package com.auth.thekami.ui.lock

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.ui.draw.scale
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
                    else -> { first = null; mismatch = true }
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
    var remaining by remember(settings.passwordVerifier) { mutableLongStateOf(0L) }
    val context = LocalContext.current
    LaunchedEffect(settings.passwordVerifier, lifecycle, busy) {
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
                    result < 0 -> error = context.getString(R.string.pin_wrong)
                    result > 0 -> remaining = PinRetry.secondsLeft(result, SystemClock.elapsedRealtime())
                    lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) -> {
                        success = true
                        feedback.success()
                        delay(230)
                        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) currentVerified()
                        else error = interrupted
                    }
                    else -> error = interrupted
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { error = context.getString(R.string.transfer_unlock_failed) }
            finally { busy = false; success = false }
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
        stringResource(R.string.forgot_pin), { help = true }, remaining, ::check)
    if (help) AlertDialog(onDismissRequest = { help = false }, title = { Text(stringResource(R.string.pin_help)) },
        text = { Text(stringResource(if (biometric) R.string.pin_bio_help else R.string.pin_backup_help)) },
        confirmButton = { TextButton({ help = false }) { Text(stringResource(android.R.string.ok)) } },
        dismissButton = { if (biometric) TextButton(::prompt) { Text(stringResource(R.string.pin_bio)) } })
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PinPad(title: String, length: Int, error: String?, busy: Boolean, success: Boolean,
                   biometric: (() -> Unit)?, cancel: (() -> Unit)?, action: String, onAction: () -> Unit,
                   remaining: Long = 0L, submit: (String) -> Unit) {
    var digits by remember { mutableStateOf("") }
    val shake = remember { Animatable(0f) }
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(220)) }
    LifecycleStartEffect(Unit) { onStopOrDispose { digits = "" } }
    LaunchedEffect(busy, error) {
        if (!busy && digits.length == length) digits = ""
        if (!busy && error != null) {
            try { shake.animateTo(0f, keyframes { durationMillis = 280; -9f at 45; 8f at 100; -5f at 160; 3f at 215 }) }
            finally { shake.snapTo(0f) }
        }
    }
    val feedback = LocalTouch.current
    val open by animateFloatAsState(if (success) 1f else 0f, tween(180), label = "Open lock")
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
        val compact = maxHeight < 620.dp
        Column(Modifier.widthIn(max = 360.dp).fillMaxWidth().graphicsLayer {
            alpha = enter.value; scaleX = .96f + .04f * enter.value; scaleY = scaleX
        }.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            val bioLabel = stringResource(R.string.pin_bio)
            val lock = if (biometric != null) Modifier.clip(CircleShape).semantics { contentDescription = bioLabel }.clickable(enabled = !busy,
                onClickLabel = bioLabel, role = Role.Button, onClick = biometric) else Modifier
            Box(lock.size(if (compact) 54.dp else 82.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center) {
                val color = MaterialTheme.colorScheme.onPrimaryContainer
                Canvas(Modifier.fillMaxSize(.52f)) {
                    val unit = size.width / 24f
                    val stroke = androidx.compose.ui.graphics.drawscope.Stroke(2f * unit, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    translateLock(unit, open, color, stroke)
                }
            }
            Spacer(Modifier.height(if (compact) 8.dp else 22.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            val status = stringResource(R.string.pin_progress, digits.length, length)
            Row(Modifier.height(48.dp).graphicsLayer { translationX = shake.value.dp.toPx() }.semantics { stateDescription = status },
                horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(length) { i ->
                    val filled = i < digits.length
                    val scale by animateFloatAsState(if (filled) 1.17f else 1f, spring(.5f, 600f), label = "PIN dot")
                    val ink = MaterialTheme.colorScheme.primary
                    val fill by animateColorAsState(if (filled) ink else ink.copy(alpha = 0f), tween(100), label = "PIN fill")
                    Box(Modifier.scale(scale).size(13.dp).border(1.6.dp, ink, CircleShape).background(fill, CircleShape))
                }
            }
            Box(Modifier.fillMaxWidth().heightIn(min = if (compact) 26.dp else 42.dp), contentAlignment = Alignment.Center) {
                if (remaining > 0L) Text(stringResource(R.string.pin_wait, remaining), color = MaterialTheme.colorScheme.primary)
                else if (error != null) Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            TextButton({ digits = ""; onAction() }, enabled = !busy) { Text(action) }
            Spacer(Modifier.height(if (compact) 2.dp else 8.dp))
            repeat(4) { row ->
                Row(Modifier.fillMaxWidth().padding(vertical = if (compact) 2.dp else 6.dp), horizontalArrangement = Arrangement.SpaceAround) {
                    repeat(3) { column ->
                        val index = row * 3 + column
                        val size = if (compact) 54.dp else 72.dp
                        val source = remember { MutableInteractionSource() }
                        val pressed by source.collectIsPressedAsState()
                        val factor by animateFloatAsState(if (pressed) .89f else 1f, spring(.65f, 800f), label = "Key press")
                        val digit = if (index == 10) "0" else (index + 1).toString()
                        val number = index < 9 || index == 10
                        val enabled = !busy && digits.length < length && (remaining == 0L || index == 11)
                        val modifier = Modifier.size(size).scale(factor).graphicsLayer { alpha = if (enabled) 1f else .45f }.clip(CircleShape)
                        when (index) {
                            11 -> if (biometric != null) IconButton(biometric, modifier, enabled) {
                                Icon(painterResource(R.drawable.ic_pin_bio), bioLabel, Modifier.size(32.dp))
                            } else Spacer(modifier)
                            else -> Box(modifier.background(if (number) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.background)
                                .combinedClickable(interactionSource = source, indication = LocalIndication.current, role = Role.Button,
                                    enabled = enabled, onLongClick = if (number) null else ({ digits = ""; feedback.tick() })) {
                                    if (enabled && digits.length < length && !busy) {
                                        feedback.tick()
                                        digits = if (number) digits + digit else digits.dropLast(1)
                                        if (digits.length == length) submit(digits)
                                    }
                                }, contentAlignment = Alignment.Center) {
                                if (number) Text(digit, style = MaterialTheme.typography.headlineMedium)
                                else Icon(painterResource(R.drawable.ic_pin_delete), stringResource(R.string.pin_delete))
                            }
                        }
                    }
                }
            }
            if (cancel != null) TextButton(cancel, enabled = !busy) { Text(stringResource(R.string.cancel_account_action)) }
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
