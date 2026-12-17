package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class DeliverySignalsTest {
    private fun estimate(count: Int = 18, spacing: Int = 8, level: (Int) -> Double): Boolean? {
        val trend = VoiceTrend()
        repeat(30) { trend.frame(0.0, 100.0) }
        val starts = List(count) { 30 + it * spacing }
        repeat(count) { word ->
            repeat(spacing) { trend.frame(if (it < 4) level(word) else 0.0, 100.0) }
        }
        repeat(120) { trend.frame(0.0, 100.0) }
        return trend.fade(starts)
    }

    @Test fun recognisesSustainedDrop() {
        assertEquals(true, estimate { if (it < 12) 2400.0 else 1100.0 })
        assertEquals(false, estimate { if (it < 12) 2400.0 else 1900.0 })
    }

    @Test fun ignoresPausesAnIsolatedQuietWordAndMixedVolume() {
        assertEquals(false, estimate { if (it == 17) 600.0 else 2400.0 })
        assertEquals(false, estimate { if (it in 12..15) 600.0 else 2400.0 })
    }

    @Test fun shortOrUnreliableSpeechIsUnknown() {
        assertNull(estimate(count = 14, spacing = 12) { 2200.0 })
        assertNull(estimate(spacing = 5) { 2200.0 })
        assertNull(estimate { if (it < 12) 2400.0 else 340.0 })
        assertNull(estimate { 28000.0 })
        assertNull(estimate { if (it >= 15) 0.0 else 2000.0 })
    }

    @Test fun postureRequiresConsecutiveCalibratedFramesAndTime() {
        val coverage = PostureCoverage()
        repeat(20) { assertFalse(coverage.observe(it * 40L, true)) }
        assertFalse(coverage.observe(800L, false))
        repeat(14) { assertFalse(coverage.observe(900L + it * 100L, true)) }
        assertFalse(coverage.observe(3100L, true))
        repeat(13) { assertFalse(coverage.observe(3200L + it * 100L, true)) }
        assertTrue(coverage.observe(4500L, true))
        coverage.reset()
        assertFalse(coverage.observe(4600L, true))
    }
}
