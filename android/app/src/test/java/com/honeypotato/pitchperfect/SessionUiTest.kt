package com.honeypotato.pitchperfect

import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Test

class SessionUiTest {
    @Test fun stepsHaveManualBoundsAndTimedExample(){
        assertEquals(0,livePart(false,150,-1))
        assertEquals(2,livePart(false,5,4))
        assertEquals(listOf(0,1,1,2),listOf(95,96,125,126).map{livePart(true,it,0)})
    }

    @Test fun summariesDistinguishShortTakesAndSilence(){
        val example=Report("Viva",100,25,emptyList(),true)
        assertEquals("150 wpm",example.reviewSummary())
        assertEquals("Short take",example.copy(duration=45).reviewSummary())
        assertEquals("No speech detected",example.copy(voice=false).reviewSummary())
    }

    @Test fun reviewDatesUseLocalCalendarDays(){
        val now=ZonedDateTime.parse("2026-01-01T00:05:00+05:30[Asia/Kolkata]")
        fun label(offset:Long)=reviewDate(now.minusMinutes(offset).toInstant().toEpochMilli(),now)
        assertEquals("Today · 12:05 am",label(0))
        assertEquals("Yesterday · 11:55 pm",label(10))
        assertTrue(label(2*1440).contains("2025"))
        assertEquals("",reviewDate(0L,now))
    }
}
