package com.honeypotato.pitchperfect

import org.junit.Test
import org.junit.Assert.*

class QuestionBehaviourTest {
    @Test fun proposedProjectAndNumericSubstringsStayGrounded(){
        val trail=QuestionTrail()
        val answer="We plan to test a prototype at 150 shops"
        val f=frameQuestion(Panel.Judge,"en",answer,"",trail)
        assertTrue("could try" in f.fallback)
        assertEquals(f.fallback,f.finish("How did the 15 shops pay?","",trail))
        assertEquals("How would you approach 150 shops?",f.finish("How would you approach 150 shops?","",trail))
    }
    @Test fun allTimedRolesHaveIndependentRounds(){
        for(level in Pressure.entries){
            val questions=Panel.entries.flatMap{role->
                (0..7).flatMap{round->
                    val drill=panelDrill(role,level,round)
                    assertTrue(drill.turns.all{it.seconds==level.seconds})
                    assertEquals(3,drill.turns.size)
                    drill.turns.map{questionKey(it.prompt)}
                }
            }
            assertEquals(120,questions.toSet().size)
        }
    }

    @Test fun noThreeTurnLoopEvenWithNoModelAndNoNewDetails(){
        for(role in Panel.entries)for(code in listOf("en","mr","ta","hi")){
            val trail=QuestionTrail()
            val questions=(1..6).map{
                frameQuestion(role,code,"","",trail).fallback.also(trail::note)
            }
            assertEquals("$code $role $questions",6,questions.distinct().size)
            assertTrue(questions.all{it.endsWith("?")})
        }
    }

    @Test fun rejectsRephrasedQuestionsAcrossSessions(){
        var ids=listOf<String>()
        val trail=QuestionTrail{ids=it}
        trail.note("Try starting with a verb. What did you personally contribute?")
        assertTrue(ids.none{it.contains("contribute")})
        val restored=QuestionTrail(ids)
        val frame=frameQuestion(Panel.Recruiter,"en","We won as a team.","",restored)
        assertFalse("personally" in frame.fallback)
        assertEquals("Name the task. "+frame.fallback,
            frame.finish("Name the task. What was your own role? Who helped?","",restored))
        assertEquals(frame.fallback,frame.finish("You sound nervous. Can you clarify?","",restored))
        assertEquals("Which tool did you use?",frame.finish("Which tool did you use? Why?","",restored))
    }

    @Test fun challengesNeedMoreThanARephrasedRequestForDetail(){
        val trail=QuestionTrail()
        val frame=frameQuestion(Panel.Judge,"en","We saved time because we added a counter","",trail,QuestionTone.Stretch)
        assertEquals("Would that time saving hold if demand doubled?",
            frame.finish("Could you tell me what kind of counter was opened?","",trail))
        assertEquals("How would you rule out another explanation?",
            frame.finish("How would you rule out another explanation?","",trail))
        trail.note("Which students did you ask first?")
        assertTrue(trail.repeated("Who were those thirty classmates?",""))
    }

    @Test fun variesQuestionStemsAndAvoidsAskingForTheCauseAgain(){
        val trail=QuestionTrail()
        trail.note("What if no one agreed?")
        val frame=frameQuestion(Panel.Judge,"en","We saved time because we added a counter","",trail)
        assertEquals(frame.fallback,frame.finish("What if it rained?","",trail))
        assertEquals(frame.fallback,frame.finish("What was the specific action that caused that time drop?","",trail))
        assertEquals(frame.fallback,frame.finish("How did you time that?","",trail))
        val probe=frameQuestion(Panel.Judge,"en","We saved time","",trail,QuestionTone.Explore)
        assertEquals("How did you time that?",probe.finish("How did you time that?","",trail))
    }

    @Test fun rejectsInventedEventsButAllowsAWhatIf(){
        val trail=QuestionTrail()
        val frame=frameQuestion(Panel.Judge,"en","We shortened the wait from ten minutes to five","",trail)
        assertEquals(frame.fallback,frame.finish("How did you handle the increased traffic?","",trail))
        assertEquals("What if traffic doubled?",frame.finish("You mentioned the Arbor class. What if traffic doubled?","",trail))
        assertEquals("What if you faced increased traffic?",frame.finish("What if you faced increased traffic?","",trail))
        assertEquals(frame.fallback,frame.finish("Why did 45 people leave?","",trail))
    }

