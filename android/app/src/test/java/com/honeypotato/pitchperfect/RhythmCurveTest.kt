package com.honeypotato.pitchperfect

import org.junit.Assert.assertEquals
import org.junit.Test

class RhythmCurveTest {
    @Test fun scrubSelectsEveryMeasuredWindowAndClampsAtEdges() {
        for (n in 2..8) {
            for (i in 0 until n) {
                val centre = (i + .5f) * 997f / n
                assertEquals(i, paceWindowAt(centre, 997, n))
            }
            assertEquals(0, paceWindowAt(-24f, 997, n))
            assertEquals(n - 1, paceWindowAt(997f, 997, n))
            assertEquals(n - 1, paceWindowAt(1024f, 997, n))
        }
    }

    @Test fun scrubChangesExcerptAtWindowBoundary() {
        val r = Report("Viva", 160, 3, emptyList(), true, transcript = "first second third",
            wordStarts = listOf(0, 53, 106))
        val spans = intervals(r.duration, r.wordStarts)
        val excerpts = listOf(99.9f, 100f, 200f).map { sectionText(r, spans[paceWindowAt(it, 300, 3)]) }
        assertEquals(listOf("first", "second", "third"), excerpts)
    }
}
