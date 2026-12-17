package com.honeypotato.pitchperfect

import java.nio.ByteBuffer
import org.junit.Assert.*
import org.junit.Test

class CameraBrightnessTest {
    private val lost = "Show face and shoulders"
    private val advice = "Add light in front"

    @Test fun paddedPlaneWithOffsetAndUnsignedPixels() {
        // 12 rows of interleaved bytes with 32-byte stride and no final padding.
        val plane = ByteBuffer.allocateDirect(3 + 11 * 32 + 23)
        plane.position(3)
        for (j in 0..11) for (i in 0..11) {
            plane.put(3 + 32 * j + 2 * i, if (j < 3) 20.toByte() else 215.toByte())
        }
        assertEquals(.25f, darkFraction(plane, 12, 12, 32, 2)!!, .001f)
        assertEquals(3, plane.position())
        plane.limit(plane.limit() - 1)
        assertNull(darkFraction(plane, 12, 12, 32, 2))
    }

    @Test fun invalidLayoutsAreIgnored() {
        val plane = ByteBuffer.allocate(4096)
        assertNull(darkFraction(plane, 32, 24, 31, 1))
        assertNull(darkFraction(plane, 32, 24, 64, 0))
        assertNull(darkFraction(plane, 32, 24, -1, 1))
        assertNull(darkFraction(plane, Int.MAX_VALUE, Int.MAX_VALUE, Int.MAX_VALUE, 1))
    }

    @Test fun darknessMustPersistAndPoseRecoveryTakesPriority() {
        val light = CameraBrightness()
        repeat(15) { assertEquals(lost, light.guidance(it * 100L, lost, 1f)) }
        assertEquals(advice, light.guidance(1500L, lost, .95f))
        assertEquals(advice, light.guidance(1600L, lost, .81f))
        assertEquals(lost, light.guidance(1700L, lost, .4f))
        assertEquals(lost, light.guidance(1800L, lost, .81f))
        for (status in listOf("Steady the phone", "Calibrating · 1/15", "Posture on")) {
            repeat(20) { assertEquals(status, light.guidance(2000L + it * 100L, status, 1f)) }
        }
    }

    @Test fun gapsAndMissingFramesClearTheHint() {
        val light = CameraBrightness()
        repeat(4) { light.guidance(it * 500L, lost, 1f) }
        assertEquals(advice, light.guidance(1600L, lost, .98f))
        assertEquals(lost, light.guidance(2500L, lost, 1f))
        repeat(4) { light.guidance(2600L + it * 500L, lost, 1f) }
        assertEquals(lost, light.guidance(4200L, lost, null))
        assertEquals(lost, light.guidance(4300L, lost, 1f))
    }

    @Test fun matchingFramingProducesSameLandmarksAtDifferentResolutions() {
        val reference = visiblePoint(100f, 200f, .99f, 360, 480)
        assertEquals(reference, visiblePoint(200f, 400f, .99f, 720, 960))
        assertEquals(reference, visiblePoint(50f, 100f, .99f, 180, 240))
        assertNull(visiblePoint(180f, 100f, .99f, 180, 240))
    }
}
