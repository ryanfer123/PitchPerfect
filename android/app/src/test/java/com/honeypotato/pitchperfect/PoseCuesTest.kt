package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class PoseCuesTest {
    private val cues = PoseCues()
    private fun frame(t: Int, nose: Float? = 100f, l: Float? = null, r: Float? = null) =
        cues.observe(t * 100L, nose?.let { Landmark(it, 90f) },
            Landmark(80f, 70f), Landmark(120f, 70f),
            Landmark(20f, 180f), Landmark(180f, 180f),
            l?.let { Landmark(10f, it) }, r?.let { Landmark(190f, it) })

    @Test fun briefTurnAndMissingFramesAreIgnored() {
        repeat(35) { assertNull(frame(it, 120f)) }
        assertNull(frame(35, null))
        repeat(35) { assertNull(frame(it + 36, 120f)) }
        assertNull(frame(80, 120f))
        repeat(100) { assertNull(frame(it + 81)) }
    }

    @Test fun repeatedTurnRequiresRecenteringAndCooldown() {
        repeat(35) { assertNull(frame(it, 120f)) }
        assertEquals("Face the camera", frame(35, 120f)?.label)
        repeat(100) { assertNull(frame(it + 36, 120f)) }
        assertNull(frame(136))
        repeat(35) { assertNull(frame(it + 137, 80f)) }
        assertEquals("Face the camera", frame(172, 80f)?.label)
    }

    @Test fun alternatingHandsDoNotCountAsOneHold() {
        repeat(40) { assertNull(frame(it, l = 100f)) }
        repeat(50) { assertNull(frame(it + 40, r = 90f)) }
        assertEquals("Hand held high", frame(90, r = 90f)?.label)
        repeat(100) { assertNull(frame(it + 91, r = 90f)) }
    }

    @Test fun cueIsStampedWhenAudioConsumesIt() {
        val coach = Coach("Interview")
        repeat(39) { coach.frame(1200.0) }
        coach.frame(1200.0, visual = Moment(0, "Hand held high", "Try again"))
        assertEquals(40, coach.report().events.single().at)
    }
}
