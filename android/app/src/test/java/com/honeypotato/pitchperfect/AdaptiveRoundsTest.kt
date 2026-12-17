package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class AdaptiveRoundsTest {
    private val panel = Panel.Recruiter
    private val base = panel.exercise(Pressure.Real)
    private val opening = base.turns.first().prompt
    private val second = base.turns[1]
    private fun take(text: String) =
        Report("Interview", 85, text.split(" ").size, emptyList(), true, transcript = text)

    @Test fun featuredDrillStartsWithGoalThenFollowsLearning() {
        for((mode,first) in mapOf("Viva" to "viva","Interview" to "placement","Pitch" to "pitch")){
            val initial=PipMemory().choose(Focus.Auto,mode,emptySet())
            assertEquals(first,warmupPick(initial,0).id)
            val ids=warmupOrder(mode).indices.map{warmupPick(initial,it).id}
            assertEquals(ids.size,ids.distinct().size)
            assertEquals("pace",warmupPick(PipMemory().choose(Focus.Pace,mode,emptySet()),2).id)
            assertEquals(first,warmupPick(PipMemory().rate(mode,first,false).choose(Focus.Auto,mode,emptySet()),1).id)
            assertNotEquals(first,warmupPick(PipMemory().rate(mode,first,true).choose(Focus.Auto,mode,emptySet()),1).id)
        }
    }

    @Test fun recentOpeningsAndDeliveryGuideTheNextSetup() {
        for (person in Panel.entries) {
            val trail = QuestionTrail()
            val first = adaptivePanelRound(person, Pressure.Real, 0, trail, emptyList())
            assertEquals(person.opening, first.turns.first().prompt)
            trail.note(person.opening)
            val next = adaptivePanelRound(person, Pressure.Real, 0, trail, emptyList())
            assertNotEquals(person.opening, next.turns.first().prompt)
            val difficult = List(3) { Delivery(104, 4, 0, false) }
            val shorter = adaptivePanelRound(person, Pressure.Real, 0, QuestionTrail(), difficult)
            assertTrue(shorter.turns.first().prompt.length <= person.opening.length)
            assertTrue(shorter.turns.all { it.seconds == Pressure.Real.seconds })
        }
    }

    @Test fun sameScenarioDifferentAnswersProduceDifferentTimedProbes() {
        fun respond(text: String): Turn {
            val questions = TimedQuestions(panel, Pressure.Real, QuestionTrail(), DeliveryWindow())
            questions.shown(opening)
            return requireNotNull(questions.advance(opening, take(text), second))
        }
        val team = respond("We fixed a bug as a team")
        val individual = respond("I fixed a bug for our team")
        assertNotEquals(team.prompt, individual.prompt)
        assertNotEquals(second.prompt, team.prompt)
        assertEquals(second.seconds, team.seconds)
        assertEquals("One detail is enough", respond("I have no idea").instruction)
    }

    @Test fun timerOnlyDoesNotInventAnAnswerOrLoseTheCustomScenario() {
        val regular = TimedQuestions(panel, Pressure.Real, QuestionTrail(), DeliveryWindow())
        assertEquals(second, regular.advance(opening, null, second))
        val custom = base.withOpening("  What did you learn at your internship? ")
        assertEquals("What did you learn at your internship?", custom.turns.first().prompt)
        assertEquals(custom.question, custom.turns.first().prompt)
        val questions = TimedQuestions(panel, Pressure.Real, QuestionTrail(), DeliveryWindow(), true)
        assertNotEquals(second.prompt, questions.advance(custom.question, null, second)?.prompt)
    }

    @Test fun recencyAndRatesCarryAcrossRoundsWithoutStoringSpeech() {
        val history = DeliveryWindow()
        val questions = TimedQuestions(panel, Pressure.Real, QuestionTrail(), history)
        val answer = take("We fixed a bug as a team")
        val next = requireNotNull(questions.advance(opening, answer, second))
        questions.shown(next.prompt)
        val last = requireNotNull(questions.advance(next.prompt, answer, base.turns.last()))
        assertNotEquals(next.prompt, last.prompt)
        assertNull(questions.advance(last.prompt, answer, null))
        assertEquals(3, history.samples().size)
        assertNull(timedRole("clarity"))
        assertNull(timedRole("pace"))
    }
}
