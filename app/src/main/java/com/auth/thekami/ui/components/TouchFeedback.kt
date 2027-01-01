package com.auth.thekami.ui.components

import android.os.Build
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp

internal class TouchFeedback(private val view: View, private val enabled: Boolean) {
    private var lastTick = 0L
    fun tick() {
        val now = SystemClock.elapsedRealtime()
        if (!enabled || now - lastTick < 90) return
        lastTick = now
        view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
            else HapticFeedbackConstants.CLOCK_TICK)
    }
    fun success() {
        if (enabled) view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM
            else HapticFeedbackConstants.VIRTUAL_KEY)
    }

    // Discrete key events must not share the scroll feedback throttle.
    fun keyPress() {
        if (enabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    fun locked() {
        if (enabled) view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.TOGGLE_OFF
            else HapticFeedbackConstants.VIRTUAL_KEY)
    }

    fun rejected() {
        if (enabled) view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT
            else HapticFeedbackConstants.LONG_PRESS)
    }
}

internal val LocalTouch = staticCompositionLocalOf<TouchFeedback> { error("Missing touch feedback") }

@Composable
internal fun TouchHost(enabled: Boolean, content: @Composable () -> Unit) {
    val view = LocalView.current
    val feedback = remember(view, enabled) { TouchFeedback(view, enabled) }
    CompositionLocalProvider(LocalTouch provides feedback, content = content)
}

@Composable
internal fun Modifier.scrollFeedback(): Modifier {
    val touch = LocalTouch.current
    val interval = with(LocalDensity.current) { 104.dp.toPx() }
    val connection = remember(touch, interval) {
        object : NestedScrollConnection {
            private var distance = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    distance += consumed.y
                    if (kotlin.math.abs(distance) >= interval) {
                        distance %= interval
                        touch.tick()
                    }
                }
                return Offset.Zero
            }
        }
    }
    return nestedScroll(connection)
}
