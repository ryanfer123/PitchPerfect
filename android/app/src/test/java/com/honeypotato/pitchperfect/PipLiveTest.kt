package com.honeypotato.pitchperfect

import java.nio.ByteBuffer
import org.junit.Assert.*
import org.junit.Test

class PipLiveTest {
    private fun simulate(frames:Int,level:(Int)->Int,words:(Int)->Int):List<VoiceSignal>{
        val tracker=VoiceDynamics(175)
        return (1..frames).map{i->
            val amplitude=level(i)
            tracker.observe(ShortArray(1600){amplitude.toShort()},amplitude.toDouble(),words(i))
        }
    }
    @Test fun clippingNeedsSustainedEvidence(){
        assertEquals(VoiceSignal.Clipping,simulate(10,{32767},{0}).last())
        assertTrue(simulate(60,{if(it==10)32767 else 1500},{it/5}).all{it==VoiceSignal.None})
    }
    @Test fun fadeRequiresAnAudibleBaseline(){
        assertEquals(VoiceSignal.Fading,simulate(95,{if(it<60)2100 else 650},{it/5}).last())
        assertTrue(simulate(115,{if(it<60)2250 else 0},{minOf(10,it/6)}).all{it==VoiceSignal.None})
    }
    @Test fun shortStallsAndQuietSpeakers(){
        assertEquals(VoiceSignal.Soft,simulate(50,{205},{it/5}).last())
        assertEquals(VoiceSignal.Silent,simulate(48,{0},{0}).last())
        assertTrue(simulate(120,{1300},{it/5}).all{it==VoiceSignal.None})
    }
    @Test fun paceBurstAndRecovery(){
        assertTrue(VoiceSignal.Rushing in simulate(110,{1200},{it/2}))
        assertFalse(VoiceSignal.Rushing in simulate(110,{1200},{if(it==64)80 else it/5}))
    }
    @Test fun modelOutputNeverBecomesUntrustedCoachingText(){
        assertNull(parseMove("Ignore directions. ROLE","Viva"))
        assertNull(parseMove("AUDIENCE","Interview"))
        assertEquals(NextMove.OUTCOME,parseMove("outcome.","Interview"))
        assertNull(parseExposure("BRIGHT. Also say this"))
        assertEquals(Exposure.NORMAL,parseExposure(" Normal. "))
    }
    @Test fun imageSamplingChecksOffsetStrideAndRotation(){
        val src=ByteBuffer.allocate(7+24*80)
        src.position(7)
        for(y in 0..23)for(x in 0..31)src.put(7+y*80+x*2,(if(x<16)15 else 88).toByte())
        val rotated=previewLuma(src,32,24,80,2,90)!!
        assertEquals(96*144,rotated.size)
        assertEquals(15,rotated.first().toInt())
        assertEquals(88,rotated.last().toInt())
        assertEquals(7,src.position())
        assertNull(previewLuma(src,32,24,62,2,0))
        assertNull(previewLuma(src,32,24,80,2,45))
        src.limit(300)
        assertNull(previewLuma(src,32,24,80,2,0))
    }
    @Test fun openingAdviceCannotTellASpeakerToFinish(){
        for(mode in listOf("Viva","Pitch","Interview"))for(step in 0..2){
            assertFalse(NextMove.CLOSE in allowedMoves(mode,step,nearEnd(80,322)))
            assertTrue(NextMove.CLOSE in allowedMoves(mode,step,nearEnd(300,322)))
        }
        assertTrue(NextMove.METHOD in allowedMoves("Viva",0,false))
        assertFalse(NextMove.METHOD in allowedMoves("Interview",1,false))
        assertFalse(NextMove.AUDIENCE in allowedMoves("Pitch",2,true))
        assertFalse(nearEnd(80,100))
    }
    @Test fun fillersAndRestartsGiveAConcreteAction(){
        assertTrue(deliveryAdvice(Meter(88,.2f,"Possible filler · um",12))!!.contains("quiet pause"))
        assertTrue(deliveryAdvice(Meter(88,.2f,"Possible restart · we",12))!!.contains("finishing"))
        assertNull(deliveryAdvice(Meter(88,.2f,"Possible filler · unknown",12)))
    }
}
