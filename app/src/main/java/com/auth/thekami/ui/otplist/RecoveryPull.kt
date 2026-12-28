package com.auth.thekami.ui.otplist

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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.clipRect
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
import kotlin.math.hypot

/** Only a fresh upward drag at the end can open recovery; flings never arm it. */
@Composable
internal fun RecoveryPull(enabled: Boolean, atEnd: Boolean, onOpen: () -> Unit, content: @Composable () -> Unit) {
    val touch = LocalTouch.current
    val available = enabled && atEnd
    var drag by remember(available) { mutableFloatStateOf(0f) }
    var opening by remember(enabled) { mutableStateOf(false) }
    val reveal = remember(enabled) { Animatable(0f) }
    val progress by animateFloatAsState(drag, spring(stiffness = 650f), label = "Recovery pull")
    val open by rememberUpdatedState(onOpen)
    LaunchedEffect(opening) {
        if (opening) {
            reveal.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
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
                        if (pulling && drag >= 1f) { change.consume(); opening = true }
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
        if (available || opening) {
            val color = MaterialTheme.colorScheme.primary
            val label = stringResource(R.string.recovery_title)
            val bottom = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()
            if (!opening) Text(stringResource(if (drag >= 1f) R.string.release_recovery else R.string.pull_recovery),
                Modifier.align(Alignment.BottomCenter).padding(horizontal = 78.dp)
                    .padding(bottom = bottom + (23 + 44 * progress).dp)
                    .semantics { onClick(label) { opening = true; true } },
                textAlign = TextAlign.Center, color = color, style = MaterialTheme.typography.labelMedium)
            Canvas(Modifier.matchParentSize()) {
                val center = Offset(size.width / 2, size.height - bottom.toPx())
                val radius = (16 + 44 * progress).dp.toPx()
                val end = hypot(center.x, size.height)
                clipRect(bottom = center.y + bottom.toPx() * reveal.value) {
                    drawCircle(color, radius + (end - radius) * reveal.value, center)
                }
            }
            if (opening) Box(Modifier.matchParentSize().pointerInput(Unit) {
                awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
            })
        }
    }
}
