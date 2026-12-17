package com.honeypotato.pitchperfect

import kotlin.math.abs

internal data class Landmark(val x: Float, val y: Float)

// The projection of the nose onto the eye line estimates head orientation.
// This does not measure gaze. A missing or uncertain landmark cancels its timer.
internal class PoseCues {
    private class Hold(private val duration: Long) {
        private var start: Long? = null
        private var sent = false
        private var previous: Long? = null

        fun ready(active: Boolean?, now: Long): Boolean {
            if (previous?.let { now - it !in 0..500L } == true) start = null
            previous = now
            if (active != true) {
                start = null
                // Do not re-arm a sustained gesture after a detection dropout.
                if (active == false) sent = false
                return false
            }
            val since = start ?: now
            start = since
            return !sent && now - since >= duration
        }

        fun acknowledge() { sent = true }
    }

    private val face = Hold(3500L)
    private val left = Hold(5000L)
    private val right = Hold(5000L)
    private var nextCue = 0L

    fun observe(
        now: Long,
        nose: Landmark?,
        leftEye: Landmark?, rightEye: Landmark?,
        leftShoulder: Landmark?, rightShoulder: Landmark?,
        leftWrist: Landmark?, rightWrist: Landmark?
    ): Moment? {
        val width = if (leftShoulder != null && rightShoulder != null)
            abs(leftShoulder.x - rightShoulder.x) else 0f
        val turned = if (width > 45f && nose != null && leftEye != null && rightEye != null) {
            val dx = rightEye.x - leftEye.x
            val dy = rightEye.y - leftEye.y
            val spanSquared = dx * dx + dy * dy
            if (spanSquared < 12f * 12f) null else {
                val px = nose.x - (leftEye.x + rightEye.x) / 2
                val py = nose.y - (leftEye.y + rightEye.y) / 2
                abs(px * dx + py * dy) > .38f * spanSquared
            }
        } else null
        fun raised(shoulder: Landmark?, wrist: Landmark?): Boolean? =
            if (width > 45f && shoulder != null && wrist != null) shoulder.y - wrist.y > .1f * width
            else null
        val faceReady = face.ready(turned, now)
        val leftReady = left.ready(raised(leftShoulder, leftWrist), now)
        val rightReady = right.ready(raised(rightShoulder, rightWrist), now)
        if (now < nextCue) return null
        val cue = when {
            faceReady -> {
                face.acknowledge()
                Moment(0, "Face the camera", "You may have turned away. Try delivering the next line towards the camera.")
            }
            leftReady || rightReady -> {
                left.acknowledge()
                right.acknowledge()
                Moment(0, "Hand held high", "Did the gesture support your point? Try resting your hands between ideas.")
            }
            else -> return null
        }
        nextCue = now + 8000L
        return cue
    }
}
