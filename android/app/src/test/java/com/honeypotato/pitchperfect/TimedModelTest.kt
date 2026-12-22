package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class TimedModelTest {
    private val drill = Panel.Recruiter.exercise(Pressure.Real)
    private val slot = drill.turns.first()
    private fun speech(words: String) = Report("Interview", 102, words.split(" ").size, emptyList(), true,
        transcript = words)
    private fun round(delivery: DeliveryWindow = DeliveryWindow()) =
        TimedQuestions(Panel.Recruiter, Pressure.Real, QuestionTrail(), delivery)

    @Test fun subjectCarriesThroughEveryOpenEndedDrillWithOrWithoutSpeech() {
        val subject = "campus solar power"
        for (exercise in campusDrills) {
            val person = timedRole(exercise.id) ?: continue
            val questions = TimedQuestions(person, Pressure.Real, QuestionTrail(), DeliveryWindow(), subject = subject)
            val opening = questions.opening(exercise)
            assertEquals(subject, opening.subject)
            val first = "What is the biggest obstacle for campus solar power?"
            questions.shown(first)
            val silent = requireNotNull(questions.answered(first, null, exercise.turns[1]))
            assertEquals(subject, silent.subject)
            assertTrue(silent.answer.isEmpty())
            val follow = "Which sites could host solar panels?"
            questions.shown(follow)
            val answer = "We considered the library roof"
            val spoken = requireNotNull(questions.answered(follow, speech(answer), exercise.turns[2]))
            assertEquals(subject, spoken.subject)
            assertEquals(answer, spoken.answer)
            assertEquals(follow, spoken.current)
        }
    }

    @Test fun guidedRoundsNeverSwitchFromTheSelectedSubjectToTheBundledCases() {
        val subject = "solar power"
        for (person in Panel.entries) {
            val schedule = person.exercise(Pressure.Tough).timedDuration(person, Pressure.Tough, 300, QuestionTrail())
            val questions = TimedQuestions(person, Pressure.Tough, QuestionTrail(), DeliveryWindow(), subject = subject)
            var turn = questions.guided(questions.opening(schedule), schedule.turns.first())
            assertEquals(guidedSubject(person, subject), turn.prompt)
            for (slot in schedule.turns.drop(1)) {
                turn = requireNotNull(questions.advance(turn.prompt, null, slot))
                assertTrue(turn.prompt.contains(subject, ignoreCase = true))
                assertEquals(slot.seconds, turn.seconds)
                assertNotEquals("New scenario", turn.instruction)
            }
        }
    }

    @Test fun openEndedDrillsAskForAnOriginalQuestionAndKeepTheTimeBudget() {
        val prep = DeliveryWindow(List(3) { Delivery(103, 5, 0, false) })
        for (exercise in campusDrills.filter { timedRole(it.id) != null }) {
            val person = requireNotNull(timedRole(exercise.id))
            val questions = TimedQuestions(person, Pressure.Real, QuestionTrail(), prep)
            val request = questions.opening(exercise, "Slow down")
            assertEquals(person, request.person)
            assertTrue(request.current.isEmpty())
            assertTrue(request.answer.isEmpty())
            assertTrue("Slow down" in request.focus)
            assertFalse(exercise.turns.first().prompt in request.focus)
            assertEquals(QuestionTone.Guide, request.tone)
            val actual = "How did the campus library choose its new hours?"
            val turn = requireNotNull(questions.generated(request, exercise.turns.first(), actual))
            assertEquals(actual, turn.prompt)
            assertEquals(exercise.turns.first().seconds, turn.seconds)
        }
    }

    @Test fun latestSpeechSetsTheNextRequestAndRetriesNeverDoubleCount() {
        val delivery = DeliveryWindow()
        val q = round(delivery)
        val opening = "How did you handle the student volunteers?"
        val first = "I assigned three volunteers to the main gate"
        val follow = "How did you choose those volunteers?"
        val second = "I have no idea"
        q.shown(opening)
        val request = requireNotNull(q.answered(opening, speech(first), slot))
        assertEquals(first, request.answer)
        assertEquals(opening, request.current)
        assertEquals(2, request.index)
        assertNull(q.generated(request, slot, null))
        assertNull(q.generated(request, slot, opening))
        assertEquals(follow, q.generated(request, slot, follow)?.prompt)
        assertEquals(1, delivery.samples().size)
        q.shown(follow)
        val latest = requireNotNull(q.answered(follow, speech(second), slot))
        assertEquals(listOf(opening, follow), latest.history)
        assertEquals(first, latest.previous)
        assertEquals(second, latest.answer)
        assertEquals(QuestionTone.Guide, latest.tone)
        assertEquals(3, latest.index)
        assertNull(q.answered("What else?", speech(first), null))
    }

    @Test fun longerAnswersKeepTheOpeningAndTheResultWithinThePromptBudget() {
        val q = round()
        val opening = "How did the library queue change?"
        val answer = "We piloted advance bookings. " + "I helped organise the trial. ".repeat(28) +
            "Wait times fell by 12 minutes."
        q.shown(opening)
        val request = requireNotNull(q.answered(opening, speech(answer), slot))
        assertTrue(request.answer.length <= 650)
        assertTrue(request.answer.startsWith("We piloted advance bookings."))
        assertTrue(request.answer.endsWith("Wait times fell by 12 minutes."))
    }

    @Test fun timerOnlyDoesNotMakeUpAnAnswerAndFallbackKeepsTheNewScenario() {
        val q = round()
        val opening = "How would you handle conflicting booking requests?"
        val first = requireNotNull(q.generated(q.opening(drill), slot, opening))
        q.shown(first.prompt)
        val second = requireNotNull(q.answered(opening, null, drill.turns[1]))
        assertEquals("", second.answer)
        assertEquals("", second.previous)
        assertTrue("Timer only" in second.focus)
        assertNull(q.generated(second, slot, ""))
        assertNotEquals(drill.turns[1].prompt, q.guided(second, drill.turns[1]).prompt)
    }
}