    @Test fun probeMatchesContentAndRole(){
        fun ask(role:Panel,text:String)=frameQuestion(role,"en",text,"",QuestionTrail()).fallback
        assertTrue("personally" in ask(Panel.Recruiter,"We fixed a bug as a team"))
        assertFalse("personally" in ask(Panel.Recruiter,"I fixed a bug for our team"))
        assertTrue("missing" in ask(Panel.Examiner,"We surveyed our classmates"))
        assertTrue("cost" in ask(Panel.Judge,"We charge a small price"))
        assertTrue("control" in ask(Panel.Examiner,"We tested our model"))
        assertTrue("consent" in ask(Panel.Judge,"Personal data and privacy"))
        assertTrue("समय" in frameQuestion(Panel.Examiner,"hi","पाँच मिनट लगे","",QuestionTrail()).fallback)
    }

    @Test fun identicalWordsRespondToIndividualBaseline(){
        val answer="I tested the sample because we needed to compare both readings"
        val now=Delivery(99,5,0,false)
        val typical=List(4){Delivery(100,5,0,false)}
        val changed=List(4){Delivery(160,0,0,false)}
        assertEquals(QuestionTone.Stretch,questionTone(answer,now,typical))
        assertEquals(QuestionTone.Guide,questionTone(answer,now,changed))
        assertEquals(QuestionTone.Explore,questionTone(answer,typical.first(),typical,previous=QuestionTone.Guide))
        assertEquals(QuestionTone.Stretch,questionTone(answer,typical.first(),typical,previous=QuestionTone.Explore))
        val focus=frameQuestion(Panel.Examiner,"en",answer,"",QuestionTrail(),questionTone(answer,now,changed))
        val stretch=frameQuestion(Panel.Examiner,"en",answer,"",QuestionTrail(),questionTone(answer,now,typical))
        assertNotEquals(focus.fallback,stretch.fallback)
        assertTrue(focus.tone.rate<stretch.tone.rate)
    }

    @Test fun oneWeakSignalDoesNotTriggerGuidance(){
        val answer="I would compare the two samples"
        for(sample in listOf(Delivery(80,0,0,false),Delivery(140,5,0,false),Delivery(140,0,0,true),Delivery(140,0,6,false))){
            assertEquals(QuestionTone.Explore,questionTone(answer,sample,List(4){Delivery(140,0,0,false)}))
        }
        assertEquals(QuestionTone.Explore,questionTone(answer,Delivery(80,5,0,false,1),
            List(5){Delivery(140,0,0,false)}))
        assertEquals(QuestionTone.Explore,questionTone("Maybe we need a different sample"))
        assertEquals(QuestionTone.Guide,questionTone("I I guess we tried"))
        assertEquals(QuestionTone.Guide,questionTone("Mujhe pata nahi"))
        assertEquals(QuestionTone.Guide,questionTone("मला माहित नाही"))
        assertEquals(QuestionTone.Guide,questionTone("எனக்கு தெரியவில்லை"))
        assertEquals(QuestionTone.Guide,questionTone("I don't know",pressure=Pressure.Tough))
        assertEquals(QuestionTone.Guide,questionTone("We measured twice because the first trial looked odd",pressure=Pressure.Easy))
    }

    @Test fun trailingSilenceAndUnreliableAudioStayOut(){
        val report=Report("Viva",120,17,listOf(Moment(90,"Long pause","")),true,wordStarts=listOf(0,45,89))
        assertEquals(0,Delivery.from(report)!!.pauses)
        assertEquals(5,Delivery.from(report.copy(wordStarts=listOf(0,45,116)))!!.pauses)
        assertNull(Delivery.from(report.copy(voice=false)))
        assertNull(Delivery.from(report.copy(duration=20)))
    }
}
