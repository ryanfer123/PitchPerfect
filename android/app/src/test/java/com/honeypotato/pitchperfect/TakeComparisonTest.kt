package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class TakeComparisonTest {
    private val prior=Report("Interview",300,92,emptyList(),true,question="Tell me about a challenge.",date=1L)
    private val now=prior.copy(date=3L,words=78)
    private fun pairs(vararg takes:Report)=comparableTakes(takes.toList(),takes.mapNotNull{it.summary()})

    @Test fun matchesStoredCopiesWithoutRelyingOnOrderOrIdentity(){
        val middle=prior.copy(date=2L,question="  ${prior.question}  ")
        val report=now.copy(transcript="Only here",wordStarts=listOf(0),levels=listOf(1f))
        val result=pairs(middle,report,prior)
        assertEquals(mapOf(3L to middle,2L to prior),result)
        assertNull(result[1L])
    }
    @Test fun differentPromptsOrSettingsDoNotMatch(){
        for(other in listOf(prior.copy(topic="Pitch"),prior.copy(question="Different question"),
            prior.copy(limit=600),prior.copy(target=145),prior.copy(date=0L),prior.copy(date=3L))){
            assertTrue(pairs(other,now).isEmpty())
        }
        assertTrue(pairs(prior.copy(question=""),now.copy(question=" ")).isEmpty())
    }
    @Test fun onlyCompletedTakesInActiveMemory(){
        for(other in listOf(prior.copy(duration=99),prior.copy(words=4),prior.copy(voice=false))){
            assertTrue(pairs(other,now).isEmpty())
        }
        assertTrue(comparableTakes(listOf(prior,now),listOf(now)).isEmpty())
        assertTrue(comparableTakes(listOf(prior,now),listOf(prior)).isEmpty())
        assertTrue(comparableTakes(listOf(prior,now),listOf(prior.copy(words=60),now)).isEmpty())
        assertTrue(pairs(now,prior,prior).isEmpty())
    }
    @Test fun skipsInterveningUnrelatedTakes(){
        val other=prior.copy(date=2L,question="What did you study?")
        assertEquals(prior,pairs(now,other,prior)[3L])
    }
    @Test fun paceAlertTakesPriority(){
        assertTrue(comparisonCue(now,prior).contains("Within"))
        assertTrue(comparisonCue(prior,now).contains("175"))
    }
    @Test fun shorterAnswersDoNotGetCreditForLowerCounts(){
        val filler=Moment(5,"Possible filler · basically","")
        val many=prior.copy(words=80,events=listOf(filler,filler))
        val fewer=now.copy(events=listOf(filler))
        assertEquals(2,many.fillerCount)
        assertTrue(comparisonCue(fewer,many).contains("basically"))
        assertTrue(comparisonCue(fewer.copy(words=81),many).contains("Fewer"))
        assertFalse(comparisonCue(fewer.copy(events=listOf(Moment(1,"Possible filler · secret",""))),many).contains("secret"))
    }
    @Test fun pauseAdviceAndModeSpecificClosings(){
        val pauses=now.copy(events=listOf(Moment(2,"Long pause",""),Moment(6,"Possible restart · i","")))
        assertEquals(1,pauses.pauseCount)
        assertEquals(0,pauses.fillerCount)
        assertTrue(comparisonCue(pauses,now).contains("Bridge"))
        assertTrue(comparisonCue(now,now).contains("changed"))
    }
}
