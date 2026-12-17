package com.honeypotato.pitchperfect

import org.junit.Assert.*
import org.junit.Test

class WaveformClockTest {
    @Test fun samePeakKeepsItsSideAfterBufferRolls(){
        for(end in 56..180){
            val old=List(56){i->signedLevel(end-55+i,.8f)}
            val next=List(56){i->signedLevel(end-54+i,.8f)}
            assertEquals(old.drop(1),next.dropLast(1))
            assertTrue(old.zipWithNext().all{(l,r)->l*r<0})
        }
    }
    @Test fun steadyMovementAtCommonRefreshRates(){
        for(hz in listOf(60,90,120)){
            val clock=WaveformClock()
            var previous=clock.advance(0L,0)
            for(frame in 1..hz*20){
                val tick=frame*10/hz
                val head=clock.advance(frame*1_000_000_000L/hz,tick)
                assertEquals(10f/hz,head-previous,.001f)
                assertTrue(head<=tick)
                previous=head
            }
        }
    }
    @Test fun lateAndBatchedSamplesDoNotReverseOrSnap(){
        val clock=WaveformClock()
        var previous=clock.advance(0,55)
        for(frame in 1..120){
            val tick=55+if(frame in 6..17)0 else frame/6
            val head=clock.advance(frame*16_666_667L,tick)
            assertTrue(head>=previous && head<=tick)
            assertTrue(head-previous<=.25f)
            previous=head
        }
        assertEquals(73.5f,previous,.4f)
    }
    @Test fun newSessionAndLongSuspensionResetTime(){
        val clock=WaveformClock()
        clock.advance(0,70)
        assertEquals(98.5f,clock.advance(3_000_000_000,100),.01f)
        assertEquals(-1.5f,clock.advance(3_010_000_000,0),.01f)
    }
}
