package com.auth.thekami.navigation

import kotlin.math.abs
import kotlin.math.min

/** Ignore a stray flick against either end stop. Slow releases use the midpoint. */
internal fun menuReleaseTarget(position: Float, speed: Float, threshold: Float): Boolean = when {
    speed > threshold && position >= .08f -> true
    speed < -threshold && position <= .92f -> false
    else -> position >= .5f
}

/** Screen widths per second. Keep momentum toward the target without racing past it. */
internal fun menuReleaseSpeed(remaining: Float, speed: Float): Float {
    if (remaining * speed <= 0f) return 0f
    val limit = min(2.4f, 7f * abs(remaining))
    return speed.coerceIn(-limit, limit)
}
