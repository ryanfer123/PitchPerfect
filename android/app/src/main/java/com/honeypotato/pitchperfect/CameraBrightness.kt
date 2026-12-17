package com.honeypotato.pitchperfect

import java.nio.ByteBuffer

// Whole-scene Y values only. Never measure skin brightness or infer lux from a camera.
internal fun darkFraction(
    y: ByteBuffer, width: Int, height: Int, rowStride: Int, pixelStride: Int
): Float? {
    val grid = 12
    if (width < grid || height < grid || pixelStride <= 0 || rowStride <= 0) return null
    val occupied = (width - 1L) * pixelStride + 1
    // The last row need not include trailing padding. Check before computing Int offsets.
    if (occupied > rowStride || (height - 1L) * rowStride + occupied > y.remaining()) return null
    val base = y.position()
    var dark = 0
    for (j in 0 until grid) {
        val row = ((2L * j + 1) * height / (2 * grid)).toInt()
        val offset = base + row * rowStride
        for (i in 0 until grid) {
            val col = ((2L * i + 1) * width / (2 * grid)).toInt()
            if ((y.get(offset + col * pixelStride).toInt() and 255) < 48) dark++
        }
    }
    return dark.toFloat() / (grid * grid)
}

// A framing suggestion only. No pose samples, moments, scores or stored images.
internal class CameraBrightness {
    private var since = 0L
    private var previous = 0L
    private var frames = 0
    private var showing = false

    fun reset() {
        frames = 0
        showing = false
    }

    fun guidance(now: Long, status: String, dark: Float?): String {
        if (frames > 0 && now - previous !in 0L..750L) reset()
        // Require most of the scene to be dark. Hysteresis avoids flicker as exposure adjusts.
        val threshold = if (showing) .75f else .90f
        if (status != "Show face and shoulders" || dark == null || dark !in threshold..1f) {
            reset()
            return status
        }
        if (frames++ == 0) since = now
        previous = now
        showing = frames >= 4 && now - since >= 1500L
        return if (showing) "Add light in front" else status
    }
}
