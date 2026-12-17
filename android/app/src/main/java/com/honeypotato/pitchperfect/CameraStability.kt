package com.honeypotato.pitchperfect

import kotlin.math.abs

/**
 * A short jolt or change of tilt invalidates the old camera perspective.
 * Accelerometer values are m/s², angular velocity is rad/s and times are ms.
 * No readings recorded. Without either sensor the vision path still works.
 */
internal class CameraStability {
    private var anchor: FloatArray? = null
    private var lastSample = Long.MIN_VALUE
    private var settleUntil = 0L
    private var previousFrame: Long? = null
    private var lostAt: Long? = null
    private var posture = Posture()
    private var cues = PoseCues()
    private var count = 0
    private var initialRatio = 0.0
    var status = "Show both shoulders"
        private set

    private fun resetPose() {
        posture = Posture()
        cues = PoseCues()
        count = 0
        lostAt = null
    }

    private fun moved(now: Long) {
        if (now >= settleUntil) resetPose()
        settleUntil = now + 900L
        anchor = null
    }

    fun acceleration(now: Long, x: Float, y: Float, z: Float) {
        if (!x.isFinite() || !y.isFinite() || !z.isFinite()) return
        val a = anchor
        // A stationary phone normally sees about 9.8 m/s² from gravity.
        val magnitudeSquared = x*x + y*y + z*z
        if (magnitudeSquared !in 72f..124f) {
            moved(now)
        } else if (a == null || now - lastSample > 1000L) {
            anchor = floatArrayOf(x, y, z)
        } else {
            val dx = x-a[0]
            val dy = y-a[1]
            val dz = z-a[2]
            if (dx*dx + dy*dy + dz*dz > 1.6f*1.6f) moved(now)
        }
        lastSample = now
    }

    fun rotation(now: Long, x: Float, y: Float, z: Float) {
        // Turning the phone around the gravity axis barely affects acceleration.
        if (x*x + y*y + z*z > .35f*.35f) moved(now)
    }

    fun frame(now: Long, nose: Landmark?, leftEye: Landmark?, rightEye: Landmark?,
              left: Landmark?, right: Landmark?, leftWrist: Landmark?, rightWrist: Landmark?): Moment? {
        if (now < settleUntil) {
            status = "Steady the phone"
            return null
        }
        if (previousFrame?.let { now - it !in 0L..750L } == true) resetPose()
        previousFrame = now
        if (left == null || right == null || nose == null || abs(left.x-right.x) <= 45f) {
            val since = lostAt ?: now
            lostAt = since
            if (count < 15 || now - since >= 900L) resetPose()
            posture.observe(null, now)
            cues.observe(now, null, null, null, null, null, null, null)
            status = "Show face and shoulders"
            return null
        }
        lostAt = null
        val ratio = ((left.y + right.y) / 2.0 - nose.y) / abs(left.x-right.x)
        if (count < 15) {
            // Avoid averaging two visibly different positions during calibration.
            if (count > 0 && abs(ratio-initialRatio) > .12) resetPose()
            if (count == 0) initialRatio = ratio
            posture.observe(ratio, now)
            count++
            status = "Calibrating · $count/15"
            return null
        }
        val changed = posture.observe(ratio, now)
        status = "Posture on"
        if (changed) return Moment(0, "Check your posture",
            "Return to your starting position and repeat the line with relaxed shoulders.")
        return cues.observe(now, nose, leftEye, rightEye, left, right, leftWrist, rightWrist)
    }
}
