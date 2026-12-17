package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class DrillRotationTest {
    private val pace = campusDrills.single { it.id == "pace" }
    private val viva = campusDrills.single { it.id == "viva" }

    @Test fun freshStoriesHaveDistinctBeatsAndMatchingFollowUps() {
        for (base in listOf(pace, viva)) {
            for (stage in 0..2) {
                var position = DrillPosition(practice = stage * 3)
                val questions = mutableSetOf<String>()
                var previous = emptySet<String>()
                repeat(12) {
                    val active = position.material(base)
                    assertEquals(active, position.material(base))
                    assertEquals(3, active.turns.size)
                    assertTrue(active.question.length in 1..140)
                    assertTrue(questions.add(active.question))
                    assertTrue(active.turns.all { it.seconds > 0 && it.prompt !in previous })
                    previous = active.turns.map { it.prompt }.toSet()
                    position = position.advance()
                }
            }
        }
    }

    @Test fun timingRespectsLineLengthAndTheSelectedChallenge() {
        val short = "We left early."
        val long = "We left early so we could catch the last train home."
        assertTrue(beatSeconds(short, 1) < beatSeconds(long, 1))
        assertTrue(beatSeconds(long, 2) < beatSeconds(long, 1))
        assertTrue(beatSeconds(long, 1) < beatSeconds(long, 0))
        val first = DrillPosition().material(pace)
        assertEquals(listOf(4, 5, 3), first.turns.map { it.seconds })
    }

    @Test fun onlyCompletedPracticeAdjustsDifficultyAndReflectionTakesPriority() {
        val first = DrillPosition()
        val second = first.advance()
        assertEquals(first.stage, second.stage)
        assertNotEquals(first.material(viva), second.material(viva))
        val afterThree = second.finished().finished().finished()
        assertEquals(2, afterThree.stage)
        assertEquals(0, afterThree.rated(false).stage)
        assertEquals(2, first.finished().rated(true).stage)
        assertEquals(1, afterThree.finished().rated(false).stage)
        assertTrue(afterThree.material(viva).turns.sumOf { it.seconds } <
            afterThree.rated(false).material(viva).turns.sumOf { it.seconds })
    }

    @Test fun rotationWrapsAndDoesNotAlterOtherDrills() {
        val end = DrillPosition(119, 3)
        val next = end.advance()
        assertEquals(0, next.index)
        assertNotEquals(end.material(pace), next.material(pace))
        for (base in campusDrills - setOf(pace,viva)) assertSame(base, next.material(base))
    }
}
