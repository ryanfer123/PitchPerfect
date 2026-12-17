package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class PersonalCoachTest {
    private fun answer(mode:String="Viva",words:Int=20,label:String="")=
        Report(mode,100,words,if(label.isBlank()) emptyList() else listOf(Moment(5,label,"")),true)
    @Test fun noRecentSpeechMeansNoInferredWeakness(){
        assertEquals(Focus.Auto,suggestion(Focus.Auto,"Viva",listOf(answer(words=0),answer("Pitch",45))).focus)
    }
    @Test fun sameModeAndLastThreeOnly(){
        val sample=listOf(answer(words=40),answer(label="Long pause"),answer(label="Long pause"),
            answer(words=45),answer(words=50))
        assertEquals(Focus.Flow,suggestion(Focus.Auto,"Viva",sample).focus)
        assertEquals(Focus.Pace,suggestion(Focus.Auto,"Viva",sample.take(1)).focus)
    }
    @Test fun manualChoiceWinsAndChangesDrillAndPrompt(){
        val plan=suggestion(Focus.Fillers,"Pitch",listOf(answer("Pitch",45)))
        assertEquals("clarity",plan.drill)
        assertTrue(plan.focus.cue in trainerPrompt(TrainerContext("Pitch","What did you build?",45,175,plan=plan),emptyList(),"help"))
        assertEquals("placement",suggestion(Focus.Clarity,"Interview",emptyList()).drill)
    }
    @Test fun repeatedFillersCountPerTake(){
        val take=answer(label="Possible filler · um")
        assertEquals(Focus.Fillers,suggestion(Focus.Auto,"Viva",listOf(take,take)).focus)
    }
}
