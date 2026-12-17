package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class CoachTest {
    @Test fun noVoiceNoScore(){
        val c=Coach("Viva")
        repeat(100){c.frame(0.0)}
        assertFalse(c.report().voice)
        assertNull(c.report().pace)
        assertTrue(c.report().events.isEmpty())
    }
    @Test fun pauses(){
        val c=Coach("Viva")
        repeat(6){c.frame(800.0)}
        repeat(24){c.frame(0.0)}
        assertTrue(c.report().events.isEmpty())
        repeat(42){c.frame(0.0)}
        assertEquals(6,c.report().events.single().at)
        repeat(8){c.frame(800.0)}
        repeat(29){c.frame(0.0)}
        assertEquals(2,c.report().events.size)
    }
    @Test fun timingAndFillers(){
        val c=Coach("Viva")
        repeat(100){c.frame(900.0)}
        c.word("um",34)
        repeat(30){c.word("test",60)}
        c.frame(1000.0)
        assertEquals(184,c.report().pace)
        assertEquals(34,c.report().events.first().at)
        assertEquals("Slow down a little",c.report().events.last().label)
    }
    @Test fun postureNeedsContinuousChange(){
        val p=Posture()
        repeat(15){assertFalse(p.observe(.6,it*100L))}
        assertFalse(p.observe(.3,1800))
        assertFalse(p.observe(null,3500))
        assertFalse(p.observe(.3,3900))
        assertTrue(p.observe(.3,5700))
        assertFalse(p.observe(.3,8000))
    }
}
