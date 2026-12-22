package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class PanelDetailsTest {
    private fun ask(role: Panel, answer: String, question: String=role.opening,
                    tone: QuestionTone=QuestionTone.Explore, previous: String="") =
        frameQuestion(role,"en",answer,question,QuestionTrail(),tone,previous).fallback

    @Test fun allRolesHaveAFullSetOfDistinctOpeningsAndPressureLevels(){
        for(role in Panel.entries){
            assertTrue(panelCaseCount(role)>=12)
            val openings=(0 until panelCaseCount(role)).map { i ->
                val variants=Pressure.entries.map{ panelDrill(role,it,i) }
                assertEquals(1,variants.map{ it.turns.first().prompt }.distinct().size)
                assertTrue(variants.all{it.turns.all{t->t.prompt.isNotBlank()}})
                assertNotEquals(variants.first().turns[1].prompt,variants.last().turns[1].prompt)
                variants.first().turns.first().prompt
            }
            assertEquals(openings.size,openings.distinct().size)
        }
    }

    @Test fun threeAnswersToTheSameRelocationQuestionLeadToDifferentDecisions(){
        val role=Panel.Recruiter
        assertTrue("WhatsApp" in ask(role,"I would notify students through whats app"))
        assertTrue("slots" in ask(role,"I would reschedule the interviews in batches"))
        assertTrue("venue" in ask(role,"I would ask the placement coordinator for approval",tone=QuestionTone.Guide))
        assertTrue("unanswered" in ask(role,"I would call the candidates"))
        assertTrue("never reply" in ask(role,"I would track who replies to the messages"))
    }

    @Test fun aShortAnswerCanKeepTheTopicAndANewAnswerCanChangeIt(){
        val first="I sent an email"
        val next=ask(Panel.Recruiter,"Yes","Who did you contact?",previous=first)
        assertTrue("email" in next)
        assertTrue("trace" in ask(Panel.Recruiter,"I fixed a bug","What happened?",previous=first))
        assertFalse("hall" in ask(Panel.Recruiter,"Yes","How did you handle feedback?"))
        assertFalse("venue" in ask(Panel.Recruiter,"I asked for approval","Who proposed the change?"))
    }

    @Test fun allRolesProbeConcreteActionsAndRespectTheSpeakingCue(){
        for((person,answer,expected) in listOf(
            Triple(Panel.Examiner,"I used a control group","comparison"),
            Triple(Panel.Client,"Our committee will decide","decision maker"),
            Triple(Panel.Judge,"I built a working demo","input"),
            Triple(Panel.Recruiter,"I divided the work","teammate"),
            Triple(Panel.Debater,"I support a ban","exception")
        )){
            assertTrue(ask(person,answer).contains(expected))
            val guide=ask(person,answer,tone=QuestionTone.Guide)
            val challenge=ask(person,answer,tone=QuestionTone.Stretch)
            assertNotEquals(guide,challenge)
            assertTrue(guide.split(" ").size<=11)
        }
    }

    @Test fun theLatestSpokenActionReplacesTheEarlierOneWithoutRepeating(){
        val history=QuestionTrail()
        var q=Panel.Recruiter.opening
        var prior=""
        val issued=mutableSetOf(q)
        for(answer in listOf("I will send an SMS","I will look for replies","Then I will phone the students","I will send an SMS")){
            history.note(q)
            q=frameQuestion(Panel.Recruiter,"en",answer,q,history,QuestionTone.Explore,prior).fallback
            assertTrue(issued.add(q))
            prior=answer
        }
    }

    @Test fun aTenQuestionRoundStaysFreshEvenWithMinimalAnswers(){
        for(panel in Panel.entries) for(tone in QuestionTone.entries){
            val trail=QuestionTrail()
            val seen=mutableSetOf<String>()
            var question=panel.opening
            repeat(10){
                assertTrue("$panel $tone $question",seen.add(questionKey(question)))
                trail.note(question)
                question=frameQuestion(panel,"en","yes",question,trail,tone).fallback
            }
        }
    }
}
