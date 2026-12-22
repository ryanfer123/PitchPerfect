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

    @Test fun modelGetsContextWithoutAProposedQuestion()=kotlinx.coroutines.runBlocking {
        val request=openingRequest("Interview",OpeningPlan(OpeningAngle.Ownership,QuestionTone.Guide),
            Focus.Flow,bank,60,"Backend engineering")
        val actual=practiceQuestion(request,QuestionTrail(),{error("Used guided pool")}){sent->
            assertEquals(Panel.Recruiter,sent.person)
            assertEquals(QuestionTone.Guide,sent.tone)
            assertEquals("Backend engineering",sent.subject)
            assertFalse(sent.focus.contains("team project"))
            assertTrue(sent.focus.contains("60 second"))
            assertTrue(sent.focus.contains(Focus.Flow.title))
            assertEquals(bank,sent.history)
            assertEquals("",sent.current)
            "Which backend engineering decision did you lead on a group assignment?"
        }
        assertFalse(actual.guided)
        assertTrue(actual.text.contains("group assignment"))
    }

    @Test fun repeatedGenerationGetsAnotherChanceBeforeUsingGuidedMode()=kotlinx.coroutines.runBlocking {
        val request=openingRequest("Viva",null,Focus.Auto,emptyList(),90,"Thermodynamics")
        val trail=QuestionTrail().apply{note(bank.first())}
        var attempts=0
        val result=practiceQuestion(request,trail,{error("Unexpected fallback")}){sent->
            attempts++
            if(attempts==1)bank.first() else {
                assertTrue(bank.first() in sent.history)
                "Which alternative measurement would you trust?"
            }
        }
        assertEquals(2,attempts)
        assertFalse(result.guided)
        assertEquals(PracticeQuestion(bank.last(),true),practiceQuestion(request,trail,{bank.last()}){null})
    }

    @Test(expected=kotlinx.coroutines.CancellationException::class)
    fun cancelledGenerationNeverReplacesNewSelection()=kotlinx.coroutines.runBlocking {
        practiceQuestion(openingRequest("Pitch",null,Focus.Auto,emptyList(),90,"Campus composting"),QuestionTrail(),
            {error("A cancelled request must never fall back")}){throw kotlinx.coroutines.CancellationException("switched")}
        Unit
    }

    @Test fun transientSubjectsStayWithOneOwnerAndOneMode(){
        val subjects=PracticeSubjects()
        assertEquals("",subjects["alex","Pitch"])
        subjects.select("alex","Pitch","   Campus   transport   ")
        subjects.select("alex","Viva","रसायनशास्त्र")
        assertEquals("Campus transport",subjects["alex","Pitch"])
        assertEquals("रसायनशास्त्र",subjects["alex","Viva"])
        assertEquals("",subjects["alex","Interview"])
        assertEquals("",subjects["sam","Pitch"])
        subjects.clear()
        assertEquals("",subjects["alex","Viva"])
    }

    @Test(expected=IllegalArgumentException::class)
    fun cannotStartWithBlankTopic(){
        openingRequest("Pitch",null,Focus.Auto,emptyList(),60,"   ")
    }

    @Test fun guidedQuestionsStayWithinTheSubject()=kotlinx.coroutines.runBlocking {
        for(mode in listOf("Pitch","Viva","Interview")){
            val trail=QuestionTrail()
            val first=subjectOpening(mode,"Railway safety",trail)
            assertTrue(first.contains("Railway safety",ignoreCase=true))
            trail.note(first)
            val second=subjectOpening(mode,"Railway safety",trail)
            assertTrue(second.contains("Railway safety"))
            assertNotEquals(first,second)
            val reply=voiceReply(null,"en",mode,1,second,"We tested the brakes","",subject="Railway safety")
            assertTrue(reply.contains("Railway safety"))
        }
    }
}
