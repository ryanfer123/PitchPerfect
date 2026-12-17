package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class RehearsalTest {
    @Test fun sectionUsesOnlyTheSelectedInterval(){
        val r=Report("Viva",105,4,emptyList(),true,transcript="one two three four",wordStarts=listOf(0,51,52,105))
        val parts=intervals(r.duration,r.wordStarts)
        assertEquals(listOf("one two","three four"),parts.map{sectionText(r,it)})
        assertEquals("",sectionText(r.copy(transcript="truncated"),parts.first()))
        assertEquals("",sectionText(r.copy(transcript=""),parts.first()))
    }
    @Test fun keywordsIgnoreCaseAndPunctuationButNotWordBoundaries(){
        assertEquals(listOf("token","time"),stories.first().matches("Token, token. On TIME, lunchbox!"))
        assertTrue(stories.all{it.prompt.length<=140 && it.keys.size==3 && it.matches(it.prompt).size==3})
        assertEquals(stories.size,stories.map{it.prompt}.distinct().size)
    }
    @Test fun practiceChangesAsTheEventApproaches(){
        assertNull(eventDrill("Viva",-1))
        assertEquals("clarity",eventDrill("Interview",0))
        assertEquals("panel",eventDrill("Pitch",1))
        assertEquals("placement",eventDrill("Interview",3))
        assertEquals("viva",eventDrill("Viva",4))
        assertEquals("pitch",eventDrill("Pitch",5))
    }
}
