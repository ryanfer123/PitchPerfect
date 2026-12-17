package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class QuickTakeTest {
    private val take = Report("Pitch", 84, 6, emptyList(), true, transcript = "the lunch queue saves us time")
    private val story = Story("Pitch", "How?", listOf("lunch", "token", "time"))

    @Test fun onlyCountsWholeSpokenKeywords() {
        assertTrue(quickTakeTip(take.copy(transcript = "lunch tokens time"), story).contains("missed token"))
        assertTrue(quickTakeTip(take.copy(transcript = "lunch TOKEN time"), story).contains("all three"))
    }

    @Test fun neverCreditsSilenceOrEmptyRecognition() {
        assertTrue(quickTakeTip(take.copy(voice = false), story).contains("didn’t catch"))
        assertTrue(quickTakeTip(take.copy(transcript = ""), line = "lunch").contains("didn’t catch"))
    }

    @Test fun checksReadingWordsWithoutScoringAccent() {
        assertTrue(quickTakeTip(take, line = "Lunch queue, token and time.").contains("“token”"))
        assertFalse(quickTakeTip(take, line = "The lunch queue!").contains("pick up"))
    }

    @Test fun deliveryCuesUseActualTake() {
        val pause = Moment(40, "Long pause", "Connect the ideas")
        assertEquals(pause.tip, quickTakeTip(take.copy(events = listOf(pause))))
        assertTrue(quickTakeTip(take.copy(voiceFade = true)).contains("last few words"))
    }

    @Test fun explicitAppendPreservesDraftAndRejectsOverflow() {
        assertEquals("We tried lunch", appendTake("We tried  ", " lunch "))
        assertNull(appendTake("keep", " "))
        assertEquals(650, appendTake("a".repeat(648), "b")?.length)
        assertNull(appendTake("a".repeat(649), "b"))
    }
}
