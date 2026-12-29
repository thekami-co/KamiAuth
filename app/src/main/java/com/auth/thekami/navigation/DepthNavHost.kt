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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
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
import com.auth.thekami.ui.otplist.RecoveryWaveExit

/** Pass swipes through the same exit callback as the toolbar, including unsaved form guards. */
internal val LocalPageSwipe = compositionLocalOf<@Composable (() -> Unit) -> Modifier> { { Modifier } }
internal val LocalSearchClosed = compositionLocalOf<() -> Float> { { 0f } }

internal fun searchBarWidth(available: Dp, fontScale: Float): Dp {
    val ideal = (available * .64f).coerceIn(224.dp, 304.dp) + 60.dp * (fontScale - 1f).coerceIn(0f, 1f)
    return ideal.coerceAtMost((available - 32.dp).coerceAtLeast(SearchBarHeight))
}

internal fun slideRadius(offset: Float) = (30f * (offset * 5f).coerceIn(0f, 1f)).dp
internal val SearchBarHeight = 60.dp
internal val SearchBarGap = 20.dp
internal const val SearchRoute = "settings_search"

// Clip in layer coordinates so the search field never reflows as the pill grows.
private class SearchClip(val closed: Float, val barWidth: Dp, val bottom: Int) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        val x = (size.width - barWidth.toPx()) * closed / 2f
        val gap = bottom + SearchBarGap.toPx()
        val y = (size.height - gap - SearchBarHeight.toPx()) * closed
        Outline.Rounded(RoundRect(x, y, size.width - x, size.height - gap * closed,
            CornerRadius(slideRadius(closed).toPx())))
    }
}

// Outgoing pages can still receive a second tap or an async completion while
// the next page is entering. Only the entry that requested Back may be popped.
private fun NavHostController.popFrom(entry: NavBackStackEntry) {
    if (currentBackStackEntry === entry && previousBackStackEntry != null) popBackStack()
}

internal class PageGraph(private val nav: NavHostController) {
    val screens = mutableMapOf<String, @Composable (NavBackStackEntry) -> Unit>()
    fun page(route: String, render: @Composable (NavBackStackEntry, () -> Unit) -> Unit) {
        screens[route] = { entry -> render(entry) { nav.popFrom(entry) } }
    }
}

private val pageSpring = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 360f,
    visibilityThreshold = .001f)

