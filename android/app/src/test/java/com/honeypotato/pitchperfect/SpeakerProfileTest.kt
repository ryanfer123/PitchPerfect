package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class SpeakerProfileTest {
    @Test fun profileAllowsIndianScriptsAndOptionalName(){
        assertTrue(SpeakerProfile("अरुण कुमार").valid)
        assertTrue(SpeakerProfile("",Portrait.Owl).valid)
        assertFalse(SpeakerProfile("a".repeat(33)).valid)
        assertFalse(SpeakerProfile("a\nb").valid)
        assertFalse(SpeakerProfile("a\u202Eb").valid)
    }
    @Test fun paceIsWeightedBySpeakingTime(){
        fun answer(ticks:Int,words:Int,voice:Boolean=true)=Report("Pitch",ticks,words,emptyList(),voice)
        val result=speechTotals(listOf(answer(600,120),answer(300,90),answer(200,10,false)))
        assertEquals(SpeechTotals(900,210),result)
        assertEquals(140,result.pace)
        assertNull(speechTotals(emptyList()).pace)
    }
    @Test fun dailyCountsUseSingularOnlyForOne(){
        assertEquals("0 days",dayCount(0))
        assertEquals("1 day",dayCount(1))
        assertEquals("3 days",dayCount(3))
    }
}
