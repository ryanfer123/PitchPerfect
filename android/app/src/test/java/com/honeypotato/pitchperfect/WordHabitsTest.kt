package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class WordHabitsTest {
    private fun sequence(vararg words:Pair<String,Int>,ignore:Set<String> = emptySet()):List<Moment>{
        val tracker=WordCues(ignore)
        return words.flatMap{(text,t)->tracker.accept(text,t,t+3,1.0)}
    }
    private fun take(cues:List<Moment>)=Report("Viva",100,20,cues,true)

    @Test fun naturalSpeechAndUnknownNamesStayOut(){
        assertTrue(sequence("i" to 1,"actually" to 5,"like" to 9,"matlab" to 13,
            "riya" to 33,"riya" to 38).isEmpty())
        assertTrue(sequence("matlab" to 0,"runs" to 4).isEmpty())
    }
    @Test fun checkBothSidesOfGapAndKeepOnlyOneCue(){
        val cues=sequence("we" to 1,"basically" to 17,"built" to 31,"you" to 35,"know" to 39,"an" to 53)
        assertEquals(listOf("basically","you know"),cues.map{it.habitWord()})
        assertEquals(listOf(17,35),cues.map{it.at})
    }
    @Test fun rejectUncertainRecognition(){
        val tracker=WordCues(emptySet())
        assertTrue(tracker.accept("um",1,4,.42).isEmpty())
        assertTrue(tracker.accept("actually",16,19,1.0).isEmpty())
    }
    @Test fun recurringStarterGivesPipSpecificPractice(){
        val a=take(sequence("we" to 2,"we" to 6,"built" to 12))
        assertFalse(a.events.single().label.contains("filler"))
        val plan=suggestion(Focus.Auto,"Viva",listOf(a,a))
        assertEquals(Focus.Fillers,plan.focus)
        assertTrue(plan.tip.contains("“we”"))
        assertTrue(plan.habit!!.restart)
        assertTrue(suggestion(Focus.Auto,"Viva",listOf(take(emptyList()),a,a)).habit==null)
        assertNull(suggestion(Focus.Voice,"Viva",listOf(a,a)).habit)
    }
    @Test fun oneTakeCannotEstablishHabitOrLeakToAnotherMode(){
        val a=take(sequence("um" to 2,"um" to 7,"um" to 12))
        assertTrue(wordHabits("Viva",listOf(a,a.copy(topic="Interview"))).isEmpty())
        val b=wordHabits("Viva",listOf(a,a,take(emptyList()))).single()
        assertEquals(2,b.answers)
        assertEquals(6,b.occurrences)
        assertEquals(3,b.total)
    }
    @Test fun ignoringAWordExcludesOldAndFutureCues(){
        val ignored=setOf("so")
        val a=take(sequence("test" to 1,"so" to 18,"we" to 35))
        assertEquals(1,a.events.size)
        assertTrue(sequence("test" to 1,"so" to 18,"we" to 35,ignore=ignored).isEmpty())
        assertEquals(Focus.Clarity,suggestion(Focus.Auto,"Viva",listOf(a,a).withoutIgnored(ignored)).focus)
    }
}
