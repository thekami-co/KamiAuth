package com.auth.thekami.ui.otplist

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.auth.thekami.R
import com.auth.thekami.ui.components.LocalTouch
import kotlin.math.abs

/** Only a fresh upward drag at the end can open recovery; flings never arm it. */
@Composable
internal fun RecoveryPull(enabled: Boolean, atEnd: Boolean, onOpen: () -> Unit, content: @Composable () -> Unit) {
    val touch = LocalTouch.current
    val available = enabled && atEnd
    var drag by remember(available) { mutableFloatStateOf(0f) }
    var opening by remember(enabled) { mutableStateOf(false) }
    val reveal = remember(enabled) { Animatable(0f) }
    val progress by animateFloatAsState(drag, spring(stiffness = 650f), label = "Recovery pull")
    val visibility by animateFloatAsState(if (available || opening) 1f else 0f, tween(240), label = "Recovery lip")
    val open by rememberUpdatedState(onOpen)
    BackHandler(opening) { }
    LaunchedEffect(opening) {
        if (opening) {
            reveal.animateTo(1f, tween(460, easing = FastOutSlowInEasing))
            open()
        }
    }
    val gesture = if (!available || opening) Modifier else Modifier.pointerInput(touch) {
        val distance = 96.dp.toPx()
        awaitEachGesture {
            val first = awaitFirstDown(requireUnconsumed = false)
            var pulling = false
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.singleOrNull() ?: break
                    if (change.id != first.id) break
                    val delta = first.position - change.position
                    if (!change.pressed) {
                        if (!change.isConsumed && pulling && drag >= 1f) { change.consume(); opening = true }
                        break
                    }
                    if (!pulling) {
                        if (delta.getDistance() <= viewConfiguration.touchSlop) continue
                        if (delta.y <= abs(delta.x) || change.isConsumed) break
                        pulling = true
                    }
                    change.consume()
                    val next = ((delta.y - viewConfiguration.touchSlop) / distance).coerceIn(0f, 1.15f)
                    if (next >= 1f && drag < 1f) touch.tick()
                    drag = next
                }
            } finally { if (!opening) drag = 0f }
        }
    }
    Box(Modifier.fillMaxSize().then(gesture)) {
        content()
        if (enabled && (visibility > 0f || available || opening)) {
            val color = MaterialTheme.colorScheme.primary
            val label = stringResource(R.string.recovery_title)
            val bottom = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()
            val curve = remember { Path() }
            if (!opening) Text(stringResource(if (drag >= 1f) R.string.release_recovery else R.string.pull_recovery),
                Modifier.align(Alignment.BottomCenter).padding(horizontal = 78.dp)
                    .padding(bottom = bottom + 44.dp)
                    .graphicsLayer { alpha = visibility; translationY = (-58).dp.toPx() * progress }
                    .semantics { if (available) onClick(label) { opening = true; true } },
                textAlign = TextAlign.Center, color = color, style = MaterialTheme.typography.labelMedium)
            Canvas(Modifier.matchParentSize()) {
                // At rest the arc spans both corners. On release the centre leads the sides.
                val shown = reveal.value
                val base = size.height - bottom.toPx()
                val edge = size.height - (size.height + 1f) * shown * shown
                val rise = (34.dp.toPx() + 58.dp.toPx() * progress) * visibility
                val peak = (base - rise) * (1f - shown) - shown
                curve.apply {
                    reset()
                    moveTo(0f, edge)
                    quadraticBezierTo(size.width / 2f, 2f * peak - edge, size.width, edge)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(curve, color, alpha = if (opening) 1f else visibility)
            }
            if (opening) Box(Modifier.matchParentSize().pointerInput(Unit) {
                awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
            })
        }
    }
}

/** The leading edge has covered Home. Lift the trailing edge off the stationary Recovery page. */
@Composable
internal fun RecoveryWaveExit(progress: () -> Float) {
    val color = MaterialTheme.colorScheme.primary
    val curve = remember { Path() }
    Canvas(Modifier.fillMaxSize()) {
        val p = progress().coerceIn(0f, 1f)
        val edge = size.height + 1f - (size.height + 2f) * p
        val bow = minOf(96.dp.toPx(), size.height * .14f) * 4f * p * (1f - p)
        curve.apply {
            reset()
            moveTo(0f, 0f)
            lineTo(0f, edge)
            quadraticBezierTo(size.width / 2f, edge - 2f * bow, size.width, edge)
            lineTo(size.width, 0f)
            close()
        }
        drawPath(curve, color)
    }
}
