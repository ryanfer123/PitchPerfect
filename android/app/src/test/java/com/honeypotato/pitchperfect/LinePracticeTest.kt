package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class LinePracticeTest {
    private val pause=Moment(17,"Long pause","")
    private val take=Report("Viva",90,8,listOf(pause),true,
        transcript="we built the app our team tested it",wordStarts=listOf(0,4,8,12,47,53,58,62))
    @Test fun matchesBothSidesOfThePause(){
        val line=take.practiceLines().getValue(pause)
        assertEquals("we built the app",line.before)
        assertEquals("our team tested it",line.after)
        assertTrue(line.readingMs(line.before,true)>line.readingMs(line.before,false))
    }
    @Test fun skipsTrailingSilenceAndUnrelatedGaps(){
        for(at in listOf(-1,0,52,76,115))assertTrue(take.copy(events=listOf(pause.copy(at=at))).practiceLines().isEmpty())
        assertTrue(take.copy(wordStarts=listOf(0,4,8,12,18,23,26,30)).practiceLines().isEmpty())
        assertTrue(take.copy(duration=160,wordStarts=listOf(0,4,8,12,130,133,139,144)).practiceLines().isEmpty())
    }
    @Test fun doesNotInventTextInSavedOrBrokenTakes(){
        assertTrue(take.copy(transcript="",wordStarts=emptyList()).practiceLines().isEmpty())
        assertTrue(take.copy(transcript="we built").practiceLines().isEmpty())
        assertTrue(take.copy(wordStarts=take.wordStarts.reversed()).practiceLines().isEmpty())
        assertTrue(take.copy(words=9).practiceLines().isEmpty())
        assertTrue(take.copy(events=listOf(pause.copy(label="Check your posture"))).practiceLines().isEmpty())
    }
    @Test fun validatesTheActualFillerBeforeOfferingAPractice(){
        val filler=Moment(17,"Possible filler · you know","")
        val r=take.copy(transcript="we built the app you know for college",
            events=listOf(filler),wordStarts=listOf(0,4,8,12,17,20,24,28))
        assertEquals("you know for college",r.practiceLines().getValue(filler).after)
        assertTrue(r.copy(transcript=take.transcript).practiceLines().isEmpty())
        assertTrue(r.copy(events=listOf(filler.copy(at=19))).practiceLines().isEmpty())
    }
    @Test fun paceWindowStaysNearCue(){
        val fast=Moment(50,"Slow down a little","")
        val r=take.copy(events=listOf(fast),words=20,wordStarts=List(20){it*4},
            transcript=(1..20).joinToString(" "))
        val excerpt=r.practiceLines().getValue(fast)
        assertEquals("8 9 10 11 12 13",excerpt.before)
        assertEquals("14 15 16 17 18 19",excerpt.after)
    }

    @Test fun avoidsLetterFragmentsInTheBundledViva(){
        val r=take.copy(words=12,transcript="find a study group on campus we tested d r d r",
            wordStarts=listOf(0,2,4,7,10,13,46,49,52,56,59,63))
        val line=r.practiceLines().getValue(pause)
        assertEquals("find a study group",line.before)
        assertEquals("on campus",line.after)
        assertTrue(line.guidance.contains("before the pause"))
        assertTrue(r.copy(transcript="find a study x y campus we tested d r d r").practiceLines().isEmpty())
        val opposite=r.copy(transcript="find a study x y campus we tested the app in college")
        val kept=opposite.practiceLines().getValue(pause)
        assertEquals("we tested the app in college",kept.before+" "+kept.after)
    }
}
