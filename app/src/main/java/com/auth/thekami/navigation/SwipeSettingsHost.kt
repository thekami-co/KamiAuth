package com.auth.thekami.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.auth.thekami.ui.components.LocalTouch
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal val LocalMenuOpen = compositionLocalOf { false }

private val menuSpring = spring<Float>(dampingRatio = 1f, stiffness = 185f, visibilityThreshold = .001f)

/** Home and Settings share a single horizontal position, including interrupted springs. */
@Composable
internal fun SwipeSettingsHost(
    menuOpen: Boolean,
    onSettled: (Boolean) -> Unit,
    home: @Composable (swipe: Modifier, open: () -> Unit, active: Boolean) -> Unit,
    settings: @Composable (swipe: Modifier, close: () -> Unit) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val touch = LocalTouch.current
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds().background(colors.scrim)) {
        val width = constraints.maxWidth.coerceAtLeast(1).toFloat()
        val velocity = with(LocalDensity.current) { 420.dp.toPx() }
        var progress by remember { mutableFloatStateOf(if (menuOpen) 1f else 0f) }
        var motion by remember { mutableStateOf<Job?>(null) }
        var keepPanel by remember { mutableStateOf(false) }
        val visible by remember { derivedStateOf { progress > 0f || motion != null || keepPanel } }
        val settled by rememberUpdatedState(onSettled)
        fun settle(open: Boolean, speed: Float = 0f) {
            motion?.cancel()
            val target = if (open) 1f else 0f
            val start = progress
            if (start == target) {
                motion = null
                settled(open)
                return
            }
            val initial = menuReleaseSpeed(target - start, speed / width)
            motion = scope.launch {
                animate(start, target, initial, menuSpring) { value, _ -> progress = value.coerceIn(0f, 1f) }
                progress = target
                settled(open)
                motion = null
            }
        }
        LaunchedEffect(touch) {
            snapshotFlow { progress >= .5f }.drop(1).collect { touch.tick() }
        }
        val drag = rememberDraggableState { delta ->
            progress = (progress + delta / width).coerceIn(0f, 1f)
        }
        val swipe = Modifier.draggable(drag, Orientation.Horizontal, startDragImmediately = motion != null,
            onDragStarted = {
                motion?.cancel()
                motion = null
                keepPanel = progress > 0f
            }, onDragStopped = { speed ->
                keepPanel = false
                settle(menuReleaseTarget(progress, speed, velocity), speed)
            })
        val close: () -> Unit = { settle(false) }
        val semantics = if (visible) Modifier.clearAndSetSemantics { } else Modifier
        Box(Modifier.fillMaxSize().then(semantics).graphicsLayer {
            val p = progress
            translationX = size.width * .16f * p
            scaleX = 1f - .08f * p
            scaleY = scaleX
            shape = RoundedCornerShape((24f * p).dp)
            clip = p > 0f
        }) {
            home(swipe, { settle(true) }, !visible)
            // Block taps through the exposed strip of Home during a transition.
            if (visible) Surface(Modifier.matchParentSize().graphicsLayer { alpha = progress * .34f },
                color = colors.scrim) { }
        }
        BackHandler(visible) { close() }
        if (visible) {
            Box(Modifier.fillMaxSize().graphicsLayer {
                translationX = (progress - 1f) * size.width
                shape = RoundedCornerShape(slideRadius(1f - progress))
                clip = progress < 1f
                shadowElevation = 14.dp.toPx()
            }.background(colors.background)) {
                CompositionLocalProvider(LocalMenuOpen provides menuOpen) { settings(swipe, close) }
            }
        }
    }
}
