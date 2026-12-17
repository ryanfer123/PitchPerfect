package com.honeypotato.pitchperfect
import org.junit.Test
import org.junit.Assert.*
import kotlinx.coroutines.runBlocking
class VoiceLogicTest {
    @Test fun questionsCoverAllModesAndLanguages(){
        for(code in listOf("en","hi","mr","ta")){
            assertEquals(3,listOf("Interview","Pitch","Viva").map{spokenQuestion(code,it)}.distinct().size)
            assertEquals(3,(1..3).map{spokenQuestion(code,"Viva",it)}.distinct().size)
            assertTrue(spokenPrompt(code,"Pitch","question","x".repeat(3000),"y".repeat(4000)).length<1600)
        }
    }
    @Test fun noModelStillAsksAFollowUp()=runBlocking{
        assertTrue(voiceReply(null,"hi","Viva",1,"","उत्तर","").endsWith("?"))
    }

    @Test fun trainingOffersAdviceInsteadOfAskingAnotherPanelQuestion()=runBlocking{
        val plan=Suggestion(Focus.Pace,"","Pitch")
        for(code in listOf("en","hi","mr","ta")){
            assertFalse(coachWelcome(code)==spokenQuestion(code,"Interview"))
            val starters=coachStarters(code)
            assertEquals(setOf(Focus.Flow,Focus.Pace),starters.map{it.second}.toSet())
            for((text,goal) in starters){
                val answer=coachGuidance(null,code,plan,goal,text,"",1)
                assertTrue(answer.length>20)
                assertFalse(answer.contains("?"))
                assertEquals(goal,coachingFocus(text,Focus.Auto))
                assertTrue(campusDrills.any{it.id==goal.drill})
            }
        }
    }
    @Test fun aNewConcernOverridesThePlanAndVagueFollowupsKeepTheLastTopic(){
        assertEquals(Focus.Fillers,coachingFocus("Can you help with my filler words?",Focus.Pace))
        assertEquals(Focus.Voice,coachingFocus("My voice fades at the end",Focus.Flow))
        assertEquals(Focus.Posture,coachingFocus("Should I sit up straight?",Focus.Voice))
        assertEquals(Focus.Flow,coachingFocus("I go blank",Focus.Auto))
        assertEquals(Focus.Flow,coachingFocus("Give me another example",Focus.Flow))
        assertEquals(Focus.Clarity,coachingFocus("Help me start",Focus.Flow))
        assertEquals(Focus.Clarity,coachingFocus("Help",Focus.Auto))
    }
}
