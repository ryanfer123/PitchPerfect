package com.honeypotato.pitchperfect

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ReadingTest {
    @Test fun fittingProtectsTheOpeningAndEnding() {
        val lines = listOf("Who needs a book?", "Here is another long sentence.", "Students share books.", "Join us.")
        val script = fitSentences(lines, 9)
        assertEquals("Who needs a book? Students share books. Join us.", script)
        assertEquals(9, wordCount(script))
        assertFalse(TimedDraft("Far too short.", 30, 120).fits)
    }

    @Test fun shortDraftGetsAnExtraExample() = runBlocking {
        val result = composeTimedDraft("Books", ScriptStyle.Talk, 30, 80) { _, pass ->
            if (pass == 0) "Who needs a book? Come to our student book exchange today."
            else "Bring a textbook that you used last term and share it with a junior. Find a book that you will need this term and borrow it for the semester."
        }
        assertTrue(result.fits)
        assertTrue(result.text.startsWith("Who needs"))
        assertTrue(result.text.endsWith("exchange today."))
        assertTrue(result.text.contains("textbook"))
    }

    @Test fun noBackwardsMotionOrJumps() {
        val travel = LineTravel(floatArrayOf(0f, .01f, .38f, .39f, .98f, 1f))
        var previous = 0f
        for (i in 0..10000) {
            val distance = travel.distance(i/10000f)
            assertTrue(distance >= previous && distance - previous < .02f)
            previous = distance
        }
        assertEquals(5f, previous, .0001f)
        assertEquals("1:30", readingTime(90000L))
    }

    @Test fun freshRoundForEveryDrill() {
        for (base in campusDrills) {
            val rounds = (0..3).map { DrillPosition(it).material(base) }
            assertEquals(base.id, 4, rounds.map { it.turns }.distinct().size)
            assertEquals(base.id, 4, rounds.map { it.question }.distinct().size)
        }
        for (person in Panel.entries) for (level in Pressure.entries) {
            val openers = (0..3).map { panelDrill(person, level, it).turns.first().prompt }
            assertEquals(4, openers.distinct().size)
        }
        for (mode in wordModes.keys + "Word duel") {
            val deck = wordDeck(mode)
            assertTrue(deck.size >= if (mode == "Word duel") 16 else 10)
            assertEquals(deck.size, deck.map { it.clue }.distinct().size)
        }
    }
}
