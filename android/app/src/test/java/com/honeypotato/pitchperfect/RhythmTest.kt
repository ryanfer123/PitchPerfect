package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class RhythmTest {
    @Test fun onlyCompareMatchingPracticeSettings(){
        val prior=Report("Viva",100,31,emptyList(),true)
        val now=prior.copy(words=26)
        assertTrue(challengeFor(now,prior)!!.title.contains("beat"))
        assertFalse(challengeFor(now,prior.copy(limit=300))!!.title.contains("beat"))
        assertNull(challengeFor(now.copy(words=0),prior))
        assertTrue(challengeFor(prior,null)!!.tip.contains("175"))
    }
    @Test fun handlesIncompleteAndSilentSpeech(){
        assertTrue(intervals(99,listOf(4)).isEmpty())
        assertTrue(intervals(140,emptyList()).isEmpty())
    }
    @Test fun boundariesAreCountedExactlyOnce(){
        val spans=intervals(161,listOf(0,52,53,106,107,160,161))
        assertEquals(listOf(2,2,3),spans.map{it.words})
        assertEquals(161,spans.last().until)
        assertEquals(23,spans.first().rate)
    }
    @Test fun longAnswerHasEightSelectableBars(){
        val spans=intervals(1800,listOf(10,19,1799))
        assertEquals(8,spans.size)
        assertEquals(0,spans[1].rate)
        assertEquals(3,spans.sumOf{it.words})
    }
}
