package com.auth.thekami.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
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
import com.auth.thekami.updates.UpdatePromptTarget
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

internal val LocalMenuOpen = compositionLocalOf { false }

/** Home and Settings share a single horizontal position, including interrupted springs. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SwipeSettingsHost(
    menuOpen: Boolean,
    onSettled: (Boolean) -> Unit,
    home: @Composable (swipe: Modifier, open: () -> Unit) -> Unit,
    settings: @Composable (swipe: Modifier, close: () -> Unit) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val touch = LocalTouch.current
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds().background(colors.scrim)) {
        val width = constraints.maxWidth.coerceAtLeast(1).toFloat()
        val velocity = with(LocalDensity.current) { 420.dp.toPx() }
        val panel = remember(width, velocity) {
            AnchoredDraggableState(
                initialValue = menuOpen,
                anchors = DraggableAnchors { false at 0f; true at width },
                positionalThreshold = { it * .5f },
                velocityThreshold = { velocity },
                snapAnimationSpec = spring(dampingRatio = .92f, stiffness = 390f),
                decayAnimationSpec = exponentialDecay(),
            )
        }
        val visible by remember(panel) { derivedStateOf { panel.requireOffset() > 0f } }
        val progress by remember(panel) { derivedStateOf { (panel.requireOffset() / width).coerceIn(0f, 1f) } }
        val settled by rememberUpdatedState(onSettled)
        LaunchedEffect(panel) {
            snapshotFlow { panel.settledValue }.collect { settled(it) }
        }
        LaunchedEffect(panel, touch) {
            snapshotFlow { progress >= .5f }.drop(1).collect { touch.tick() }
        }
        val swipe = Modifier.anchoredDraggable(panel, reverseDirection = false, orientation = Orientation.Horizontal)
        val close: () -> Unit = { scope.launch { panel.animateTo(false) } }
        if (!visible) UpdatePromptTarget(checkOnResume = true)
        val semantics = if (visible) Modifier.clearAndSetSemantics { } else Modifier
        Box(Modifier.fillMaxSize().then(semantics).graphicsLayer {
            val p = progress
            translationX = size.width * .16f * p
            scaleX = 1f - .08f * p
            scaleY = scaleX
            shape = RoundedCornerShape((24f * p).dp)
            clip = p > 0f
        }) {
            home(swipe) { scope.launch { panel.animateTo(true) } }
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