/** Jetpack Navigation owns routes, state and ViewModels. Only the two moving pages are drawn. */
@Composable
internal fun DepthNavHost(nav: NavHostController, start: String, build: PageGraph.() -> Unit) {
    val owner = LocalLifecycleOwner.current
    val store = checkNotNull(LocalViewModelStoreOwner.current).viewModelStore
    val pages = remember(nav, start) { PageGraph(nav).apply(build).screens }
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
    val recovery = pushing && top.destination.route == Screen.HomeRecovery.route
    val behind = when {
        recovery -> null // Home is fully covered; no horizontal movement or dimming.
        pushing -> settled
        moving -> top
        else -> preview
    }
    val morph = front.destination.route == SearchRoute && behind != null
    val navBottom = WindowInsets.navigationBars.getBottom(LocalDensity.current)
    val touch = LocalTouch.current
    val colors = MaterialTheme.colorScheme
    val threshold = with(LocalDensity.current) { 500.dp.toPx() }
    val dragStart = remember(top) { pull }
    LaunchedEffect(top) {
        if (moving) {
            if (dragStart == 0f && !recovery) touch.tick()
            val reverse = Easing { t -> 1f - FastOutSlowInEasing.transform(1f - t) }
            transition.animateTo(1f, when {
                recovery -> tween(420, easing = FastOutSlowInEasing)
                morph -> tween((460 * (1f - dragStart)).toInt(), easing = if (pushing) FastOutSlowInEasing else reverse)
                else -> pageSpring
            })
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
    BackHandler(stack.size > 1) { if (!moving && preview == null) nav.popFrom(top) }
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds().background(colors.scrim)) {
        val width = constraints.maxWidth.coerceAtLeast(1).toFloat()
        val barWidth = searchBarWidth(maxWidth, LocalDensity.current.fontScale)
        val previous = stack.getOrNull(stack.lastIndex - 1)
        val search = top.destination.route == SearchRoute
        val travel = if (search) (constraints.maxHeight * .55f).coerceAtLeast(1f) else width
        val swipe: @Composable (() -> Unit) -> Modifier = { exit ->
            val latestExit by rememberUpdatedState(exit)
            val drag = rememberDraggableState { delta ->
                if (delta > 0 && preview == null && previous != null && !moving && nav.currentBackStackEntry == top) {
                    navigator.prepareForTransition(previous)
                    preview = previous
                }
                if (preview != null && !moving && !returning) {
                    val next = (pull + delta / travel).coerceIn(0f, 1f)
                    if (pull < .5f && next >= .5f) touch.tick()
                    pull = next
                }
            }
            val finish: suspend (Float) -> Unit = finish@{ velocity ->
                val parent = preview ?: return@finish
                if (returning || nav.currentBackStackEntry !== top) return@finish
                if (pull >= .5f && velocity > -threshold || pull >= .08f && velocity > threshold) {
                    if (pull < .5f) touch.tick()
                    latestExit()
                }
                if (nav.currentBackStackEntry === top) {
                    returning = true
                    try { Animatable(pull).animateTo(0f, pageSpring) { pull = value } }
                    finally {
                        if (nav.currentBackStackEntry === top) {
                            pull = 0f
                            returning = false
                            preview = null
                            navigator.onTransitionComplete(parent)
                        }
                    }
                }
            }
            val enabled = previous != null && !moving
            val gesture = Modifier.draggable(drag, if (search) Orientation.Vertical else Orientation.Horizontal,
                enabled = enabled, onDragStopped = { finish(it) })
            if (!search || !enabled) gesture else {
                // The results list handles normal scrolling. Only take over the unconsumed
                // downward pull at the top, never a fling or a programmatic scroll.
                val stop by rememberUpdatedState(finish)
                val connection = remember(drag) {
                    object : NestedScrollConnection {
                        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                            if (source != NestedScrollSource.UserInput || preview == null) return Offset.Zero
                            drag.dispatchRawDelta(available.y)
                            return Offset(0f, available.y)
                        }

                        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                            if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
                            drag.dispatchRawDelta(available.y)
                            return Offset(0f, available.y)
                        }

                        override suspend fun onPreFling(available: Velocity): Velocity {
                            if (preview == null) return Velocity.Zero
                            stop(available.y)
                            return Velocity(0f, available.y)
                        }
                    }
                }
                gesture.nestedScroll(connection)
            }
        }
        val fraction = {
            when {
                recovery -> 0f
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
                translationX = size.width * (if (isFront) p else -.16f * depth)
                scaleX = 1f - .08f * depth
                scaleY = scaleX
                val corner = if (isFront) slideRadius(p) else (24 * depth).dp
                shape = RoundedCornerShape(corner)
                clip = corner > 0.dp
                shadowElevation = if (isFront && behind != null) 14.dp.toPx() else 0f
                if (morph && isFront) {
                    translationX = 0f
                    shape = SearchClip(p, barWidth, navBottom)
                    clip = true
                    alpha = ((1f - p) * 18f).coerceIn(0f, 1f)
                    shadowElevation = 6.dp.toPx() * p
                }
            }.background(colors.background)) {
                entry.LocalOwnersProvider(holder) {
                    val closed: () -> Float = if (morph && isFront) fraction else { { 0f } }
                    CompositionLocalProvider(LocalPageSwipe provides swipe, LocalSearchClosed provides closed) {
                        pages.getValue(checkNotNull(entry.destination.route))(entry)
                    }
                }
                if (!isFront) Surface(Modifier.matchParentSize().graphicsLayer {
                    alpha = if (morph) 0f else .34f * (1f - fraction())
                }, color = colors.scrim) { }
            }
        }
        if (recovery) RecoveryWaveExit { transition.value }
        // Cover the whole host, including the exposed strip beside a moving page.
        if (moving || preview != null) {
            Surface(Modifier.matchParentSize().clearAndSetSemantics { }, color = androidx.compose.ui.graphics.Color.Transparent) { }
            BackHandler { }
        }
    }
}
