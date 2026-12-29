package com.auth.thekami.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Easing
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.LocalOwnersProvider
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import com.auth.thekami.ui.components.LocalTouch

/** Pass swipes through the same exit callback as the toolbar, including unsaved form guards. */
internal val LocalPageSwipe = compositionLocalOf<@Composable (() -> Unit) -> Modifier> { { Modifier } }

internal val SearchBarWidth = 176.dp
internal val SearchBarHeight = 56.dp
internal val SearchBarGap = 20.dp
internal const val SearchRoute = "settings_search"

// Clip in layer coordinates so the search field never reflows as the pill grows.
private class SearchClip(val closed: Float, val scale: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        val x = (size.width - (size.width * (1f - closed) + SearchBarWidth.toPx() * closed) / scale) / 2f
        val y = (size.height - (size.height * (1f - closed) + SearchBarHeight.toPx() * closed) / scale) / 2f
        Outline.Rounded(RoundRect(x, y, size.width - x, size.height - y,
            CornerRadius(SearchBarHeight.toPx() * closed / (2f * scale))))
    }
}

internal class PageGraph {
    val screens = mutableMapOf<String, @Composable (NavBackStackEntry) -> Unit>()
    fun page(route: String, render: @Composable (NavBackStackEntry) -> Unit) {
        screens[route] = render
    }
}

private val pageSpring = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 360f,
    visibilityThreshold = .001f)

