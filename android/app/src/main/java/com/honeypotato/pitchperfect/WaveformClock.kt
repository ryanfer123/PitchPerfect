package com.honeypotato.pitchperfect

// Audio arrives in 100 ms blocks. Draw a little behind the input so a late
// decoder callback doesn't normally stop the trace at the end of each block.
internal class WaveformClock {
    private var lastFrame = -1L
    private var lastTick = -1
    private var position = 0f

    fun advance(frameNanos:Long,tick:Int):Float {
        val elapsed = ((frameNanos-lastFrame)/100_000_000f).coerceIn(0f,.5f)
        if(lastTick<0 || tick<lastTick || tick-position>5f){
            // First frame, a new session, or a discontinuity outside the trace.
            position=tick-1.5f
        } else {
            val lead=tick-position
            // Keep a constant scroll speed for normal timing jitter. Recover
            // gradually from a stall, never scrolling backwards or inventing audio.
            val speed=when {
                lead>1.8f -> 1f+((lead-1.8f)*.4f).coerceAtMost(.45f)
                lead<.45f -> (lead/.45f).coerceIn(0f,1f)
                else -> 1f
            }
            position=minOf(tick.toFloat(),position+elapsed*speed)
        }
        lastFrame=frameNanos
        lastTick=tick
        return position
    }
}

// Sign belongs to a sample's absolute position, never its sliding buffer index.
internal fun signedLevel(tick:Int,level:Float):Float {
    val height=level.coerceIn(0f,1f)
    return if(tick%2==0)height else -height
}
