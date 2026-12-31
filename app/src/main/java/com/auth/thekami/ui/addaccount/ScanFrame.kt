package com.auth.thekami.ui.addaccount

/** CameraX crop is in sensor-buffer coordinates. ML Kit reports upright, rotated coordinates. */
internal class ScanFrame(width: Int, height: Int, rotation: Int, left: Int, top: Int, right: Int, bottom: Int) {
    companion object { const val Fraction = 0.6f }

    private val half = minOf(right - left, bottom - top) * Fraction / 2f
    private val centerX: Float
    private val centerY: Float

    init {
        val x = (left + right) / 2f
        val y = (top + bottom) / 2f
        when (rotation) {
            0 -> { centerX = x; centerY = y }
            90 -> { centerX = height - y; centerY = x }
            180 -> { centerX = width - x; centerY = height - y }
            270 -> { centerX = y; centerY = width - x }
            else -> error("Unexpected camera rotation")
        }
    }

    fun contains(x: Float, y: Float) = half > 0 && kotlin.math.abs(x - centerX) <= half && kotlin.math.abs(y - centerY) <= half
}