/** Jetpack Navigation owns routes, state and ViewModels. Only the two moving pages are drawn. */
@Composable
internal fun DepthNavHost(nav: NavHostController, start: String, build: PageGraph.() -> Unit) {
    val owner = LocalLifecycleOwner.current
    val store = checkNotNull(LocalViewModelStoreOwner.current).viewModelStore
    val pages = remember(nav, start) { PageGraph().apply(build).screens }
    val navigator = remember(nav, start, store) {
        nav.setViewModelStore(store)
        nav.graph = nav.createGraph(startDestination = start) {
            pages.forEach { (route, render) -> composable(route) { render(it) } }
        }
        nav.navigatorProvider.getNavigator(ComposeNavigator::class.java)
    }
    DisposableEffect(nav, owner) {
        nav.setLifecycleOwner(owner)
        onDispose { nav.visibleEntries.value.forEach(navigator::onTransitionComplete) }
    }
    val stack by navigator.backStack.collectAsState()
    val top = stack.lastOrNull() ?: return
    val holder = rememberSaveableStateHolder()
    var settled by remember(navigator) { mutableStateOf(top) }
    val moving = settled != top
    val pushing = moving && settled in stack
    val transition = remember(top) { Animatable(0f) }
    var pull by remember { mutableFloatStateOf(0f) }
    var preview by remember { mutableStateOf<NavBackStackEntry?>(null) }
    var returning by remember { mutableStateOf(false) }
    val front = if (moving && !pushing) settled else top
    val behind = if (moving) (if (pushing) settled else top) else preview
    val morph = front.destination.route == SearchRoute && behind != null
    val navBottom = WindowInsets.navigationBars.getBottom(LocalDensity.current)
    val touch = LocalTouch.current
    val colors = MaterialTheme.colorScheme
    val threshold = with(LocalDensity.current) { 500.dp.toPx() }
    val dragStart = remember(top) { pull }
    val recovery = pushing && top.destination.route == "recovery"
    LaunchedEffect(top) {
        if (moving) {
            if (dragStart == 0f) touch.tick()
            val reverse = Easing { t -> 1f - FastOutSlowInEasing.transform(1f - t) }
            transition.animateTo(1f, if (morph) tween((460 * (1f - dragStart)).toInt(),
                easing = if (pushing) FastOutSlowInEasing else reverse) else pageSpring)
        }
        preview = null
        returning = false
        pull = 0f
        settled = top
    }
    // Resume only after Compose has removed the transition's Back interceptor and
    // disposed the outgoing screen. An immediate Back on resume must reach the new page.
    LaunchedEffect(top, moving) {
        if (!moving) withFrameNanos { }
        if (!moving && nav.currentBackStackEntry == top) {
            nav.visibleEntries.value.filter { it.destination is ComposeNavigator.Destination }
                .forEach(navigator::onTransitionComplete)
        }
    }
    BackHandler(stack.size > 1) { if (!moving && preview == null) nav.popBackStack() }
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds().background(colors.scrim)) {
        val width = constraints.maxWidth.coerceAtLeast(1).toFloat()
        val previous = stack.getOrNull(stack.lastIndex - 1)
        val swipe: @Composable (() -> Unit) -> Modifier = { exit ->
            val latestExit by rememberUpdatedState(exit)
            val drag = rememberDraggableState { dx ->
                if (dx > 0 && preview == null && previous != null && !moving && nav.currentBackStackEntry == top) {
                    navigator.prepareForTransition(previous)
                    preview = previous
                }
                if (preview != null && !moving) {
                    val next = (pull + dx / width).coerceIn(0f, 1f)
                    if (pull < .5f && next >= .5f) touch.tick()
                    pull = next
                }
            }
            Modifier.draggable(drag, Orientation.Horizontal, enabled = previous != null && !moving,
                onDragStopped = { velocity ->
                    val parent = preview
                    if (parent != null && !returning && nav.currentBackStackEntry == top) {
                        if (pull >= .5f && velocity > -threshold || pull >= .08f && velocity > threshold) {
                            if (pull < .5f) touch.tick()
                            latestExit()
                        }
                        if (nav.currentBackStackEntry == top) {
                            returning = true
                            try { Animatable(pull).animateTo(0f, pageSpring) { pull = value } }
                            finally {
                                if (nav.currentBackStackEntry == top) {
                                    pull = 0f
                                    returning = false
                                    preview = null
                                    navigator.onTransitionComplete(parent)
                                }
                            }
                        }
                    }
                })
        }
        val fraction = {
            when {
                pushing -> 1f - transition.value
                moving -> dragStart + (1f - dragStart) * transition.value
                else -> pull
            }.coerceIn(0f, 1f)
        }
        for (entry in listOfNotNull(behind, front)) key(entry) {
            val isFront = entry == front
            val hidden = !isFront || moving
            val semantics = if (hidden) Modifier.clearAndSetSemantics { } else Modifier
            Box(Modifier.fillMaxSize().then(semantics).graphicsLayer {
                val p = fraction()
                val depth = if (isFront || morph) 0f else 1f - p
                translationX = size.width * (if (isFront) (if (recovery) 0f else p) else -.16f * depth)
                scaleX = 1f - .08f * depth
                scaleY = scaleX
                alpha = if (recovery && isFront) 1f - p else 1f
                shape = RoundedCornerShape((24 * depth).dp)
                clip = depth > 0
                shadowElevation = if (isFront && behind != null) 14.dp.toPx() else 0f
                if (morph && isFront) {
                    translationX = 0f
                    translationY = p * (size.height / 2f - navBottom - SearchBarGap.toPx() - SearchBarHeight.toPx() / 2f)
                    scaleX = 1f - .32f * p
                    scaleY = scaleX
                    shape = SearchClip(p, scaleX)
                    clip = true
                    alpha = ((1f - p) * 6f).coerceIn(0f, 1f)
                    shadowElevation = 6.dp.toPx() * p
                }
            }.background(colors.background)) {
                entry.LocalOwnersProvider(holder) {
                    CompositionLocalProvider(LocalPageSwipe provides swipe) {
                        pages.getValue(checkNotNull(entry.destination.route))(entry)
                    }
                }
                if (hidden || returning) Surface(Modifier.matchParentSize().graphicsLayer {
                    alpha = if (isFront || morph) 0f else .34f * (1f - fraction())
                }, color = colors.scrim) { }
            }
        }
        if (moving || preview != null) BackHandler { }
    }
}
