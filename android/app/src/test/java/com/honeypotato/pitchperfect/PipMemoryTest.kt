package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class PipMemoryTest {
    private val clean=Report("Viva",150,31,emptyList(),true,target=160,date=1L)
    private val fast=clean.copy(words=50,date=2L)
    private fun PipMemory.plan()=choose(Focus.Auto,"Viva",emptySet())

    @Test fun summarisesOnlyEligibleTakes(){
        val first=PipMemory().learn(clean)
        assertEquals(first,first.learn(clean))
        assertEquals(first,first.learn(fast,true))
        assertEquals(first,first.learn(fast.copy(voice=false)))
        assertEquals(first,first.learn(fast.copy(duration=65)))
        assertEquals(first,first.learn(fast.copy(words=3)))
        val summary=fast.copy(question="private",transcript="private",levels=listOf(1f),
            events=listOf(Moment(9,"Possible filler · arbitrary","private"),Moment(4,"Long pause","private"))).summary()!!
        assertEquals("",summary.question)
        assertEquals("",summary.transcript)
        assertEquals(listOf(Moment(0,"Long pause","")),summary.events)
        assertTrue(summary.levels.isEmpty())
    }

    @Test fun olderRepetitionChangesAdviceWithoutCountingOutLoud(){
        var m=PipMemory().learn(clean)
        for(i in 2L..19L)m=m.learn(fast.copy(date=i))
        m=m.learn(clean.copy(topic="Interview"))
        assertEquals(12,m.samples.count{it.topic=="Viva"})
        assertEquals(Focus.Pace,m.plan().focus)
        assertNotNull(m.plan().personalTip)
        assertFalse(observationFor("Viva",m.samples,m.plan()).contains("12"))
        val improved=m.learn(clean.copy(date=20))
        assertTrue(progressNote("Viva",improved.samples)!!.contains("Back under"))
        assertEquals(Focus.Clarity,improved.plan().focus)
        assertNull(progressNote("Interview",improved.samples))
    }

    @Test fun missingReadingsNeverBecomeWins(){
        val previous=fast.copy(voiceFade=true,postureObserved=true,events=listOf(Moment(0,"Check your posture","")))
        assertNull(progressNote("Viva",listOf(clean.copy(target=230),previous)))
        assertTrue(progressNote("Viva",listOf(fast.copy(voiceFade=false),previous))!!.contains("volume"))
    }

    @Test fun easierAndTrickyLeadToDifferentNextExercises(){
        val m=PipMemory().rate("Viva","pace",false)
        assertEquals("pace",m.plan().drill)
        assertNotEquals("pace",m.rate("Viva","pace",true).plan().drill)
        assertEquals(Focus.Auto,m.choose(Focus.Auto,"Pitch",emptySet()).focus)
        assertEquals(Focus.Voice,m.choose(Focus.Voice,"Viva",emptySet()).focus)
        assertTrue(m.learn(clean).learn(fast).notes.isEmpty())
    }

    @Test fun ignoredWordsLeaveThePlan(){
        val r=clean.copy(events=listOf(Moment(5,"Possible filler · basically","")))
        val m=PipMemory().learn(r).learn(r.copy(date=5))
        assertEquals("basically",m.plan().habit?.word)
        assertNull(m.choose(Focus.Auto,"Viva",setOf("basically")).habit)
    }
}
