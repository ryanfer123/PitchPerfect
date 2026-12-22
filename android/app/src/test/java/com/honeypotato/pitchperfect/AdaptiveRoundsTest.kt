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

    @Test fun timedDurationBalancesEveryBudgetWithoutDroppingSeconds() {
        for (person in Panel.entries) for (level in Pressure.entries) {
            val first = person.exercise(level)
            for (seconds in listOf(60, 120, 180, 300)) {
                val timed = first.timedDuration(person, level, seconds, QuestionTrail())
                val slots = timed.turns.map { it.seconds }
                assertEquals(seconds, slots.sum())
                assertTrue(slots.all { it in 15..30 })
                assertTrue(slots.max() - slots.min() <= 1)
                if (seconds % level.seconds == 0) assertTrue(slots.all { it == level.seconds })
                assertEquals(first.turns.first().prompt, timed.turns.first().prompt)
                assertEquals(slots.size, timed.turns.map { questionKey(it.prompt) }.distinct().size)
            }
        }
    }

    @Test fun fiveMinutesKeepsGeneratingFollowUpsFromTheLatestAnswer() {
        val schedule = panel.exercise(Pressure.Tough).timedDuration(panel, Pressure.Tough, 300, QuestionTrail())
        val questions = TimedQuestions(panel, Pressure.Tough, QuestionTrail(), DeliveryWindow())
        assertEquals(20, schedule.turns.size)
        var current = schedule.turns.first()
        for (index in schedule.turns.indices) {
            questions.shown(current.prompt)
            val answer = "I tested prototype $index"
            val slot = schedule.turns.getOrNull(index + 1)
            val request = questions.answered(current.prompt, take(answer), slot)
            if (slot == null) {
                assertNull(request)
                break
            }
            requireNotNull(request)
            assertEquals(current.prompt, request.current)
            assertEquals(answer, request.answer)
            assertEquals(index + 2, request.index)
            assertTrue("${slot.seconds}-second" in request.focus)
            val question = "How did prototype $index perform?"
            current = requireNotNull(questions.generated(request, slot, question))
            assertEquals(question, current.prompt)
            assertEquals(slot.seconds, current.seconds)
        }
    }

    @Test fun fiveMinuteGuidedRoundsRetainCustomOpeningsAndAvoidRepeatedProbes() {
        for (person in Panel.entries) for (level in Pressure.entries) {
            val opener = "Which issue did you fix?"
            val timed = person.exercise(level).withOpening(opener).timedDuration(person, level, 300, QuestionTrail())
            val guided = TimedQuestions(person, level, QuestionTrail(), DeliveryWindow(), custom = true)
            var current = timed.turns.first()
            assertEquals(opener, current.prompt)
            val seen = mutableSetOf<String>()
            for (index in timed.turns.indices) {
                guided.shown(current.prompt)
                assertTrue("$person $level $index ${current.prompt}", seen.add(questionKey(current.prompt)))
                val next = guided.advance(current.prompt, take("I fixed a bug during our trial"),timed.turns.getOrNull(index + 1))
                if (index == timed.turns.lastIndex) assertNull(next) else {
                    current = requireNotNull(next)
                    if (current.instruction != "New scenario") assertNotEquals(timed.turns[index+1].prompt, current.prompt)
                }
            }
        }
    }
}
