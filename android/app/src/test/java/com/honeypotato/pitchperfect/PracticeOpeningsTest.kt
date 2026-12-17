package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class PracticeOpeningsTest {
    private val initial=Report("Interview",160,30,emptyList(),true,date=1L,
        transcript="We worked as a team to solve our biggest problem.")
    private val bank=listOf("What made you pick your course?","How do you organise a project?")

    @Test fun adaptsOnlyToCompletedSpeechWithinTheSameMode(){
        val memory=PipMemory().learn(initial)
        val opening=memory.openings.getValue("Interview")
        assertEquals(OpeningAngle.Ownership,opening.angle)
        assertEquals(QuestionTone.Explore,opening.tone)
        assertTrue(opening.prompts("Interview").first().contains("team"))
        assertNull(memory.openings["Pitch"])
        assertEquals(memory,memory.learn(initial.copy(date=2L,transcript="A survey"),interrupted=true))
        assertEquals(memory,memory.learn(initial.copy(date=2L,voice=false)))
        val updated=memory.learn(initial.copy(date=2L,
            transcript="I reduced the queue from ten minutes to five because I opened a counter."))
        val next=updated.openings.getValue("Interview")
        assertEquals(OpeningAngle.Timing,next.angle)
        assertEquals(QuestionTone.Stretch,next.tone)
        assertTrue(next.prompts("Interview").first().contains("waiting time"))
        assertTrue(updated.samples.all{it.transcript.isEmpty()})
    }

    @Test fun usesDeliveryToScaleTheNextQuestion(){
        val harder=initial.copy(transcript="I measured the result twice because the readings differed.")
        val softer=harder.copy(events=listOf(Moment(0,"Long pause","")),voiceFade=true)
        assertEquals(QuestionTone.Stretch,openingPlan(harder,emptyList()).tone)
        assertEquals(QuestionTone.Guide,openingPlan(softer,emptyList()).tone)
    }

    @Test fun restoresUnseenPromptsAheadOfPreviouslyViewedOnes(){
        var saved=emptyList<String>()
        val opening=openingPlan(initial,emptyList())
        val original=practiceDeck("Interview",bank,opening,QuestionTrail())
        val seen=original.indices.map{
            val history=QuestionTrail(saved){saved=it}
            practiceDeck("Interview",bank,opening,history).first().also{history.note(it)}
        }
        assertEquals(original,seen)
        assertEquals(original.first(),practiceDeck("Interview",bank,opening,QuestionTrail(saved)).first())
        assertEquals(bank,practiceDeck("Interview",bank,null,QuestionTrail()))
        assertFalse(saved.any{it.contains("team")})
    }
}
