package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class AdaptivePlanTest {
    private val steady = Report("Pitch", 100, 22, emptyList(), true)
    private val quick = steady.copy(words = 32)
    private val filler = steady.copy(events = listOf(Moment(6, "Possible filler · um", "")))
    private val pause = steady.copy(events = listOf(Moment(30, "Long pause", "")))

    private fun plan(vararg replies: Report) =
        suggestion(Focus.Auto, "Pitch", replies.toList())

    @Test fun aNewSignalBeatsAnIsolatedOlderOne() {
        assertEquals(Focus.Flow, plan(pause, quick, steady).focus)
        assertEquals(Focus.Pace, plan(quick, pause, steady).focus)
    }

    @Test fun aRecurringSignalBeatsOneUnusualTake() {
        val result = plan(quick, filler, filler)
        assertEquals(Focus.Fillers, result.focus)
        assertTrue(result.reason.contains("earlier"))
        assertEquals(Focus.Pace, plan(quick, quick, filler).focus)
    }

    @Test fun oneCleanAnswerMovesOnAndTwoRetireTheOldSignal() {
        val first = plan(steady, quick, quick)
        assertEquals(Focus.Clarity, first.focus)
        assertTrue(first.reason.contains("this time"))
        val second = plan(steady, steady, quick)
        assertEquals(Focus.Clarity, second.focus)
        assertTrue(second.reason.contains("Two answers"))
        assertEquals(Focus.Pace, plan(quick, steady, steady).focus)
    }

    @Test fun slowDeliveryAndUserDefinedPaceAreRespected() {
        assertEquals(Focus.Clarity, plan(steady.copy(words = 5)).focus)
        assertEquals(Focus.Clarity, plan(quick.copy(target = 192)).focus)
        assertEquals(Focus.Pace, plan(quick.copy(target = 191)).focus)
        assertEquals(Focus.Clarity, plan(quick.copy(target = 200), quick).focus)
    }

    @Test fun noSignalFromUnusableTakesOrOtherModes() {
        assertEquals(Focus.Auto, plan(quick.copy(voice = false), filler.copy(duration = 49),
            pause.copy(words = 0), quick.copy(topic = "Interview")).focus)
        assertEquals(Focus.Auto, plan().focus)
        assertEquals(Focus.Flow, plan(steady.copy(voice = false), pause).focus)
    }

    @Test fun multipleEventsWithinOneTakeAreNotMultipleVotes() {
        assertEquals(Focus.Flow, plan(pause, filler.copy(events = List(8) { filler.events.first() })).focus)
        assertEquals(Focus.Fillers, plan(filler, pause, filler).focus)
    }

    @Test fun explicitChoiceSurvivesNewHistoryAndOnlyAutomaticModeRecomputes() {
        val records = listOf(pause, pause, pause)
        assertEquals(Focus.Pace, suggestion(Focus.Pace, "Pitch", records).focus)
        assertEquals(Focus.Flow, suggestion(Focus.Auto, "Pitch", records).focus)
    }
}
